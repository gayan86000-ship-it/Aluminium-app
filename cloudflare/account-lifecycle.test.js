import test from "node:test";
import assert from "node:assert/strict";
import worker from "./staging-worker.js";

class LifecycleD1 {
  constructor(user, token) {
    this.users = new Map([[user.id, user]]);
    this.sessions = new Map([[token, { user_id: user.id }]]);
    this.codes = new Map();
    this.attempts = [];
    this.deleted = [];
  }
  async batch(statements) {
    const results = [];
    for (const statement of statements) results.push(await statement.run());
    return results;
  }
  prepare(sql) {
    const db = this;
    let args = [];
    const bound = {
      async first() {
        if (sql.startsWith("SELECT COUNT(*) AS n FROM account_recovery_attempts")) {
          return { n: db.attempts.filter(x => x.ip_hash === args[0] && x.attempted_at_ms >= args[1]).length };
        }
        if (sql.startsWith("SELECT id,email,email_verified_at_ms FROM app_users")) {
          return [...db.users.values()].find(x => x.username.toLowerCase() === String(args[0]).toLowerCase()) || null;
        }
        if (sql.startsWith("SELECT u.id,u.username,u.email_verified_at_ms,r.code_hash,r.expires_at_ms,r.attempts")) {
          const user = [...db.users.values()].find(x => x.username.toLowerCase() === String(args[0]).toLowerCase());
          const code = user ? db.codes.get(user.id) : null;
          return user && code ? { id:user.id, username:user.username, email_verified_at_ms:user.email_verified_at_ms, ...code } : null;
        }
        if (sql.startsWith("SELECT user_id FROM sessions")) return db.sessions.get(args[0]) || null;
        if (sql.startsWith("SELECT id,password_hash FROM app_users")) {
          const user = db.users.get(args[0]);
          return user ? { id:user.id, password_hash:user.password_hash } : null;
        }
        throw new Error("Unexpected lifecycle first SQL: " + sql);
      },
      async run() {
        if (sql.startsWith("DELETE FROM account_recovery_attempts")) return { success:true };
        if (sql.startsWith("INSERT INTO account_recovery_attempts")) {
          const [ip_hash,attempted_at_ms,queryIp,cutoff] = args;
          const count = db.attempts.filter(x => x.ip_hash === queryIp && x.attempted_at_ms >= cutoff).length;
          if (count >= 5) return { success:true, meta:{ changes:0 } };
          db.attempts.push({ ip_hash, attempted_at_ms });
          return { success:true, meta:{ changes:1 } };
        }
        if (sql.startsWith("INSERT INTO account_recovery_codes")) {
          const [user_id,code_hash,expires_at_ms,created_at_ms]=args;
          db.codes.set(user_id,{code_hash,expires_at_ms,attempts:0,created_at_ms}); return { success:true };
        }
        if (sql.startsWith("UPDATE account_recovery_codes SET attempts=attempts+1")) {
          const row=db.codes.get(args[0]); if(row) row.attempts++; return { success:true };
        }
        if (sql.startsWith("DELETE FROM account_recovery_codes")) { db.codes.delete(args[0]); return { success:true }; }
        if (sql.startsWith("UPDATE app_users SET password_hash=?")) {
          const [password_hash,id]=args; const user=db.users.get(id); if(user) user.password_hash=password_hash; return { success:true };
        }
        if (sql.startsWith("DELETE FROM sessions WHERE user_id=?")) {
          for (const [token,row] of db.sessions) if(row.user_id===args[0]) db.sessions.delete(token);
          return { success:true };
        }
        if (sql.startsWith("INSERT INTO sessions")) {
          db.sessions.set(args[0],{user_id:args[1]}); return { success:true };
        }
        if (/^DELETE FROM (document_qr_verifications|payment_requests|app_subscriptions|app_data|backup_log) WHERE/.test(sql)) {
          db.deleted.push(sql.split(" ")[2]); return { success:true };
        }
        if (sql.startsWith("DELETE FROM app_users WHERE id=?")) { db.users.delete(args[0]); return { success:true }; }
        throw new Error("Unexpected lifecycle run SQL: " + sql);
      }
    };
    return {
      bind(...values) { args=values; return bound; },
      first() { args=[]; return bound.first(); },
      run() { args=[]; return bound.run(); }
    };
  }
}

async function hashPassword(password, salt) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({ name:"PBKDF2", salt, iterations:100000, hash:"SHA-256" }, key, 256);
  return Array.from(new Uint8Array(bits)).map(x=>x.toString(16).padStart(2,"0")).join("");
}
async function request(db, path, body, token, extraEnv={}) {
  const headers = new Headers({ "Content-Type":"application/json" });
  if (token) headers.set("Authorization","Bearer "+token);
  const response = await worker.fetch(new Request("https://bizflow-test.invalid"+path,{
    method:"POST", headers, body:JSON.stringify(body)
  }), { DB:db, ...extraEnv });
  return { status:response.status, body:await response.json() };
}

test("verified email recovery issues a one-time code and rotates sessions after reset", async () => {
  const salt = new Uint8Array(16).fill(7);
  const user = { id:"user-1", username:"recoveruser", email:"recover@example.com", email_verified_at_ms:Date.now(), password_hash:Array.from(salt).map(x=>x.toString(16).padStart(2,"0")).join("")+":"+await hashPassword("old-password-123",salt) };
  const db = new LifecycleD1(user,"old-session");
  let sent;
  const env = { BIZFLOW_EMAIL_FROM:"BizFlow ERP <no-reply@example.com>", BIZFLOW_RECOVERY_PEPPER:"test-recovery-pepper", EMAIL:{ send:async message => { sent=message; return { messageId:"test-mail" }; } } };
  const issued = await request(db,"/account/recovery/request",{username:"recoveruser"},null,env);
  assert.equal(issued.status,200);
  const code = sent.text.match(/code is (\d{6})/)[1];
  const reset = await request(db,"/account/recovery/confirm",{username:"recoveruser",code,newPassword:"new-password-456"},null,env);
  assert.equal(reset.status,200);
  assert.ok(reset.body.token);
  assert.equal(db.sessions.has("old-session"),false);
  assert.equal(db.sessions.get(reset.body.token).user_id,"user-1");
  assert.equal(db.codes.size,0);
});

test("cloud account deletion rechecks password and removes account-owned cloud records", async () => {
  const salt = new Uint8Array(16).fill(9);
  const user = { id:"user-2", username:"deleteuser", email:null, email_verified_at_ms:null, password_hash:Array.from(salt).map(x=>x.toString(16).padStart(2,"0")).join("")+":"+await hashPassword("current-password-123",salt) };
  const db = new LifecycleD1(user,"active-session");
  const denied = await request(db,"/account/delete",{password:"wrong-password"},"active-session");
  assert.equal(denied.status,401);
  assert.ok(db.users.has("user-2"));
  const deleted = await request(db,"/account/delete",{password:"current-password-123"},"active-session");
  assert.equal(deleted.status,200);
  assert.equal(deleted.body.cloudDataDeleted,true);
  assert.equal(db.users.has("user-2"),false);
  assert.equal(db.sessions.size,0);
  assert.deepEqual(db.deleted.sort(),["app_data","app_subscriptions","backup_log","document_qr_verifications","payment_requests"].sort());
});
