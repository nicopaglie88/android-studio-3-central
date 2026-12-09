const consumeSql=`INSERT INTO h24_v6_codex_consumption_candidate(cause_claim,next_claim,project_id,step_id,plan_revision,request_key,decision_id,policy_revision)
SELECT o.claim_ref,?,o.project_id,q.step_id,q.plan_revision,h.request_key,h.decision_id,o.policy_revision
FROM h24_v6_codex_outbox_candidate o
JOIN h24_ready_queue_v1 q ON q.project_id=o.project_id AND q.policy_revision=o.policy_revision AND q.step_id=? AND q.plan_revision=? AND q.queue_status='CANDIDATE_PRECHECK'
JOIN h24_handoff_request h ON h.project_id=q.project_id AND h.source_ref=q.source_ref AND h.task=q.step_id AND h.revision=q.plan_revision
 AND h.decision_id=? AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
JOIN h24_project_policy p ON p.project_id=o.project_id AND p.mode='active' AND p.policy_revision=o.policy_revision
JOIN h24_v6_project_gate g ON g.project_id=o.project_id AND g.mode='isolated'
JOIN h24_v6_runtime r ON r.id=1 AND r.armed=1 AND r.zero_spend=1 AND r.budget_valid_until>unixepoch()
WHERE o.claim_ref=? AND o.project_id=? AND o.policy_revision=? AND o.state='pending' AND unixepoch()<?
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.task=h.task AND n.revision>h.revision)
 AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 a WHERE a.project_id=q.project_id AND (a.state IN ('reserved','uncertain','running') OR (a.step_id=q.step_id AND a.plan_revision=q.plan_revision)))
ON CONFLICT(cause_claim) DO NOTHING RETURNING next_claim`;

// Validate the transport at the caller; a Queue message carries only the outbox key.
// This code never starts the provider. The returned canonical claim must pass enter().
export function makeTestConsumer({db,scope,catalog}){
 if(scope!=='TEST'||typeof db?.prepare!=='function'||typeof catalog?.preflight!=='function')throw Error('codex_consumer_test_only');
 return async (outboxKey)=>{
  if(typeof outboxKey!=='string'||!outboxKey||outboxKey.length>180)return {state:'rejected'};
  const p=await catalog.preflight(outboxKey); // trusted, read-only H24/1 verification using CORE's catalog.
  if(p?.approved!==true||p.causeClaim!==outboxKey||!p.project||!p.task||!Number.isSafeInteger(p.revision)||!Number.isSafeInteger(p.policyRevision)||!Number.isSafeInteger(p.decisionId)||!Number.isSafeInteger(p.deadline))return {state:'pending'};
  const next=crypto.randomUUID();
  const row=await db.prepare(consumeSql).bind(next,p.task,p.revision,p.decisionId,outboxKey,p.project,p.policyRevision,p.deadline).first();
  return row?.next_claim===next?{state:'reserved',claimRef:next}:{state:'not_reserved'};
 };
}
