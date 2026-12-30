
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
  const cors = { "Access-Control-Allow-Origin":allowedOrigins.has(origin)?origin:"https://alawala-aluminium.gayan86000.workers.dev", "Vary":"Origin", "Access-Control-Allow-Methods":"GET,POST,PUT,OPTIONS", "Access-Control-Allow-Headers":"Content-Type,Authorization", "Content-Type":"application/json; charset=utf-8", "Cache-Control":"no-store" };
  const json=(o,s=200)=>new Response(JSON.stringify(o),{status:s,headers:cors});
  if(request.method==="OPTIONS") return new Response(null,{headers:cors});
  const path=new URL(request.url).pathname;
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

   if(path==="/admin/overview" && request.method==="GET"){
    if(!(await isOwnerAdmin(session,env))) return json({ok:false,error:"Owner administrator access required."},403);
    const users=await env.DB.prepare("SELECT COUNT(*) AS n FROM app_users").first();
    return json({ok:true,overview:{totalAccounts:Number(users?.n||0),pendingPayments:0,activePremium:0}});
   }
   if(path==="/admin/users" && request.method==="GET"){
    if(!(await isOwnerAdmin(session,env))) return json({ok:false,error:"Owner administrator access required."},403);
    const rows=await env.DB.prepare("SELECT id,username,created_at FROM app_users ORDER BY rowid ASC LIMIT 500").all();
    return json({ok:true,users:(rows.results||[]).map(row=>({...row,email:null,email_verified_at_ms:null,premium_code:null,plan:"free",status:"free"}))});
   }
   if(path==="/admin/payments" && request.method==="GET"){
    if(!(await isOwnerAdmin(session,env))) return json({ok:false,error:"Owner administrator access required."},403);
    return json({ok:true,requests:[]});
   }
   if(path==="/owner/tracker/tasks" && request.method==="GET"){
    if(!(await isOwnerAdmin(session,env))) return json({ok:false,error:"Owner administrator access required."},403);
    return json({ok:true,tasks:[]});
   }
   if(path==="/owner/tracker/summary" && request.method==="GET"){
    if(!(await isOwnerAdmin(session,env))) return json({ok:false,error:"Owner administrator access required."},403);
    return json({ok:true,summary:{total:0,counts:{pending:0,in_progress:0,blocked:0,verification:0,completed:0},completedPercent:0}});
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
