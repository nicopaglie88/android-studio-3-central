const text=x=>typeof x==='string'&&x.trim()!==''&&x.length<=2048;
const whole=x=>Number.isSafeInteger(x)&&x>0;

// Caller must authenticate the notification and resolve all of a from the trusted catalog.
// A callback can supply the predecessor key only. No routing, decision or quota in broker JSON.
// "entered" signals the barrier, NOT a provider start. Re-read uncertain; never redeliver blindly.
export function makeTestSuccessor({scope,db}){
 if(scope!=='TEST'||typeof db?.prepare!=='function'||typeof db.batch!=='function')
  throw Error('codex_successor_test_only');
 const st=(sql,...p)=>db.prepare(sql).bind(...p);
 return async (predecessor,a)=>{
  if(!text(predecessor)||a?.verified!==true||a.quotaVerified!==true||a.zeroExtraSpend!==true||
   ![a.project,a.step,a.source,a.request,a.checkpoint].every(text)||
   ![a.planRevision,a.policyRevision,a.decision,a.expiresAt].every(whole))return {state:'not_admitted'};
  const claimRef=crypto.randomUUID();
  try{
   const [created,entered,ack]=await db.batch([
    st(`INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state)
    SELECT q.project_id,q.step_id,q.plan_revision,h.request_key,h.decision_id,q.policy_revision,'native_callback',o.claim_ref,?,'reserved'
    FROM h24_v6_codex_outbox_candidate o
    JOIN h24_step_dispatch_v1 done ON done.claim_ref=o.claim_ref AND done.project_id=o.project_id
         AND done.policy_revision=o.policy_revision AND done.state='completed'
    JOIN h24_project_policy p ON p.project_id=o.project_id AND p.mode='active' AND p.policy_revision=o.policy_revision
    JOIN h24_v6_project_gate g ON g.project_id=o.project_id AND g.mode='isolated'
    JOIN h24_ready_queue_v1 q ON q.project_id=o.project_id AND q.policy_revision=o.policy_revision
         AND q.queue_status='CANDIDATE_PRECHECK'
    JOIN h24_v6_codex_successor_authorization_candidate z ON z.predecessor_ref=o.claim_ref
         AND z.project_id=q.project_id AND z.step_id=q.step_id AND z.plan_revision=q.plan_revision
         AND z.policy_revision=q.policy_revision AND z.source_ref=q.source_ref
         AND z.checkpoint_ref=q.checkpoint_ref AND (z.valid_until-unixepoch()) BETWEEN 1 AND 120
    JOIN h24_handoff_request h ON h.project_id=q.project_id AND h.source_ref=q.source_ref
         AND h.request_key=z.request_key AND h.decision_id=z.decision_id AND h.digest=z.request_digest
         AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
    WHERE o.claim_ref=? AND o.state='pending' AND q.project_id=? AND q.step_id=? AND q.plan_revision=?
      AND q.policy_revision=? AND q.source_ref=? AND h.request_key=? AND h.decision_id=? AND q.checkpoint_ref=?
      AND (?-unixepoch()) BETWEEN 1 AND 120
      AND EXISTS(SELECT 1 FROM sqlite_master WHERE type='trigger' AND name='h24_v6_codex_ack_successor_candidate')
      AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.task=h.task AND n.revision>h.revision)
      AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 x WHERE x.project_id=q.project_id AND x.state IN ('reserved','running','uncertain'))
    ON CONFLICT(project_id,step_id,plan_revision) DO NOTHING RETURNING claim_ref`,
    claimRef,predecessor,a.project,a.step,a.planRevision,a.policyRevision,a.source,a.request,a.decision,a.checkpoint,a.expiresAt),
    st("UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='codex_successor_entered' WHERE claim_ref=? AND cause_ref=? AND state='reserved' RETURNING claim_ref",claimRef,predecessor),
    st("SELECT claim_ref FROM h24_v6_codex_outbox_candidate WHERE claim_ref=? AND state='acked'",predecessor)
   ]);
   if(!created?.results?.length)return {state:'not_admitted'};
   if(created.results[0].claim_ref!==claimRef||entered?.results?.[0]?.claim_ref!==claimRef||
      ack?.results?.[0]?.claim_ref!==predecessor)return {state:'reconcile'};
   return {state:'entered',claimRef};
  }catch{return {state:'reconcile'};}
 };
}
