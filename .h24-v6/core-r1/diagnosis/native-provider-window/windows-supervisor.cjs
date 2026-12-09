// H24 TEST candidate; never install/point at the existing R7 canary.
// Transport and give-effect are explicit ports, not a way to run commands from a message.
const scalar=x=>typeof x==='string'&&x.length>0&&x.length<=512&&x.trim()===x;
const num=x=>Number.isSafeInteger(x)&&x>0;
const digest=x=>typeof x==='string'&&/^[a-f0-9]{64}$/.test(x);
const compare=['project','step','revision','policyRevision','recipe','base','fence','id','sourceRef','requestKey','decisionId'];
const validLease=x=>x&&[x.project,x.step,x.recipe,x.id,x.sourceRef,x.requestKey].every(scalar)&&
 [x.revision,x.policyRevision,x.fence,x.expiresAt,x.decisionId].every(num)&&digest(x.base);
const trusted=(x,t,now)=>x?.active===true&&x.zeroExtraSpend===true&&
 compare.every(k=>x[k]===t[k])&&num(now)&&num(x.leaseWindowEnd)&&
 x.leaseWindowEnd<=t.expiresAt&&x.leaseWindowEnd>now;
const outcome=state=>({state});
async function servicePass(p) {
 try{
  if(p.abort())return outcome('stopped');
  const current=await p.reconcile();
  if(p.abort())return outcome('stopped');
  if(current?.state==='disabled'&&current.authoritative===true)return outcome('stopped');
  if(current?.state!=='idle'||current.authoritative!==true)return outcome('reconcile');
  const next=await p.receive();
  if(next?.state==='empty'&&next.authoritative===true)return outcome('idle');
  if(p.abort()||next?.state!=='leased'||next.authoritative!==true||!validLease(next.lease))return outcome('reconcile');
  const lease=Object.freeze(Object.fromEntries([...compare,'expiresAt'].map(k=>[k,next.lease[k]])));
  if(!trusted(await p.currentAuthorization(lease),lease,p.now())||p.abort())return outcome('blocked');
  // Adapter journals/fences atomically and revalidates exact policy/capability before enter.
  const entered=await p.enter(lease);
  if(p.abort()||entered?.state!=='entered'||entered.id!==lease.id||entered.fence!==lease.fence)return outcome('reconcile');
  if(!trusted(await p.currentAuthorization(lease),lease,p.now())||p.abort())return outcome('reconcile');
  // Adapter executes only the local, pinned, authorized recipe. Input is not a shell command.
  const result=await p.execute(lease);
  if(p.abort()||!digest(result?.artifactSha256)||!scalar(result.artifactRef))return outcome('reconcile');
  const closed=await p.close(lease,Object.freeze({artifactRef:result.artifactRef,artifactSha256:result.artifactSha256}));
  if(closed?.state!=='verified'||closed.id!==lease.id||closed.fence!==lease.fence||
     closed.artifactSha256!==result.artifactSha256||closed.artifactRef!==result.artifactRef)return outcome('reconcile');
  return outcome('verified');
 }catch{return outcome('reconcile');}
}
async function runServiceSupervisor(p) {
 while(!p.abort()){
  const current=await servicePass(p);
  if(current.state==='stopped')return current;
  // wait is a bounded cancellation-aware transport wait/local service backoff, not a timer per job.
  // Never run an unbounded retry loop around a provider call.
  if(p.abort()||await p.wait(current.state)!==true)return outcome('stopped');
 }
 return outcome('stopped');
}

module.exports={servicePass,runServiceSupervisor};
