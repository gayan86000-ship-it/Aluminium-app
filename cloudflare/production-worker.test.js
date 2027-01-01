import test from "node:test";
import assert from "node:assert/strict";
import worker from "./production-worker.js";

class AdminTestD1 {
  constructor() {
    this.users = new Map([
      ["00000000-0000-0000-0000-000000000001", { id:"00000000-0000-0000-0000-000000000001", username:"owner", email:"gayan75000@gmail.com", email_verified_at_ms:100, premium_code:null, rowid:1 }],
      ["00000000-0000-0000-0000-000000000002", { id:"00000000-0000-0000-0000-000000000002", username:"customer", email:"customer@example.com", email_verified_at_ms:null, premium_code:null, rowid:2 }]
    ]);
    this.sessions = new Map([["owner-token", { user_id:"00000000-0000-0000-0000-000000000001" }],["customer-token",{user_id:"00000000-0000-0000-0000-000000000002"}]]);
    this.subscriptions = new Map();
    this.payments = new Map([["11111111-1111-1111-1111-111111111111", {
      id:"11111111-1111-1111-1111-111111111111", user_id:"00000000-0000-0000-0000-000000000002",
      plan:"premium", billing_period:"monthly", amount_lkr:1000, currency:"LKR",
      payer_name:"Test Customer", transfer_reference:"TRX-1001", payment_date:"2026-12-30",
      status:"pending", review_decision_id:null, created_at_ms:10, updated_at_ms:10
    }]]);
    this.tasks = new Map([["owner-admin", { id:"owner-admin", title:"Owner Admin", description:"Admin API", category:"Administration", status:"pending", sort_order:10, updated_at_ms:0 }]]);
    this.events = [];
    this.audit = [];
    this.tokens = new Map();
  }
  prepare(sql) {
    const db=this;
    let args = [];
    const statement = {
      bind(...values) { args = values; return statement; },
      async first() {
            if (sql.startsWith("SELECT user_id FROM sessions")) return db.sessions.get(args[0]) || null;
            if (sql.startsWith("SELECT email,email_verified_at_ms FROM app_users")) return db.users.get(args[0]) || null;
            if (sql.startsWith("SELECT COUNT(*) AS n FROM app_users WHERE rowid")) return { n: 2 };
            if (sql.startsWith("SELECT COUNT(*) AS n FROM app_users")) return { n: db.users.size };
            if (sql.startsWith("SELECT COUNT(*) AS n FROM payment_requests WHERE status='pending'")) return { n:[...db.payments.values()].filter(p=>p.status==="pending").length };
            if (sql.startsWith("SELECT COUNT(*) AS n FROM app_subscriptions")) return { n:[...db.subscriptions.values()].filter(x=>x.plan==="premium"&&["trial","active"].includes(x.status)).length };
            if (sql.startsWith("SELECT id FROM app_users WHERE premium_code=?")) return [...db.users.values()].find(u=>u.premium_code===args[0]) || null;
            if (sql.startsWith("SELECT id FROM app_users WHERE id=?")) return db.users.get(args[0]) || null;
            if (sql.startsWith("SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used,premium_until_ms FROM app_subscriptions")) return db.subscriptions.get(args[0]) || null;
            if (sql.startsWith("SELECT user_id,billing_period,amount_lkr,status FROM payment_requests")) return db.payments.get(args[0]) || null;
            if (sql.startsWith("SELECT status,review_decision_id FROM payment_requests")) return db.payments.get(args[0]) || null;
            if (sql.startsWith("SELECT status FROM payment_requests")) return db.payments.get(args[0]) || null;
            if (sql.startsWith("SELECT email FROM app_users")) return db.users.get(args[0]) || null;
            if (sql.startsWith("SELECT id,status FROM tracker_tasks")) return db.tasks.get(args[0]) || null;
            if (sql.startsWith("SELECT * FROM tracker_tasks")) return db.tasks.get(args[0]) || null;
            throw new Error("Unexpected first SQL: "+sql);
          },
          async all() {
            if (sql.startsWith("SELECT u.id,u.username,u.email")) return { results:[...db.users.values()].map(u=>({ ...u, plan:db.subscriptions.get(u.id)?.plan||"free", status:db.subscriptions.get(u.id)?.status||"free" })) };
            if (sql.startsWith("SELECT id,user_id,plan,billing_period")) return { results:[...db.payments.values()] };
            if (sql.startsWith("SELECT status,COUNT(*) AS total FROM tracker_tasks")) return { results:[...db.tasks.values()].map(t=>({status:t.status,total:1})) };
            if (sql.startsWith("SELECT id,title,description,category,status,updated_at_ms,verification_json FROM tracker_tasks")) return { results:[...db.tasks.values()] };
            if (sql.startsWith("SELECT a.id,a.action,a.target_user_id")) return { results:db.audit };
            if (sql.startsWith("SELECT id,actor_email,event_type")) return { results:db.events };
            throw new Error("Unexpected all SQL: "+sql);
          },
          async run() {
            if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms) SELECT")) {
              const [updatedAt,premiumUntil,requestId]=args;
              const payment=db.payments.get(requestId);
              if(payment?.status==="approved"&&!db.subscriptions.has(payment.user_id)) db.subscriptions.set(payment.user_id,{plan:"premium",status:"active",trial_started_at_ms:null,trial_ends_at_ms:null,trial_used:1,premium_until_ms:premiumUntil,updated_at_ms:updatedAt});
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("INSERT OR IGNORE INTO app_subscriptions")) {
              const [userId,updatedAt]=args;
              if(!db.subscriptions.has(userId)) db.subscriptions.set(userId,{plan:"free",status:"free",trial_started_at_ms:null,trial_ends_at_ms:null,trial_used:0,premium_until_ms:null,updated_at_ms:updatedAt});
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("INSERT INTO payment_requests")) {
              const [id,user_id,billing_period,amount_lkr,payer_name,transfer_reference,payment_date,created_at_ms,updated_at_ms]=args;
              if ([...db.payments.values()].some(p=>p.user_id===user_id&&p.transfer_reference===transfer_reference)) throw new Error("duplicate transfer reference");
              db.payments.set(id,{id,user_id,plan:"premium",billing_period,amount_lkr,currency:"LKR",payer_name,transfer_reference,payment_date,status:"pending",review_decision_id:null,created_at_ms,updated_at_ms});
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("UPDATE app_users SET premium_code")) {
              const [code,id]=args; const user=db.users.get(id); if(user&&!user.premium_code) user.premium_code=code;
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='premium',status='active',trial_used=1,premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?")) {
              const [updated,id]=args; const row=db.subscriptions.get(id); if(row) Object.assign(row,{plan:"premium",status:"active",trial_used:1,premium_until_ms:null,updated_at_ms:updated});
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='free',status='free',premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?")) {
              const [updated,id]=args; const row=db.subscriptions.get(id); if(row) Object.assign(row,{plan:"free",status:"free",premium_until_ms:null,updated_at_ms:updated});
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("UPDATE payment_requests SET status='approved'")) {
              const [reviewer,note,updated,decisionId,id]=args; const row=db.payments.get(id);
              if(row&&row.status==="pending") Object.assign(row,{status:"approved",reviewer_user_id:reviewer,decision_note:note,updated_at_ms:updated,review_decision_id:decisionId});
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("UPDATE app_subscriptions SET plan='premium',status='active',trial_used=1,premium_until_ms=?,updated_at_ms=? WHERE user_id=(SELECT user_id FROM payment_requests")) {
              const [premiumUntil,updated,id,decisionId]=args; const payment=db.payments.get(id); const row=payment&&payment.review_decision_id===decisionId&&db.subscriptions.get(payment.user_id);
              if(row) Object.assign(row,{plan:"premium",status:"active",trial_used:1,premium_until_ms:premiumUntil,updated_at_ms:updated});
              return {success:true,meta:{changes:1}};
            }
            if (sql.startsWith("UPDATE payment_requests SET status='rejected'")) {
              const [reviewer,note,updated,id]=args; const row=db.payments.get(id);
              if(row&&row.status==="pending") Object.assign(row,{status:"rejected",reviewer_user_id:reviewer,decision_note:note,updated_at_ms:updated});
              return {success:true,meta:{changes:row?1:0}};
            }
            if (sql.startsWith("UPDATE tracker_tasks SET status")) {
              const [status,updated,_evidence,evidence,id]=args; const row=db.tasks.get(id);
              if(row) Object.assign(row,{status,updated_at_ms:updated,verification_json:evidence||row.verification_json});
              return {success:true,meta:{changes:row?1:0}};
            }
            if (sql.startsWith("INSERT INTO admin_action_audit")) {
              if(sql.includes(" SELECT ?,?")) { const [id,actor,details,created,requestId,decisionId]=args; const payment=db.payments.get(requestId); if(payment?.review_decision_id===decisionId) db.audit.push({id,actor_user_id:actor,action:"payment_approved",target_payment_id:requestId,details_json:details,created_at_ms:created}); }
              else { const [id,actor,action,targetUser,targetPayment,details,created]=args; db.audit.push({id,actor_user_id:actor,action,target_user_id:targetUser,target_payment_id:targetPayment,details_json:details,created_at_ms:created}); }
              return {success:true};
            }
            if (sql.startsWith("INSERT INTO tracker_task_events")) { db.events.push({id:args[0],task_id:args[1]}); return {success:true}; }
            if (sql.startsWith("UPDATE tracker_api_tokens SET revoked_at_ms")) return {success:true};
            if (sql.startsWith("INSERT INTO tracker_api_tokens")) { db.tokens.set(args[0],{id:args[0],owner_email:args[1],token_hash:args[2]}); return {success:true}; }
            throw new Error("Unexpected run SQL: "+sql);
      }
    };
    return statement;
  }
  async batch(statements) { const results=[]; for(const statement of statements) results.push(await statement.run()); return results; }
}

