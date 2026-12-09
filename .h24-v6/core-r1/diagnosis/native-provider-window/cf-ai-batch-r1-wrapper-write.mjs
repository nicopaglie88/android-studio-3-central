import {inspectBatchWrapperStart} from './cf-ai-batch-r1-wrapper-start.mjs';

// The registry confirms one prior effect boundary and an exact persisted acceptance.
// This operation is historical reconciliation only: it never submits, queues or
// evaluates an authorization for a new job.
export function makeBatchWrapperStartWriter({scope,db}={}){
 if(scope!=='TEST'||typeof db?.prepare!=='function')throw Error('batch_wrapper_writer_test_only');
 const first=(s,...a)=>db.prepare(s).bind(...a).first();
 const link=`FROM h24_ai_r1_batch_wrapper_pin_test w
      JOIN h24_ai_r1_batch_receipt_test r USING(claim_ref)
      JOIN h24_ai_r1_batch_pin_test p USING(claim_ref)
      WHERE r.claim_ref=? AND w.workflow_id=? AND w.instance_id=? AND w.graph_version=? 
      AND w.worker_release=? AND w.step_name=? AND w.accepted_ms=? AND r.request_id=?
      AND r.fence=p.fence AND r.model=p.model AND r.project_id=p.project_id AND r.step_id=p.step_id AND r.policy_revision=p.policy_revision`;
 return async (claim,independentRead)=>{
  if(typeof claim!=='string'||!claim.trim()||claim.length>150)return {state:'unverified'};
  const a=inspectBatchWrapperStart(independentRead);
  if(a.state!=='wrapper_started')return a;
  const e=independentRead.expected,r=independentRead.receipt;
  const key=[claim,e.workflowId,e.instanceId,e.graphVersion,e.release,e.step,a.providerAcceptedMs,r.requestId];
  try{
   const window=await first('SELECT r.opened_ms,r.expires_ms '+link,...key);
   if(!Number.isSafeInteger(window?.opened_ms)||!Number.isSafeInteger(window.expires_ms)||
    a.providerAcceptedMs<window.opened_ms||a.providerAcceptedMs>window.expires_ms||
    a.executorStartMs>window.expires_ms)return {state:'reconcile'};
   // The later boundary is an observed wrapper attempt inside the admitted effect window,
   // not the provider's queued timestamp and not the time of generation.
   const startedAt=Math.floor(Math.max(window.opened_ms,a.executorStartMs)/1000);
   const fit=` AND p.project_id=h24_step_dispatch_v1.project_id AND p.step_id=h24_step_dispatch_v1.step_id
      AND p.plan_revision=h24_step_dispatch_v1.plan_revision AND p.policy_revision=h24_step_dispatch_v1.policy_revision 
      AND p.request_key=h24_step_dispatch_v1.request_key AND p.decision_id=h24_step_dispatch_v1.decision_id
      AND r.opened_ms=? AND r.expires_ms=?`;
   const out=await first(`UPDATE h24_step_dispatch_v1 SET state='running',started_at=?,exec_ref=?,reason=NULL
     WHERE claim_ref=? AND state='uncertain' AND reason='workers_ai_batch_provider_entered' 
      AND started_at IS NULL AND (exec_ref IS NULL OR exec_ref=?)
      AND EXISTS(SELECT 1 ${link}${fit}) RETURNING claim_ref`,
      startedAt,a.nativeRef,claim,a.nativeRef,...key,window.opened_ms,window.expires_ms);
   const after=await first(`SELECT state,started_at,exec_ref FROM h24_step_dispatch_v1 WHERE claim_ref=?
      AND EXISTS(SELECT 1 ${link}${fit})`,claim,...key,window.opened_ms,window.expires_ms);
   if(!after||after.started_at!==startedAt||after.exec_ref!==a.nativeRef||!['running','completed','failed'].includes(after.state))
     return {state:'reconcile'};
   return {state:out?.claim_ref===claim?'started':'duplicate',startedAt,nativeRef:a.nativeRef,
    providerQueueStatus:a.providerQueueStatus,modelStartMs:null};
  }catch{return {state:'reconcile'};}
 };
}
