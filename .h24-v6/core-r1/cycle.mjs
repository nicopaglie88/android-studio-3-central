import {digest,verifiedCommit} from './transport.mjs';
const running=new Set(['queued','requested','waiting','pending','in_progress']);
export async function cycle({kind,at,ledger,provider,now=()=>Math.floor(Date.now()/1000),uuid=()=>crypto.randomUUID()}){
 const t=now();
 if(kind!=='existing_core_tick'||!Number.isSafeInteger(at)||at>t+3||t-at>120)return [];
 const events=[], occupied=new Set();
 const start=async (a,c,k)=>{
  if(!await provider.preflight(a)||!await ledger.begin(c,uuid(),now()))return;
  // Do not dispatch if the pause, mapping or quota switched between reservation and barrier.
  if(!await ledger.authorizable(c,now()))return;
  let native;
  try{native=await provider.dispatch(a,k,c);}catch{return;}
  if(native&&await ledger.noteRun(c,native,now()))events.push({state:'accepted',run:native});
  else events.push({state:'uncertain',project:a.project_id});
 };
 for(const a of await ledger.open()){
  occupied.add(a.project_id);
  if(a.state==='reserved'&&!a.submission_ref){await start(a,a.claim_ref,a.correlation);continue;}
  let n=a.native_run;
  if(!n){
   const hit=await provider.findExact(a,a.correlation,a.claim_ref);
   if(!hit||!await ledger.noteRun(a.claim_ref,hit.id,now()))continue;
   n=hit.id;
  }
  const run=await provider.read(a,n,a.correlation,a.claim_ref);
  if(!run)continue;
  const current={...a,native_run:n};
  if(running.has(run.status)){if(run.status==='in_progress')await ledger.markStarted?.(current,run,now());continue;}
  const proof=await provider.readProof(a,a.correlation,run,a.claim_ref);
  const x=verifiedCommit(a,a.correlation,run,proof,now());
  if(x&&await ledger.close(a.claim_ref,x,now())){
   occupied.delete(a.project_id);events.push({state:'verified',run:n});
  }else if(run.status==='completed'&&run.conclusion!=='success'&&await ledger.closeFailure?.(current,run,now())){
   occupied.delete(a.project_id);events.push({state:'failed',run:n});
  }
 }
 for(const a of await ledger.eligible(now())){
  if(occupied.has(a.project_id)||!await provider.preflight(a))continue;
  const c=uuid(),k=await digest(a);
  if(!await ledger.reserve(a,c,k,now()))continue;
  occupied.add(a.project_id);await start(a,c,k);
 }
 return events;
}
