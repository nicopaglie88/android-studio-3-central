// TEST-only reducer. A queue Worker with no HTTP handler must enforce the configured queue binding.
// Ports: lookup is a private AI binding read, get is an exact unique ledger read, verify is pure/read-only.
// finish must atomically recheck claim+correlation and record receipt+proof+outbox or reconcile. No dispatch here.
const SUCCESS='cf.workersAi.model.batch.succeeded', FAILURE='cf.workersAi.model.batch.failed';
const native=x=>typeof x==='string'&&/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/.test(x);
const correlation=x=>typeof x==='string'&&/^h24-[a-f0-9]{32}$/.test(x);
const scalar=x=>typeof x==='string'&&x.length>0&&x.length<=512&&x.trim()===x;
const state=s=>({state:s});
export async function receiveAiTerminal(c,queue,e,p) {
 const m=e?.metadata, stamp=Date.parse(m?.eventTimestamp), now=p.now();
 if(c?.scope!=='TEST'||![c.queue,c.account,c.subscription,c.model].every(scalar)||queue!==c.queue||
  !Number.isSafeInteger(now)||!Number.isFinite(stamp)||stamp>now+30000||
  m?.accountId!==c.account||m?.eventSubscriptionId!==c.subscription||m?.eventSchemaVersion!==1||
  e.source?.type!=='workersAi.model'||e.source?.modelName!==c.model||![SUCCESS,FAILURE].includes(e.type))
  return state('ignored');
 const original=e.payload?.requestId;
 const requestId=typeof original==='string'?original.replace(/^req-/,''):null;
 if(!native(requestId))return state('ignored');
 // A failure is resolved independently against a bound receipt; it cannot finish or enqueue.
 if(e.type===FAILURE)return state('failure_reconcile');
 let answer;
 try{const raw=await p.lookup(c.model,requestId);answer=raw?.result??raw;}catch{return state('retry');}
 if(['queued','running'].includes(answer?.status))return state('retry');
 if(answer?.status!=null&&!['succeeded','completed','success'].includes(answer.status))return state('unverified');
 const rows=answer?.responses, row=rows?.[0], item=row?.external_reference;
 if(!Array.isArray(rows)||rows.length!==1||row?.id!==0||row.success!==true||!correlation(item))
  return state('unverified');
 const body=row.result?.response??row.result?.choices?.[0]?.message?.content;
 if(typeof body!=='string'||body.length>12000||!body.trim())return state('unverified');
 try{
  const a=await p.get(item);
  if(!a||![a.claim,a.proofGate].every(scalar)||a.item!==item||a.model!==c.model||
    !['entered','verified'].includes(a.state)||!Number.isSafeInteger(a.enteredAt)||
    !Number.isSafeInteger(a.returnUntil)||stamp<a.enteredAt||stamp>a.returnUntil||
    (a.requestId!==null&&a.requestId!==requestId)||(a.state==='verified'&&a.requestId!==requestId))
   return state('unverified');
  const bytes=new TextEncoder().encode(body);
  const digest=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes)),b=>b.toString(16).padStart(2,'0')).join('');
  const proof=await p.verify(Object.freeze({claim:a.claim,item,proofGate:a.proofGate,body,digest,requestId}));
  if(proof?.ok!==true||!scalar(proof.ref))return state('unverified');
  const r=await p.finish(Object.freeze({claim:a.claim,model:c.model,item,requestId,digest,ref:proof.ref,
      proofGate:a.proofGate,eventAt:stamp}));
  if(r?.claim!==a.claim||r.requestId!==requestId||!['verified','duplicate','conflict','reconcile'].includes(r.state))
   return state('reconcile');
  return state(r.state);
 }catch{return state('reconcile');}
}
