const id=x=>typeof x==='string'&&/^[A-Za-z0-9._:-]{1,150}$/.test(x);
const result=state=>({state});
// This relay has no public fetch endpoint and does not choose recipes, credentials, policies or targets.
// Each queue message contains only a kind and a claim ID. The trusted ports read the current/verified ledger.
export function makeWorkflowRelay({scope,queue}) {
 if(scope!=='TEST'||!id(queue))throw Error('workflow_relay_test_only');
 return async (queueName,body,p)=>{
  if(queueName!==queue||body==null||typeof body!=='object'||Array.isArray(body)||
    Object.keys(body).length!==2||!id(body.claimRef)||!['start','watch'].includes(body.kind))return result('ignored');
  const claim=body.claimRef;
  try{
   if(body.kind==='start'){
    const a=await p.start(claim);
    if(a?.state==='already_recorded'||a?.state==='not_admitted')return result(a.state);
    if(a?.state!=='accepted')return result('reconcile');
    const sent=await p.send(Object.freeze({kind:'watch',claimRef:claim}));
    return result(sent===true?'watch_requested':'reconcile');
   }
   const t=await p.waitTerminal(claim);
   if(t?.state!=='terminal'||t.claimRef!==claim)return result('reconcile');
   const proof=await p.finish(claim);
   if(['already_recorded','duplicate','terminal_failure','unverified','conflict'].includes(proof?.state))return result(proof.state);
   if(proof?.state!=='verified')return result('reconcile');
   const next=await p.next(claim);
   if(next?.state==='not_admitted')return result('no_successor');
   if(next?.state!=='reserved'||!id(next.claimRef)||next.claimRef===claim)return result('reconcile');
   const sent=await p.send(Object.freeze({kind:'start',claimRef:next.claimRef}));
   return result(sent===true?'next_requested':'reconcile');
  }catch{return result('reconcile');}
 };
}
