import {normalizeBoundWorkflowEvents} from './cf-workflow-binding-events.mjs';
const ms=x=>Number.isSafeInteger(x)&&x>0;
const state=state=>({state});
const iso=x=>new Date(x).toISOString();
const evidenceKeys=['requestId','workerReleaseId','nonce','recipeSha','oneBatch','cap'];
const equal=(a,b)=>a&&b&&evidenceKeys.every(k=>a[k]===b[k]);

// Call only with history read from the pinned private Workflow binding. The graph
// pin is independent release configuration; it is not guessed from a Queue message.
export function projectBoundBatchStart(c,receipt,events){
 const e=c?.expected;
 if(c?.scope!=='TEST'||![e?.workflowId,e?.graphVersion,e?.release,e?.instanceId,e?.step].every(x=>typeof x==='string'&&x)||!receipt?.requestId)return state('invalid');
 const a=normalizeBoundWorkflowEvents({scope:'TEST',instanceId:e.instanceId,releaseId:e.release,step:e.step,nonce:c.nonce,recipeSha:c.recipeSha,openedAt:c.openedAt,returnBefore:c.returnBefore},events);
 if(a.state!=='ready')return state(a.state);
 const start=events.find(x=>x.type==='workflow_started'), finish=events.find(x=>x.type==='workflow_completed');
 if(!ms(start?.timestamp)||!ms(finish?.timestamp))return state('invalid');
 const raw=finish.output;const attemptEnd=events.find(x=>x.type==='attempt_completed'&&x.stepName===e.step);
 let attempt=attemptEnd?.output;
 if(typeof attempt==='string'){try{attempt=JSON.parse(attempt);}catch{return state('invalid');}}
 if(!raw||Object.keys(raw).length!==evidenceKeys.length||raw.requestId!==receipt.requestId||raw.workerReleaseId!==receipt.workerRelease||
  receipt.workerRelease!==e.release||raw.oneBatch!==true||!ms(raw.cap)||raw.cap>512||
  (attempt!=null&&!equal(attempt,raw)))return state('invalid');
 const summary={requestId:raw.requestId,release:raw.workerReleaseId,oneBatch:true,cap:raw.cap};
 const first=iso(a.startedMs),last=iso(a.finishedMs);
 return {state:'observed',readback:{...e,readSource:'pinned_workflow_binding',run:{
  versionId:e.graphVersion,queued:null,start:iso(start.timestamp),end:iso(finish.timestamp),
  status:'complete',success:true,error:null,output:summary,step_count:1,
  steps:[{name:e.step,start:first,end:last,success:true,type:'step',output:attempt==null?null:JSON.stringify(summary),
         attempts:[{start:first,end:last,success:true,error:null}],config:{retries:{limit:0}}}]
 }}};
}
export function verifyClockAudit(text){
 if(typeof text!=='string'||text.length>500)return false;
 try{const x=JSON.parse(text.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,''));
 return !!x&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).length===3&&
 typeof x.wrapperStartUtc==='string'&&/Z$/.test(x.wrapperStartUtc)&& 
 Date.parse(x.wrapperStartUtc)===Date.parse('2026-12-09T03:08:32.037Z')&&x.modelStartUtc===null&&x.providerState==='queued';
 }catch{return false;}
}
