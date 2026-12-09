const scalar=(x,n)=>typeof x==='string'&&x.length>0&&x.length<=n&&x.trim()===x;
const num=x=>Number.isSafeInteger(x)&&x>=0;
const hex=(x,n)=>typeof x==='string'&&x.length===n&&/^[a-f0-9]+$/.test(x);
const st=state=>({state});
const terminal=['workflow_completed','workflow_terminated','workflow_errored'];
// Source must be the authenticated Workflow `subscribe` binding for the fixed workflow, not a JSON webhook.
// Worker release is a separate attestation from Workflow graph version; never infer one from the other.
export function normalizeBoundWorkflowEvents(c,messages){
 if(c?.scope!=='TEST'||![c.instanceId,c.releaseId,c.step].every(x=>scalar(x,150))||
    !hex(c.nonce,32)||!hex(c.recipeSha,64)||!num(c.openedAt)||!num(c.returnBefore)||c.openedAt>=c.returnBefore||
    !Array.isArray(messages)||messages.length>64)return st('invalid');
 try{
  const byId=new Map();
  for(const a of messages){
   if(a?.instanceId!==c.instanceId||!num(a.eventId)||!num(a.timestamp)||a.timestamp<c.openedAt||a.timestamp>c.returnBefore)return st('invalid');
   const prev=byId.get(a.eventId);
   if(prev&&JSON.stringify(prev)!==JSON.stringify(a))return st('invalid');
   if(!prev)byId.set(a.eventId,a);
  }
  const ev=[...byId.values()].sort((a,b)=>a.eventId-b.eventId);
  if(ev.some((x,i)=>i>0&&x.timestamp<ev[i-1].timestamp))return st('invalid');
  const end=ev.filter(x=>terminal.includes(x.type));
  if(end.length===0)return st('pending');
  if(end.length!==1||end[0]!==ev.at(-1))return st('invalid');
  if(end[0].type!=='workflow_completed')return st('terminal_failure');
  const started=ev.filter(x=>x.type==='workflow_started');
  const exact=ev.filter(x=>x.stepName===c.step);
  const a=exact.filter(x=>x.type==='attempt_started'),b=exact.filter(x=>x.type==='attempt_completed');
  if(started.length!==1||a.length!==1||b.length!==1||exact.some(x=>x.type==='attempt_errored')||
     !num(a[0].attempt)||a[0].attempt!==b[0].attempt||
     !(started[0].eventId<a[0].eventId&&a[0].eventId<b[0].eventId&&b[0].eventId<end[0].eventId))
   return st('invalid');
  let p=started[0].params;
  if(typeof p==='string'&&p.length<500)p=JSON.parse(p);
  const o=end[0].output;
  if(p?.nonce!==c.nonce||p.recipeSha!==c.recipeSha||o?.nonce!==c.nonce||o.recipeSha!==c.recipeSha||
     o.workerReleaseId!==c.releaseId||o==null||typeof o!=='object'||Array.isArray(o))return st('invalid');
  const bytes=JSON.stringify(o);
  if(!bytes||new TextEncoder().encode(bytes).length>12000)return st('invalid');
  return Object.freeze({state:'ready',instanceId:c.instanceId,workerReleaseId:c.releaseId,startedMs:a[0].timestamp,
     finishedMs:b[0].timestamp,terminalMs:end[0].timestamp,artifactJson:bytes});
 }catch{return st('invalid');}
}