async function call(path, {method="GET", token="owner-token", body}={}) {
  const request=new Request("https://api.example"+path,{method,headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},body:body===undefined?undefined:JSON.stringify(body)});
  return worker.fetch(request,{DB:db});
}
let db;

class RegistrationTestD1 {
  constructor() { this.users=new Map(); this.sessions=new Map(); this.attempts=[]; this.subscriptions=new Map(); }
  prepare(sql) {
    const db=this; let args=[];
    const statement={
      bind(...values){args=values;return statement;},
      async first(){
        if(sql.startsWith("SELECT COUNT(*) AS n FROM account_registration_attempts")) return {n:db.attempts.filter(x=>x.ip===args[0]&&x.attempted_at>=args[1]).length};
        if(sql.startsWith("SELECT id FROM app_users WHERE lower(username)=?")) return [...db.users.values()].find(x=>x.username===args[0])||null;
        if(sql.startsWith("SELECT id FROM app_users WHERE premium_code=?")) return null;
        throw new Error("Unexpected registration first SQL: "+sql);
      },
      async run(){
        if(sql.startsWith("CREATE TABLE IF NOT EXISTS account_registration_attempts")) return {success:true};
        if(sql.startsWith("DELETE FROM account_registration_attempts")) {db.attempts=db.attempts.filter(x=>x.attempted_at>=args[0]);return {success:true};}
        if(sql.startsWith("INSERT INTO account_registration_attempts")) {db.attempts.push({ip:args[0],attempted_at:args[1]});return {success:true};}
        if(sql.startsWith("INSERT INTO app_users(id,username,password_hash,premium_code,created_at)")) {
          const [id,username,password_hash,premium_code]=args;
          if([...db.users.values()].some(x=>x.username===username)) throw new Error("duplicate");
          db.users.set(id,{id,username,password_hash,premium_code});return {success:true};
        }
        if(sql.startsWith("INSERT OR IGNORE INTO app_subscriptions")) {db.subscriptions.set(args[0],{plan:"free",status:"free"});return {success:true};}
        if(sql.startsWith("INSERT INTO sessions")) {db.sessions.set(args[0],{user_id:args[1]});return {success:true};}
        throw new Error("Unexpected registration run SQL: "+sql);
      }
    };
    return statement;
  }
}

