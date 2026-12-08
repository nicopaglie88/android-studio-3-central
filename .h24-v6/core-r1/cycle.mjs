import {digest,verifiedCommit} from './transport.mjs';
const running=new Set(['queued','requested','waiting','pending','in_progress']);
export async function cycle({kind,at,ledger,provider,hint=null,launch=true,now=()=>Math.floor(Date.now()/1000),uuid=()=>crypto.randomUUID()}){
 const t=now();
 const hinted=kind==='private_completion_hint';
 if((!hinted&&kind!=='existing_core_tick')||!Number.isSafeInteger(at)||at>t+3||t-at>120)return [];
 if(hinted&&(!/^[a-zA-Z0-9._:-]{1,120}$/.test(hint?.claim??'')||!Number.isSafeInteger(hint?.run)||hint.run<1))return [];
 let next=null;
 const events=[];
 const start=async (a,c,k,preflight=false)=>{
  if(!launch||(!preflight&&!await provider.preflight(a)))return;
  const lease=uuid(); if(!await ledger.begin(c,lease,now()))return;
  // Do not dispatch if the pause, mapping or quota switched between reservation and barrier.
  if(!await ledger.authorizable(c,now()))return;
  let native;
  try{native=await provider.dispatch(a,k,c,lease);}catch{return;}
  if(native&&await ledger.noteRun(c,native,now()))events.push({state:'accepted',run:native,project:a.project_id,step:a.step_id,revision:a.plan_revision,at:now()});
  else events.push({state:'uncertain',project:a.project_id});
 };
 for(const a of hinted?await ledger.open(hint.claim):await ledger.open()){
  if(!a.provider_entered_at&&ledger.recoverBeforeProvider){
   if(hinted)continue;
   if(a.submission_ref && !await ledger.recoverBeforeProvider?.(a.claim_ref,now()))continue;
   if(await ledger.releaseUnentered?.(a.claim_ref,now()))continue;
   await start(a,a.claim_ref,a.correlation);continue;
  }
  let n=a.native_run;
  if(!n){
   const hit=await provider.findExact(a,a.correlation,a.claim_ref);
   if(!hit||(hinted&&hit.id!==hint.run)||!await ledger.noteRun(a.claim_ref,hit.id,now()))continue;
   n=hit.id;
  }
  if(hinted&&n!==hint.run)continue;
  const run=await provider.read(a,n,a.correlation,a.claim_ref);
  if(!run)continue;
  const current={...a,native_run:n};
  if(running.has(run.status)){if(run.status==='in_progress')await ledger.markStarted?.(current,run,now());continue;}
  const proof=run.status==='completed'&&run.conclusion==='success'?await provider.readProof(a,a.correlation,run,a.claim_ref):null;
  const x=verifiedCommit(a,a.correlation,run,proof,now());
  if(x&&await ledger.close(a.claim_ref,x,now())){
   next=await ledger.completed?.(a.claim_ref);
   events.push({state:'verified',run:n,project:a.project_id,step:a.step_id,revision:a.plan_revision,providerFinishedAt:x.finishedAt,verifiedAt:now(),receipt:a.claim_ref});
  }else if(run.status==='completed'&&run.conclusion!=='success'&&await ledger.closeFailure?.(current,run,now())){
   events.push({state:'failed',run:n});
  }else if(await ledger.quarantine?.(current,run,now(),proof)){events.push({state:'quarantined',run:n});}
 }
 if(!launch||(hinted&&!next?.next_step))return events;
 for(const a of await ledger.eligible(now())){
  if(hinted&&(a.project_id!==next.next_project||a.step_id!==next.next_step||a.plan_revision!==next.next_revision))continue;
  if(!await provider.preflight(a))continue;
  const c=uuid(),k=await digest(a);
  if(!await ledger.reserve(a,c,k,now()))continue;
  await start(a,c,k,true);
 }
 return events;
}
