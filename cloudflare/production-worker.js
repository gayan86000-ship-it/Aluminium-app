
async function sendBackup(env,userId) {
 let email="";
 const log=async(status,details)=>{try{await env.DB.prepare("INSERT INTO backup_log(id,user_id,email_to,status,details) VALUES(?,?,?,?,?)").bind(crypto.randomUUID(),userId,email,status,String(details||"").slice(0,1000)).run();}catch(e){}};
 try {
  if(!env.RESEND_API_KEY) throw new Error("RESEND_API_KEY secret is missing");
  const row=await env.DB.prepare("SELECT u.username,u.email,u.email_verified_at_ms,d.data_json,d.updated_at FROM app_users u JOIN app_data d ON d.user_id=u.id WHERE u.id=?").bind(userId).first();
  email=normalizeEmail(row?.email);
  if(!row) throw new Error("No saved app data found for this account");
  if(!email || !row.email_verified_at_ms) throw new Error("A verified email address is required for email backup");
  const content=JSON.stringify({business:"Alawala Aluminium",username:row.username,backupDate:new Date().toISOString(),updatedAt:row.updated_at,data:JSON.parse(row.data_json)},null,2);
  const bytes=new TextEncoder().encode(content); let binary=""; for(let i=0;i<bytes.length;i+=0x8000) binary+=String.fromCharCode(...bytes.subarray(i,i+0x8000));
  const base64=btoa(binary), stamp=new Date().toISOString().slice(0,10);
  const response=await fetch("https://api.resend.com/emails",{method:"POST",headers:{"Authorization":"Bearer "+env.RESEND_API_KEY,"Content-Type":"application/json"},body:JSON.stringify({from:"Alawala Aluminium <onboarding@resend.dev>",to:[email],subject:"Alawala Aluminium — Data Backup "+stamp,html:"<p>Your Alawala Aluminium app backup is attached as a JSON file.</p><p>Keep this attachment in a safe place. It contains your saved business documents and settings.</p>",attachments:[{filename:"Alawala_Aluminium_Backup_"+stamp+".json",content:base64}]})});
  const result=await response.json().catch(()=>({}));
  if(!response.ok) throw new Error(result.message||result.error||("Resend returned HTTP "+response.status));
  await log("sent",result.id||"Email accepted by Resend");
  return {ok:true,email,backupId:result.id||null,filename:"Alawala_Aluminium_Backup_"+stamp+".json"};
 } catch(e) { await log("failed",e.message); return {ok:false,error:e.message}; }
}


async function sendSamagiBackupEmail(env,backup){if(!backup||backup.app!=='samagi-welfare'||backup.format_version!==1||!backup.data||typeof backup.data!=='object')throw new Error('Invalid Samagi backup payload');if(!env.RESEND_API_KEY)throw new Error('Email sender is not configured');const content=JSON.stringify(backup,null,2);if(content.length>6500000)throw new Error('Backup file too large');const bytes=new TextEncoder().encode(content);let binary='';for(let i=0;i<bytes.length;i+=0x8000)binary+=String.fromCharCode(...bytes.subarray(i,i+0x8000));const stamp=new Date().toISOString().slice(0,10);const response=await fetch('https://api.resend.com/emails',{method:'POST',headers:{Authorization:'Bearer '+env.RESEND_API_KEY,'Content-Type':'application/json'},body:JSON.stringify({from:'Alawala Aluminium <onboarding@resend.dev>',to:['gayan75000@gmail.com'],subject:'Samagi Welfare Society — Data Backup '+stamp,text:'Attached is the latest Samagi Welfare Society database backup. Keep this JSON file safely.',attachments:[{filename:'Samagi_Welfare_Backup_'+stamp+'.json',content:btoa(binary)}]})});const result=await response.json().catch(()=>({}));if(!response.ok)throw new Error(result.message||result.error||('Email provider HTTP '+response.status));return {ok:true,email:'gayan75000@gmail.com',filename:'Samagi_Welfare_Backup_'+stamp+'.json',messageId:result.id||null};}