test("production registration creates a Free account and authenticated session",async()=>{
  db=new RegistrationTestD1();
  const response=await call("/register",{method:"POST",body:{username:"NewBizFlow",password:"P".repeat(12)}});
  const payload=await response.json();
  assert.equal(response.status,200,JSON.stringify(payload));
  assert.equal(payload.username,"newbizflow");
  assert.ok(payload.token);
  assert.ok(payload.premiumCode.startsWith("BFP-"));
  const created=[...db.users.values()][0];
  assert.ok(created.password_hash.includes(":"));
  assert.equal(db.subscriptions.get(created.id).plan,"free");
  assert.equal(db.sessions.get(payload.token).user_id,created.id);
});

test("production registration rejects weak passwords and duplicate usernames",async()=>{
  db=new RegistrationTestD1();
  let response=await call("/register",{method:"POST",body:{username:"newuser",password:"short"}});
  assert.equal(response.status,400);
  db.users.set("existing",{id:"existing",username:"owner",premium_code:null});
  response=await call("/register",{method:"POST",body:{username:"OWNER",password:"P".repeat(12)}});
  assert.equal(response.status,409);
});

test("production owner overview uses live counts and refuses unverified users", async()=>{
  db=new AdminTestD1();
  const owner=await call("/admin/overview");
  const payload=await owner.json();
  assert.equal(owner.status,200,JSON.stringify(payload));
  assert.deepEqual(payload.overview,{totalAccounts:2,pendingPayments:1,activePremium:0});
  const denied=await call("/admin/overview",{token:"customer-token"});
  assert.equal(denied.status,403);
});

