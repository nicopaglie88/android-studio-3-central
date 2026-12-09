const invalid=()=>({state:'unverified'});
const name=x=>typeof x==='string'&&/^[A-Za-z0-9_ -]{1,140}$/.test(x);
const request=x=>typeof x==='string'&&/^[A-Za-z0-9_-]{20,100}$/.test(x);
const finite=x=>Number.isSafeInteger(x)&&x>0;
const fields=['workflowId','instanceId','graphVersion','release','step'];
const envelopeKeys=['requestId','release','oneBatch','cap'];
const object=x=>x!==null&&typeof x==='object'&&!Array.isArray(x);

// The caller resolves the graph pin and reads the native Workflow and the durable
// receipt through independent trusted ports. No event may populate these arguments.
// This pure check never writes a started_at, never invokes a provider and never
// interprets a queued receipt as the start of model inference.
export function inspectBatchWrapperStart(a){
 const e=a?.expected, r=a?.receipt, v=a?.readback, w=v?.run;
 if(a?.scope!=='TEST'||!fields.every(k=>name(e?.[k])&&e[k]===v?.[k])||
  !request(r?.requestId)||r.workerRelease!==e.release||!['queued','running'].includes(r.status)||
  !finite(r.recordedAtMs)||w?.versionId!==e.graphVersion||w.status!=='complete'||w.success!==true||w.error!=null||
  w.step_count!==1||!Array.isArray(w.steps)||w.steps.length!==1)return invalid();
 const step=w.steps[0];
 if(step?.name!==e.step||step.success!==true||step.type!=='step'||step.config?.retries?.limit!==0||
 !Array.isArray(step.attempts)||step.attempts.length!==1||step.attempts[0]?.success!==true||
 step.attempts[0].error!=null||step.attempts[0].start!==step.start||step.attempts[0].end!==step.end)return invalid();
 const t=[w.start,step.start,step.end,w.end].map(x=>Date.parse(x));
 const binding=v.readSource==='pinned_workflow_binding'&&w.queued===null;
 const queued=Date.parse(w.queued);
 if((!binding&&(!finite(queued)||queued>t[0]))||t.some(x=>!finite(x))||t.some((x,i)=>i>0&&x<t[i-1])||
 r.recordedAtMs<t[1]||r.recordedAtMs>t[2])return invalid();
 let stepData;
 if(binding&&step.output===null){stepData=w.output;}
 else {if(typeof step.output!=='string'||step.output.length>2500)return invalid();try{stepData=JSON.parse(step.output);}catch{return invalid();}}
 const same=x=>object(x)&&Object.keys(x).length===envelopeKeys.length&&envelopeKeys.every(k=>Object.hasOwn(x,k))&&
 x.requestId===r.requestId&&x.release===e.release&&x.oneBatch===true&&finite(x.cap)&&x.cap<=512;
 if(!same(stepData)||!same(w.output)||stepData.cap!==w.output.cap)return invalid();
 return {state:'wrapper_started',nativeRef:'workers-ai-batch:'+r.requestId,executorStartMs:t[1],providerAcceptedMs:r.recordedAtMs,
   providerQueueStatus:r.status,modelStartMs:null,wrapperRelease:e.release,workflowInstanceId:e.instanceId};
}