const TRIAL_MS = 7 * 24 * 60 * 60 * 1000;
function hex(bytes) {
 return Array.from(bytes).map(value=>value.toString(16).padStart(2,"0")).join("");
}
const randomPremiumCode = () => "BFP-" + hex(crypto.getRandomValues(new Uint8Array(8))).toUpperCase();
async function createPremiumCode(db) {
 for (let attempt=0; attempt<5; attempt++) {
  const code=randomPremiumCode();
  const existing=await db.prepare("SELECT id FROM app_users WHERE premium_code=?").bind(code).first();
  if(!existing) return code;
 }
 throw new Error("Could not allocate a unique Premium activation code.");
}
async function subscriptionRow(db,userId,now) {
 await db.prepare("INSERT OR IGNORE INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms) VALUES(?,'free','free',0,?)")
  .bind(userId,now).run();
 return db.prepare("SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used,premium_until_ms FROM app_subscriptions WHERE user_id=?")
  .bind(userId).first();
}
function snapshot(row,now) {
 const trialActive=row.status==="trial" && row.plan==="premium" &&
  Number.isFinite(Number(row.trial_ends_at_ms)) && now<Number(row.trial_ends_at_ms);
 const premiumUntil=row.premium_until_ms==null?null:Number(row.premium_until_ms);
 const paidActive=row.status==="active" && row.plan==="premium" && (premiumUntil==null || now<premiumUntil);
 const expired=(row.status==="trial" && !trialActive) || (row.status==="active" && row.plan==="premium" && premiumUntil!=null && now>=premiumUntil);
 return {
  plan:trialActive||paidActive?"premium":"free",
  status:expired?"expired":row.status,
  trialStartedAtMillis:row.trial_started_at_ms==null?null:Number(row.trial_started_at_ms),
  trialEndsAtMillis:row.trial_ends_at_ms==null?null:Number(row.trial_ends_at_ms),
  premiumUntilMillis:premiumUntil,
  trialAvailable:Number(row.trial_used)===0,
  serverTimeMillis:now,
  serverVerified:true
 };
}

const OWNER_EMAILS=new Set(["gayan86000@gmail.com","gayan75000@gmail.com"]);
const normalizeEmail=value=>String(value||"").trim().toLowerCase();
async function sha256Hex(value){
 const digest=new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(value)));
 return Array.from(digest).map(byte=>byte.toString(16).padStart(2,"0")).join("");
}
async function constantTimeHexEqual(left,right){
 if(typeof left!=="string"||typeof right!=="string"||left.length!==right.length) return false;
 let difference=0;
 for(let i=0;i<left.length;i++) difference|=left.charCodeAt(i)^right.charCodeAt(i);
 return difference===0;
}
async function isOwnerAdmin(session,env){
 const row=await env.DB.prepare("SELECT email,email_verified_at_ms FROM app_users WHERE id=?").bind(session.user_id).first();
 return !!row?.email_verified_at_ms && OWNER_EMAILS.has(normalizeEmail(row.email));
}

