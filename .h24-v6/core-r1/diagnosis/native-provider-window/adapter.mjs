// H24: capability adapter only. D1 owns leases, state, and successor outbox.
const SHA=/^[a-f0-9]{40}$/; const DIGEST=/^[a-f0-9]{64}$/; const NONCE=/^[a-f0-9]{32}$/;
const TASK_ID=/^task_[A-Za-z0-9_-]{16,96}$/;
const exact=(a,b)=>a.project===b.project&&a.task===b.task&&a.revision===b.revision&&a.policyRevision===b.policyRevision&&a.base===b.base&&a.environment===b.environment&&a.branch===b.branch;
const result=(state,reason)=>({state,reason});
function eligible(c,g){return g?.eligible===true&&g.privateEnvironment===true&&g.shortQuotaVerified===true&&g.weeklyQuotaVerified===true&&g.includedOnly===true&&g.zeroExtraSpend===true&&exact(c,g)&&g.environmentHead===c.base&&SHA.test(c.base)&&NONCE.test(c.nonce)&&Number.isSafeInteger(g.now)&&Number.isSafeInteger(g.deadline)&&g.deadline>g.now&&typeof g.allowlistedTaskText==='string'&&g.allowlistedTaskText.length>0&&g.allowlistedTaskText.length<4000;}
function receipt(x){if(typeof x?.id!=='string'||!TASK_ID.test(x.id)||typeof x.url!=='string')return false;return x.url==='https://chatgpt.com/codex/tasks/'+x.id;}
function command(c,g){return ['cloud','exec','--env',c.environment,'--branch',c.branch,'--attempts','1',`H24 ${c.nonce}\nLavoro: ${c.project}/${c.task}/${c.revision}.\nVerifica che il commit sia esattamente ${c.base}; altrimenti fermati senza modifiche.\nLavora solo in copia privata. Niente pubblicazione, deploy, credenziali, rete non necessaria o altri incarichi.\n${g.allowlistedTaskText}`];}
// enter: atomically consumes a fenced lease + rechecks project, policy, budget and expiry.
// A thrown transport error after enter never means it is safe to submit again.
export async function start(c,{policy,enter,submit,recordReceipt,now=()=>Math.floor(Date.now()/1000)}){const gate=await policy(c);if(!eligible(c,gate))return result('blocked','policy_scope_budget_or_base');const args=command(c,gate);const won=await enter(c,gate);if(won?.entered!==true||won.nonce!==c.nonce)return result('blocked','entry_not_won');if(!Number.isSafeInteger(won.expiresAt)||now()>=Math.min(won.expiresAt,gate.deadline))return result('uncertain','entry_expired_before_submit');try{const x=await submit(args);if(!receipt(x))return result('uncertain','receipt_unverified');if(typeof recordReceipt!=='function'||!(await recordReceipt(c,x)))return result('uncertain','receipt_not_persisted');return {state:'accepted',id:x.id,url:x.url};}catch{return result('uncertain','provider_entry_unknown');}}
// lookup must use a supported, authenticated provider read. If listing has no exact
// correlation field, the caller must use an already persisted native ID or quarantine.
// No assumptions based on matching titles, timestamps alone, or silence.
export async function reconcile(c,{lookup,proofCheck},savedReceipt=null){let hits;try{hits=await lookup(c,savedReceipt);}catch{return result('uncertain','lookup_unavailable');}if(!Array.isArray(hits)||hits.length!==1)return result('uncertain','no_unique_native_match');const r=hits[0];if(!receipt(r)||r.environmentId!==c.environment||(savedReceipt?(!receipt(savedReceipt)||r.id!==savedReceipt.id||r.url!==savedReceipt.url):r.correlation!==c.nonce))return result('uncertain','receipt_scope_mismatch');if(r.status==='failed'||r.status==='cancelled')return {...result('native_failure',r.status),id:r.id,url:r.url};if(r.status!=='completed')return {...result('pending','native_not_completed'),id:r.id,url:r.url};let p;try{p=await proofCheck(c,r);}catch{return result('unverified','proof_unavailable');}if(p?.verified!==true||p.base!==c.base||p.nonce!==c.nonce||p.project!==c.project||p.task!==c.task||p.revision!==c.revision||p.id!==r.id||!DIGEST.test(p.sha256))return result('unverified','proof_scope_or_content');const timeOk=Number.isSafeInteger(r.startedAt)&&Number.isSafeInteger(r.finishedAt)&&r.startedAt>0&&r.finishedAt>=r.startedAt;if(!timeOk||typeof p.ref!=='string'||!p.ref.trim()||p.ref.length>2048)return result('unverified','missing_proof_ref_or_native_timing');return {state:'verified',id:r.id,url:r.url,sha256:p.sha256,startedAt:r.startedAt,finishedAt:r.finishedAt,proofRef:p.ref};}

export async function recoverReceipt(c,expectedId,{lookup,recordReceipt}){
 if(typeof recordReceipt!=='function')return null;
 try { const a=await lookup(c,null); if(!Array.isArray(a)||a.length!==1)return null;
 const r=a[0];if(!receipt(r)||r.id!==expectedId||r.correlation!==c.nonce||r.environmentId!==c.environment)return null;
 const x={id:r.id,url:r.url};return await recordReceipt(c,x)?{receipt:x,run:r}:null;
 }catch{return null;}
}