test("production admin users exposes verified state and issues a missing Premium code",async()=>{
  db=new AdminTestD1();
  const response=await call("/admin/users");
  const payload=await response.json();
  assert.equal(response.status,200,JSON.stringify(payload));
  assert.equal(payload.users.length,2);
  assert.equal(payload.users[0].email,"gayan75000@gmail.com");
  assert.ok(payload.users[0].premium_code.startsWith("BFP-"));
  assert.equal(payload.users[1].email,"customer@example.com");
});

test("production payment requests enforce all fixed public prices on the server",async()=>{
  const plans=[["monthly",1000],["two_months",2000],["three_months",3000],["annual",10000]];
  for (const [plan,expectedAmount] of plans) {
    db=new AdminTestD1();
    const response=await call("/payments/request",{method:"POST",token:"customer-token",body:{
      plan,payerName:"Test Customer",transferReference:"BANK-"+plan.toUpperCase(),paymentDate:"2027-01-01"
    }});
    const payload=await response.json();
    assert.equal(response.status,201,JSON.stringify(payload));
    assert.equal(payload.request.amountLkr,expectedAmount);
    assert.equal(payload.request.billingPeriod,plan);
  }
  db=new AdminTestD1();
  const invalid=await call("/payments/request",{method:"POST",token:"customer-token",body:{
    plan:"weekly",payerName:"Test Customer",transferReference:"BANK-WEEKLY",paymentDate:"2027-01-01"
  }});
  assert.equal(invalid.status,400);
});
test("production payment approval activates Premium for the paying account",async()=>{
  db=new AdminTestD1();
  const response=await call("/admin/payments/11111111-1111-1111-1111-111111111111/approve",{method:"POST",body:{}});
  const payload=await response.json();
  assert.equal(response.status,200,JSON.stringify(payload));
  assert.equal(payload.status,"approved");
  const sub=db.subscriptions.get("00000000-0000-0000-0000-000000000002");
  assert.equal(sub.plan,"premium");
  assert.equal(sub.status,"active");
  assert.equal(db.audit.length,1);
  assert.equal(db.audit[0].action,"payment_approved");
  assert.ok(sub.premium_until_ms > Date.now());
  assert.ok(sub.premium_until_ms < Date.now() + 31 * 24 * 60 * 60 * 1000);
  const originalExpiry=sub.premium_until_ms;
  const duplicate=await call("/admin/payments/11111111-1111-1111-1111-111111111111/approve",{method:"POST",body:{}});
  assert.equal(duplicate.status,409);
  assert.equal(sub.premium_until_ms,originalExpiry);
});

test("production owner can activate and deactivate Premium",async()=>{
  db=new AdminTestD1();
  const id="00000000-0000-0000-0000-000000000002";
  let response=await call("/admin/users/"+id+"/premium/activate",{method:"POST",body:{}});
  assert.equal(response.status,200);
  assert.equal(db.subscriptions.get(id).status,"active");
  assert.equal(db.audit[0].action,"premium_activated");
  response=await call("/admin/users/"+id+"/premium/deactivate",{method:"POST",body:{}});
  assert.equal(response.status,200);
  assert.equal(db.subscriptions.get(id).status,"free");
  assert.equal(db.audit[1].action,"premium_deactivated");
  const auditResponse=await call("/admin/audit");
  assert.equal((await auditResponse.json()).events.length,2);
});

test("production subscription falls back to Free after paid expiry",async()=>{
  db=new AdminTestD1();
  const userId="00000000-0000-0000-0000-000000000001";
  db.subscriptions.set(userId,{plan:"premium",status:"active",trial_started_at_ms:null,trial_ends_at_ms:null,trial_used:1,premium_until_ms:Date.now()-1,updated_at_ms:1});
  const response=await call("/subscription");
  const payload=await response.json();
  assert.equal(response.status,200,JSON.stringify(payload));
  assert.equal(payload.subscription.plan,"free");
  assert.equal(payload.subscription.status,"expired");
});

test("production tracker reports real stored task counts",async()=>{
  db=new AdminTestD1();
  const summary=await call("/owner/tracker/summary");
  const summaryPayload=await summary.json();
  assert.equal(summary.status,200,JSON.stringify(summaryPayload));
  assert.equal(summaryPayload.summary.total,1);
  const tasks=await call("/owner/tracker/tasks");
  assert.equal((await tasks.json()).tasks[0].id,"owner-admin");
});