export default {
 async fetch(request, env) {
  const origin=request.headers.get("Origin")||"";
  const allowedOrigins=new Set(["https://alawala-aluminium.gayan86000.workers.dev","https://alawalaaluminium.dpdns.org"]);
  const cors = { "Access-Control-Allow-Origin":allowedOrigins.has(origin)?origin:"https://alawala-aluminium.gayan86000.workers.dev", "Vary":"Origin", "Access-Control-Allow-Methods":"GET,POST,PUT,DELETE,OPTIONS", "Access-Control-Allow-Headers":"Content-Type,Authorization", "Content-Type":"application/json; charset=utf-8", "Cache-Control":"no-store" };
  const json=(o,s=200)=>new Response(JSON.stringify(o),{status:s,headers:cors});
  if(request.method==="OPTIONS") return new Response(null,{headers:cors});
  const url=new URL(request.url);
  const path=url.pathname;
  if(!env.DB) return json({error:"Database binding DB is missing"},500);
  try {
   if(path==="/health") { await env.DB.prepare("SELECT 1 AS ok").first(); return json({ok:true}); }
   if(path==='/samagi-backup'&&request.method==='POST'){if(!env.SAMAGI_BACKUP_TOKEN||request.headers.get('Authorization')!=='Bearer '+env.SAMAGI_BACKUP_TOKEN)return json({error:'Unauthorized'},401);let backup;try{backup=await request.json()}catch{return json({error:'Invalid JSON'},400)}try{return json(await sendSamagiBackupEmail(env,backup))}catch(e){return json({error:'Email backup failed',detail:String(e.message||e)},502)}}

   if(path==="/setup" && request.method==="POST"){
    const body=await request.json(); const username=String(body.username||"").trim(); const password=String(body.password||"");
    if(!/^[A-Za-z0-9_.-]{4,32}$/.test(username)||password.length<12) return json({error:"Username 4-32 characters; password must be at least 12 characters."},400);
    const count=await env.DB.prepare("SELECT COUNT(*) AS n FROM app_users").first();
    if(count.n>0) return json({error:"Setup already completed. Please login."},403);
    const salt=crypto.getRandomValues(new Uint8Array(16)); const key=await crypto.subtle.importKey("raw",new TextEncoder().encode(password),"PBKDF2",false,["deriveBits"]);
    const bits=await crypto.subtle.deriveBits({name:"PBKDF2",salt,iterations:100000,hash:"SHA-256"},key,256);
    const hex=b=>Array.from(b).map(x=>x.toString(16).padStart(2,"0")).join(""); const uid=crypto.randomUUID();
    await env.DB.prepare("INSERT INTO app_users(id,username,password_hash,created_at) VALUES(?,?,?,CURRENT_TIMESTAMP)").bind(uid,username,hex(salt)+":"+hex(new Uint8Array(bits))).run();
    const token=crypto.randomUUID()+crypto.randomUUID(); await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))").bind(token,uid).run();
    return json({ok:true,token,username});
   }
   if(path==="/register" && request.method==="POST"){
    let body;
    try { body=await request.json(); } catch { return json({ok:false,error:"Invalid JSON request."},400); }
    const requestedUsername=String(body.username||"").trim();
    const password=String(body.password||"");
    if(!/^[A-Za-z0-9_.-]{4,32}$/.test(requestedUsername)||password.length<12) {
     return json({ok:false,error:"Username must be 4-32 characters; password must be at least 12 characters."},400);
    }
    const username=requestedUsername.toLowerCase();
    const now=Math.floor(Date.now()/1000);
    const ip=request.headers.get("CF-Connecting-IP")||"unknown";
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS account_registration_attempts(ip TEXT NOT NULL,attempted_at INTEGER NOT NULL)").run();
    await env.DB.prepare("DELETE FROM account_registration_attempts WHERE attempted_at<?").bind(now-3600).run();
    const attempts=await env.DB.prepare("SELECT COUNT(*) AS n FROM account_registration_attempts WHERE ip=? AND attempted_at>=?").bind(ip,now-3600).first();
    if(Number(attempts?.n||0)>=5) return json({ok:false,error:"Too many registration attempts. Please try again later."},429);
    await env.DB.prepare("INSERT INTO account_registration_attempts(ip,attempted_at) VALUES(?,?)").bind(ip,now).run();
    const existing=await env.DB.prepare("SELECT id FROM app_users WHERE lower(username)=?").bind(username).first();
    if(existing) return json({ok:false,error:"That username is already registered."},409);
    const salt=crypto.getRandomValues(new Uint8Array(16));
    const key=await crypto.subtle.importKey("raw",new TextEncoder().encode(password),"PBKDF2",false,["deriveBits"]);
    const bits=await crypto.subtle.deriveBits({name:"PBKDF2",salt,iterations:100000,hash:"SHA-256"},key,256);
    const passwordHex=Array.from(new Uint8Array(bits)).map(x=>x.toString(16).padStart(2,"0")).join("");
    const saltHex=Array.from(salt).map(x=>x.toString(16).padStart(2,"0")).join("");
    const userId=crypto.randomUUID();
    const premiumCode=await createPremiumCode(env.DB);
    try {
     await env.DB.prepare("INSERT INTO app_users(id,username,password_hash,premium_code,created_at) VALUES(?,?,?,?,CURRENT_TIMESTAMP)")
      .bind(userId,username,saltHex+":"+passwordHex,premiumCode).run();
    } catch {
     return json({ok:false,error:"That username is already registered."},409);
    }
    const nowMs=Date.now();
    await env.DB.prepare("INSERT OR IGNORE INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms) VALUES(?,'free','free',0,?)").bind(userId,nowMs).run();
    const token=crypto.randomUUID()+crypto.randomUUID();
    await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))").bind(token,userId).run();
    return json({ok:true,token,username,premiumCode});
   }

   if(path==="/login" && request.method==="POST"){
    const body=await request.json(); const username=String(body.username||"").trim(), password=String(body.password||"");
    await env.DB.prepare("CREATE TABLE IF NOT EXISTS login_attempts(ip TEXT NOT NULL, attempted_at INTEGER NOT NULL)").run();
    const now=Math.floor(Date.now()/1000), ip=request.headers.get("CF-Connecting-IP")||"unknown";
    await env.DB.prepare("DELETE FROM login_attempts WHERE attempted_at<?").bind(now-900).run();
    const attempts=await env.DB.prepare("SELECT COUNT(*) AS n FROM login_attempts WHERE ip=? AND attempted_at>=?").bind(ip,now-900).first();
    if(Number(attempts?.n||0)>=10) return json({error:"Too many login attempts. Please wait 15 minutes and try again."},429);
    await env.DB.prepare("INSERT INTO login_attempts(ip,attempted_at) VALUES(?,?)").bind(ip,now).run();
    const user=await env.DB.prepare("SELECT id,username,password_hash FROM app_users WHERE username=?").bind(username).first();
    if(!user) return json({error:"Invalid username or password."},401);
    const [saltHex,hashHex]=user.password_hash.split(":"); const fromHex=h=>new Uint8Array(h.match(/.{2}/g).map(x=>parseInt(x,16)));
    const key=await crypto.subtle.importKey("raw",new TextEncoder().encode(password),"PBKDF2",false,["deriveBits"]);
    const bits=await crypto.subtle.deriveBits({name:"PBKDF2",salt:fromHex(saltHex),iterations:100000,hash:"SHA-256"},key,256);
    const got=fromHex(Array.from(new Uint8Array(bits)).map(x=>x.toString(16).padStart(2,"0")).join("")), want=fromHex(hashHex);
    let diff=got.length^want.length; for(let i=0;i<Math.min(got.length,want.length);i++) diff|=got[i]^want[i];
    if(diff!==0) return json({error:"Invalid username or password."},401);
    const token=crypto.randomUUID()+crypto.randomUUID(); await env.DB.prepare("INSERT INTO sessions(token,user_id,expires_at) VALUES(?,?,datetime('now','+30 days'))").bind(token,user.id).run();
    return json({ok:true,token,username:user.username});
   }
   const auth=(request.headers.get("Authorization")||"").replace(/^Bearer\s+/i,"");
   if(!auth) return json({error:"Login required."},401);
   const session=await env.DB.prepare("SELECT user_id FROM sessions WHERE token=? AND expires_at>datetime('now')").bind(auth).first();
   if(!session) return json({error:"Session expired. Please login again."},401);

   if(path==="/account/email/request" && request.method==="POST"){
    const body=await request.json();
    const email=normalizeEmail(body.email);
    if(!OWNER_EMAILS.has(email)) return json({ok:false,error:"Only the registered owner email addresses can be verified for admin access."},403);
    if(!env.RESEND_API_KEY) return json({ok:false,error:"Email verification is unavailable because the sender is not configured."},503);
    const otp=String(crypto.getRandomValues(new Uint32Array(1))[0]%1000000).padStart(6,"0");
    const expires=Date.now()+10*60*1000;
    await env.DB.prepare("UPDATE app_users SET email=?,email_verified_at_ms=NULL,email_verification_code_hash=?,email_verification_expires_at_ms=?,email_verification_attempts=0 WHERE id=?")
     .bind(email,await sha256Hex(otp),expires,session.user_id).run();
    const response=await fetch("https://api.resend.com/emails",{
     method:"POST",
     headers:{"Authorization":"Bearer "+env.RESEND_API_KEY,"Content-Type":"application/json"},
     body:JSON.stringify({from:"Alawala Aluminium <onboarding@resend.dev>",to:[email],subject:"BizFlow ERP owner verification code",text:"Your BizFlow ERP owner verification code is "+otp+". It expires in 10 minutes. If you did not request this, ignore this email."})
    });
    if(!response.ok) return json({ok:false,error:"Verification email could not be sent. Check the email sender configuration and try again."},502);
    return json({ok:true,message:"Verification code sent. It expires in 10 minutes."});
   }
   if(path==="/account/email/verify" && request.method==="POST"){
    const body=await request.json();
    const code=String(body.code||"").trim();
    if(!/^\d{6}$/.test(code)) return json({ok:false,error:"Enter the six-digit verification code."},400);
    const user=await env.DB.prepare("SELECT email,email_verification_code_hash,email_verification_expires_at_ms,email_verification_attempts FROM app_users WHERE id=?").bind(session.user_id).first();
    if(Number(user?.email_verification_attempts||0)>=5) return json({ok:false,error:"Too many incorrect attempts. Request a new verification code."},429);
    if(!user?.email||!user.email_verification_code_hash||Number(user.email_verification_expires_at_ms||0)<Date.now()) return json({ok:false,error:"Verification code is invalid or expired."},400);
    if(!(await constantTimeHexEqual(await sha256Hex(code),user.email_verification_code_hash))){
     await env.DB.prepare("UPDATE app_users SET email_verification_attempts=COALESCE(email_verification_attempts,0)+1 WHERE id=?").bind(session.user_id).run();
     return json({ok:false,error:"Verification code is invalid or expired."},400);
    }
    await env.DB.prepare("UPDATE app_users SET email_verified_at_ms=?,email_verification_code_hash=NULL,email_verification_expires_at_ms=NULL,email_verification_attempts=0 WHERE id=?").bind(Date.now(),session.user_id).run();
    return json({ok:true,emailVerified:true});
   }

      if (path === "/admin/overview" && request.method === "GET") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const now = Date.now();
        const [users, payments, premium] = await Promise.all([
          env.DB.prepare("SELECT COUNT(*) AS n FROM app_users").first(),
          env.DB.prepare("SELECT COUNT(*) AS n FROM payment_requests WHERE status='pending'").first(),
          env.DB.prepare("SELECT COUNT(*) AS n FROM app_subscriptions WHERE plan='premium' AND status IN ('trial','active') AND (premium_until_ms IS NULL OR premium_until_ms>?)").bind(now).first()
        ]);
        return json({ ok: true, overview: { totalAccounts: Number(users?.n || 0), pendingPayments: Number(payments?.n || 0), activePremium: Number(premium?.n || 0) } });
      }

      if (path === "/admin/users" && request.method === "GET") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT u.id,u.username,u.email,u.email_verified_at_ms,u.premium_code,CASE WHEN s.premium_until_ms IS NOT NULL AND s.premium_until_ms<=? THEN 'free' ELSE COALESCE(s.plan,'free') END AS plan,CASE WHEN s.premium_until_ms IS NOT NULL AND s.premium_until_ms<=? THEN 'expired' ELSE COALESCE(s.status,'free') END AS status FROM app_users u LEFT JOIN app_subscriptions s ON s.user_id=u.id ORDER BY u.rowid ASC LIMIT 500"
        ).bind(Date.now(),Date.now()).all();
        const users = rows.results || [];
        for (const user of users) {
          if (!user.premium_code) {
            user.premium_code = await createPremiumCode(env.DB);
            await env.DB.prepare("UPDATE app_users SET premium_code=? WHERE id=? AND premium_code IS NULL")
              .bind(user.premium_code, user.id).run();
          }
        }
        return json({ ok: true, users });
      }

      const premiumMatch = path.match(/^\/admin\/users\/([0-9a-f-]+)\/premium\/(activate|deactivate)$/i);
      if (premiumMatch && request.method === "POST") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const [, targetUserId, action] = premiumMatch;
        const target = await env.DB.prepare("SELECT id FROM app_users WHERE id=?").bind(targetUserId).first();
        if (!target) return json({ ok: false, error: "Customer account not found." }, 404);
        const now = Date.now();
        await subscriptionRow(env.DB, targetUserId, now);
        const nextStatus = action === "activate" ? "active" : "free";
        const update = action === "activate"
          ? env.DB.prepare("UPDATE app_subscriptions SET plan='premium',status='active',trial_used=1,premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?").bind(now, targetUserId)
          : env.DB.prepare("UPDATE app_subscriptions SET plan='free',status='free',premium_until_ms=NULL,updated_at_ms=? WHERE user_id=?").bind(now, targetUserId);
        await env.DB.batch([
          update,
          env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) VALUES(?,?,?,?,?,?,?)")
            .bind(crypto.randomUUID(), session.user_id, action === "activate" ? "premium_activated" : "premium_deactivated", targetUserId, null, JSON.stringify({status:nextStatus}), now)
        ]);
        return json({ ok: true, status: nextStatus });
      }

      if (path === "/admin/audit" && request.method === "GET") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT a.id,a.action,a.target_user_id,a.target_payment_id,a.details_json,a.created_at_ms,u.username AS actor_username FROM admin_action_audit a LEFT JOIN app_users u ON u.id=a.actor_user_id ORDER BY a.created_at_ms DESC LIMIT 200"
        ).all();
        return json({ ok: true, events: rows.results || [] });
      }

      if (path === "/admin/payments" && request.method === "GET") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT id,user_id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms FROM payment_requests ORDER BY created_at_ms ASC LIMIT 500"
        ).all();
        return json({ ok: true, requests: rows.results || [] });
      }

      if (path === "/subscription" && request.method === "GET") {
        const now = Date.now();
        const row = await subscriptionRow(env.DB, session.user_id, now);
        return json({ ok: true, subscription: snapshot(row, now) });
      }

      if (path === "/trial/start" && request.method === "POST") {
        const now = Date.now();
        await subscriptionRow(env.DB, session.user_id, now);
        await env.DB.prepare(
          "UPDATE app_subscriptions SET plan='premium',status='trial',trial_started_at_ms=?,trial_ends_at_ms=?,trial_used=1,premium_until_ms=NULL,updated_at_ms=? WHERE user_id=? AND trial_used=0 AND status='free'"
        ).bind(now, now + TRIAL_MS, now, session.user_id).run();
        const row = await env.DB.prepare(
          "SELECT plan,status,trial_started_at_ms,trial_ends_at_ms,trial_used,premium_until_ms FROM app_subscriptions WHERE user_id=?"
        ).bind(session.user_id).first();
        const current = snapshot(row, now);
        if (current.status !== "trial" && current.status !== "active") {
          return json({ ok: false, error: "The Premium trial has already been used or is no longer available.", subscription: current }, 409);
        }
        return json({ ok: true, subscription: current });
      }


      // Manual bank-transfer payment requests. Premium is activated only by an
      // authenticated owner/admin after independently confirming bank settlement.
      if (path === "/payments/request" && request.method === "POST") {
        const body = await request.json();
        const plan = String(body.plan || "");
        const billingPeriod = plan === "monthly" ? "monthly" : plan === "annual" ? "annual" : "";
        if (!billingPeriod) return json({ ok: false, error: "Choose monthly or annual billing." }, 400);
        const transferReference = String(body.transferReference || "").trim();
        const payerName = String(body.payerName || "").trim();
        const paymentDate = String(body.paymentDate || "").trim();
        if (transferReference.length < 4 || transferReference.length > 80 ||
            !/^[A-Za-z0-9 ._\/-]+$/.test(transferReference)) {
          return json({ ok: false, error: "Enter a valid bank transfer reference." }, 400);
        }
        if (payerName.length < 2 || payerName.length > 100 ||
            !/^\d{4}-\d{2}-\d{2}$/.test(paymentDate)) {
          return json({ ok: false, error: "Enter the payer name and payment date." }, 400);
        }
        // The first 100 registered cloud accounts keep the early-customer monthly rate.
        // Registration order is stable in SQLite rowid; annual billing has one fixed price.
        const customerRank = await env.DB.prepare(
          "SELECT COUNT(*) AS n FROM app_users WHERE rowid <= (SELECT rowid FROM app_users WHERE id=?)"
        ).bind(session.user_id).first();
        const isEarlyCustomer = Number(customerRank?.n || 0) <= 100;
        const amountLkr = billingPeriod === "annual"
          ? 10000
          : isEarlyCustomer ? 499 : 999;
        const id = crypto.randomUUID();
        try {
          await env.DB.prepare(
            "INSERT INTO payment_requests(id,user_id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms,updated_at_ms) VALUES(?,?,'premium',?,?, 'LKR',?,?,?,'pending',?,?)"
          ).bind(id, session.user_id, billingPeriod, amountLkr, payerName, transferReference, paymentDate, Date.now(), Date.now()).run();
        } catch {
          return json({ ok: false, error: "This transfer reference has already been submitted. Contact support if this is an error." }, 409);
        }
        return json({ ok: true, request: { id, status: "pending", amountLkr, currency: "LKR", billingPeriod } }, 201);
      }

      if (path === "/payments/requests" && request.method === "GET") {
        const rows = await env.DB.prepare(
          "SELECT id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms,updated_at_ms,decision_note FROM payment_requests WHERE user_id=? ORDER BY created_at_ms DESC LIMIT 30"
        ).bind(session.user_id).all();
        return json({ ok: true, requests: rows.results || [] });
      }

      if (path === "/admin/payments" && request.method === "GET") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare(
          "SELECT id,user_id,plan,billing_period,amount_lkr,currency,payer_name,transfer_reference,payment_date,status,created_at_ms FROM payment_requests ORDER BY created_at_ms ASC LIMIT 100"
        ).all();
        return json({ ok: true, requests: rows.results || [] });
      }

      const reviewMatch = path.match(/^\/admin\/payments\/([0-9a-f-]+)\/(approve|reject)$/i);
      if (reviewMatch && request.method === "POST") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const [, requestId, decision] = reviewMatch;
        const body = await request.json().catch(() => ({}));
        const note = String(body.note || "").trim().slice(0, 500);
        const now = Date.now();
        if (decision === "approve") {
          const payment = await env.DB.prepare(
            "SELECT user_id,billing_period,amount_lkr,status FROM payment_requests WHERE id=?"
          ).bind(requestId).first();
          if (!payment) return json({ ok: false, error: "Payment request not found." }, 404);
          if (payment.status !== "pending") return json({ ok: false, error: "This request has already been reviewed." }, 409);
          const currentSubscription = await subscriptionRow(env.DB, payment.user_id, now);
          const currentExpiry = currentSubscription?.premium_until_ms == null ? now : Math.max(now, Number(currentSubscription.premium_until_ms));
          const durationMs = payment.billing_period === "annual" ? 365 * 24 * 60 * 60 * 1000 : 30 * 24 * 60 * 60 * 1000;
          const premiumUntil = currentExpiry + durationMs;
          const decisionId = crypto.randomUUID();
          await env.DB.batch([
            env.DB.prepare("UPDATE payment_requests SET status='approved',reviewer_user_id=?,decision_note=?,updated_at_ms=?,review_decision_id=? WHERE id=? AND status='pending'")
              .bind(session.user_id, note, now, decisionId, requestId),
            env.DB.prepare("INSERT OR IGNORE INTO app_subscriptions(user_id,plan,status,trial_used,updated_at_ms,premium_until_ms) SELECT user_id,'premium','active',1,?,? FROM payment_requests WHERE id=? AND status='approved' AND review_decision_id=?")
              .bind(now, premiumUntil, requestId, decisionId),
            env.DB.prepare("UPDATE app_subscriptions SET plan='premium',status='active',trial_used=1,premium_until_ms=?,updated_at_ms=? WHERE user_id=(SELECT user_id FROM payment_requests WHERE id=? AND status='approved' AND review_decision_id=?)")
              .bind(premiumUntil, now, requestId, decisionId),
            env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) SELECT ?,?,'payment_approved',user_id,id,?,? FROM payment_requests WHERE id=? AND status='approved' AND review_decision_id=?")
              .bind(crypto.randomUUID(), session.user_id, JSON.stringify({billingPeriod:payment.billing_period,amountLkr:payment.amount_lkr,premiumUntilMillis:premiumUntil}), now, requestId, decisionId)
          ]);
          const reviewed = await env.DB.prepare("SELECT status,review_decision_id FROM payment_requests WHERE id=?").bind(requestId).first();
          if (reviewed?.status !== "approved" || reviewed?.review_decision_id !== decisionId) return json({ ok: false, error: "Payment request was already reviewed." }, 409);
          return json({ ok: true, status: "approved" });
        }
        const decisionId = crypto.randomUUID();
        const results = await env.DB.batch([
          env.DB.prepare("UPDATE payment_requests SET status='rejected',reviewer_user_id=?,decision_note=?,updated_at_ms=?,review_decision_id=? WHERE id=? AND status='pending'")
            .bind(session.user_id, note, now, decisionId, requestId),
          env.DB.prepare("INSERT INTO admin_action_audit(id,actor_user_id,action,target_user_id,target_payment_id,details_json,created_at_ms) SELECT ?,?,'payment_rejected',user_id,id,?,? FROM payment_requests WHERE id=? AND status='rejected' AND review_decision_id=?")
            .bind(crypto.randomUUID(), session.user_id, JSON.stringify({note}), now, requestId, decisionId)
        ]);
        if (!results[0]?.meta?.changes) return json({ ok: false, error: "Request not found or already reviewed." }, 409);
        return json({ ok: true, status: "rejected" });
      }



      if (path === "/owner/tracker/mcp-token" && request.method === "POST") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const owner = await env.DB.prepare("SELECT email FROM app_users WHERE id=?").bind(session.user_id).first();
        const email = normalizeEmail(owner?.email);
        const token = "bft_" + hex(crypto.getRandomValues(new Uint8Array(32)));
        const now = Date.now();
        await env.DB.prepare("UPDATE tracker_api_tokens SET revoked_at_ms=? WHERE owner_email=? AND revoked_at_ms IS NULL").bind(now, email).run();
        await env.DB.prepare("INSERT INTO tracker_api_tokens(id,owner_email,token_hash,created_at_ms,revoked_at_ms) VALUES(?,?,?,?,NULL)")
          .bind(crypto.randomUUID(), email, await sha256Hex(token), now).run();
        return json({ ok: true, token, warning: "Copy this token now. It is shown only once. Store it only in the ChatGPT connection's authentication settings." });
      }

      if (path === "/owner/tracker/mcp-token" && request.method === "DELETE") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const owner = await env.DB.prepare("SELECT email FROM app_users WHERE id=?").bind(session.user_id).first();
        await env.DB.prepare("UPDATE tracker_api_tokens SET revoked_at_ms=? WHERE owner_email=? AND revoked_at_ms IS NULL")
          .bind(Date.now(), normalizeEmail(owner?.email)).run();
        return json({ ok: true, revoked: true });
      }

      // Owner-only shared development tracker API. All mutations are audited.
      if (path === "/owner/tracker/summary" && request.method === "GET") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const rows = await env.DB.prepare("SELECT status,COUNT(*) AS total FROM tracker_tasks GROUP BY status").all();
        const counts = { pending: 0, in_progress: 0, blocked: 0, verification: 0, completed: 0 };
        for (const row of (rows.results || [])) if (Object.hasOwn(counts, row.status)) counts[row.status] = Number(row.total || 0);
        const total = Object.values(counts).reduce((sum, value) => sum + value, 0);
        return json({ ok: true, summary: { total, counts, completedPercent: total ? Math.round(counts.completed * 100 / total) : 0 } });
      }

      if (path === "/owner/tracker/tasks" && request.method === "GET") {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const status = url.searchParams.get("status");
        const allowed = new Set(["pending", "in_progress", "blocked", "verification", "completed"]);
        const rows = status && allowed.has(status)
          ? await env.DB.prepare("SELECT id,title,description,category,status,updated_at_ms,verification_json FROM tracker_tasks WHERE status=? ORDER BY sort_order,id").bind(status).all()
          : await env.DB.prepare("SELECT id,title,description,category,status,updated_at_ms,verification_json FROM tracker_tasks ORDER BY sort_order,id").all();
        return json({ ok: true, tasks: rows.results || [] });
      }

      const trackerTaskMatch = path.match(/^\/owner\/tracker\/tasks\/([a-z0-9-]+)(?:\/(start|notes|status|verification))?$/i);
      if (trackerTaskMatch && request.method === "GET" && !trackerTaskMatch[2]) {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const task = await env.DB.prepare("SELECT * FROM tracker_tasks WHERE id=?").bind(trackerTaskMatch[1]).first();
        if (!task) return json({ ok: false, error: "Task not found." }, 404);
        const events = await env.DB.prepare("SELECT id,actor_email,event_type,previous_status,new_status,note,evidence_json,created_at_ms FROM tracker_task_events WHERE task_id=? ORDER BY created_at_ms DESC LIMIT 100").bind(task.id).all();
        return json({ ok: true, task, events: events.results || [] });
      }

      if (trackerTaskMatch && request.method === "POST" && trackerTaskMatch[2]) {
        if (!(await isOwnerAdmin(session, env))) return json({ ok: false, error: "Verified owner administrator access required." }, 403);
        const taskId = trackerTaskMatch[1], action = trackerTaskMatch[2];
        const task = await env.DB.prepare("SELECT id,status FROM tracker_tasks WHERE id=?").bind(taskId).first();
        if (!task) return json({ ok: false, error: "Task not found." }, 404);
        const body = await request.json().catch(() => ({}));
        const note = String(body.note || "").trim().slice(0, 1000);
        const actor = normalizeEmail((await env.DB.prepare("SELECT email FROM app_users WHERE id=?").bind(session.user_id).first())?.email);
        const now = Date.now();
        let nextStatus = task.status, eventType = action, evidenceJson = null;

        if (action === "start") {
          if (task.status === "completed") return json({ ok: false, error: "Completed tasks cannot be restarted." }, 409);
          nextStatus = "in_progress";
        } else if (action === "notes") {
          if (!note) return json({ ok: false, error: "A note is required." }, 400);
        } else if (action === "status") {
          const requested = String(body.status || "");
          if (!["pending", "in_progress", "blocked", "verification"].includes(requested)) {
            return json({ ok: false, error: "Manual status must be pending, in_progress, blocked, or verification. Completion requires verified evidence." }, 400);
          }
          if (!note) return json({ ok: false, error: "A note is required for manual status changes." }, 400);
          nextStatus = requested;
        } else if (action === "verification") {
          const conclusion = String(body.conclusion || "");
          const commitSha = String(body.commitSha || "").trim();
          const runUrl = String(body.runUrl || "").trim();
          const testSummary = String(body.testSummary || "").trim().slice(0, 1000);
          if (!["success", "failure", "cancelled", "skipped"].includes(conclusion) || !/^[a-f0-9]{40}$/i.test(commitSha)) {
            return json({ ok: false, error: "Provide a valid workflow conclusion and 40-character commit SHA." }, 400);
          }
          if (task.status !== "verification") return json({ ok: false, error: "Move the task to verification before submitting evidence." }, 409);
          // Evidence submitted through this endpoint is recorded, not trusted as CI proof.
          // A later signed GitHub webhook is required to mark the task completed.
          nextStatus = conclusion === "success" ? "verification" : "blocked";
          evidenceJson = JSON.stringify({ conclusion, commitSha, runUrl: /^https:\/\//.test(runUrl) ? runUrl.slice(0, 500) : "", testSummary, verifiedAtMillis: now });
        }

        await env.DB.batch([
          env.DB.prepare("UPDATE tracker_tasks SET status=?,updated_at_ms=?,verification_json=CASE WHEN ? IS NULL THEN verification_json ELSE ? END WHERE id=?")
            .bind(nextStatus, now, evidenceJson, evidenceJson, taskId),
          env.DB.prepare("INSERT INTO tracker_task_events(id,task_id,actor_email,event_type,previous_status,new_status,note,evidence_json,created_at_ms) VALUES(?,?,?,?,?,?,?,?,?)")
            .bind(crypto.randomUUID(), taskId, actor, eventType, task.status, nextStatus, note || null, evidenceJson, now)
        ]);
        return json({ ok: true, taskId, status: nextStatus, updatedAtMillis: now });
      }

   if(path==="/data" && request.method==="GET"){
    const row=await env.DB.prepare("SELECT data_json,updated_at FROM app_data WHERE user_id=?").bind(session.user_id).first();
    return json({ok:true,data:row?JSON.parse(row.data_json):null,updatedAt:row?.updated_at||null});
   }
   if(path==="/data" && request.method==="PUT"){
    const body=await request.json(), data=body.data;
    if(!data||typeof data!=="object") return json({error:"Invalid data payload."},400);
    const raw=JSON.stringify(data); if(raw.length>4500000) return json({error:"Data is too large. Please reduce logo image size."},413);
    await env.DB.prepare("INSERT INTO app_data(id,user_id,data_json,updated_at) VALUES(?,?,?,CURRENT_TIMESTAMP) ON CONFLICT(id) DO UPDATE SET data_json=excluded.data_json,updated_at=CURRENT_TIMESTAMP").bind(session.user_id,session.user_id,raw).run();
    return json({ok:true,savedAt:new Date().toISOString()});
   }

   if(path==="/backup" && request.method==="POST"){
    const result=await sendBackup(env,session.user_id);
    if(!result.ok) return json({error:"Email backup failed",detail:result.error},502);
    return json({ok:true,message:"Backup email accepted by Resend and sent to "+result.email,filename:result.filename,backupId:result.backupId});
   }
   if(path==="/logout" && request.method==="POST"){await env.DB.prepare("DELETE FROM sessions WHERE token=?").bind(auth).run();return json({ok:true});}
   return json({error:"Not found"},404);
  } catch(e) { return json({error:"Server error",detail:String(e?.message||e)},500); }
 },
 async scheduled(event,env,ctx) {
  if(!env.DB || !env.RESEND_API_KEY) return;
  const users=await env.DB.prepare("SELECT id FROM app_users").all();
  for(const user of (users.results||[])) {
   const result=await sendBackup(env,user.id);
   if(!result.ok) console.error("Scheduled backup failed",user.id,result.error);
  }
 }
};
