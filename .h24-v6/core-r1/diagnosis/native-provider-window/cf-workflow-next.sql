-- An authenticated R1 gate pins an exact successor. This is not a second ready queue.
CREATE TABLE h24_v6_workflow_next_test(
 predecessor_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_v6_workflow_proof_test(claim_ref),
 predecessor_digest TEXT NOT NULL,project_id TEXT NOT NULL,step_id TEXT NOT NULL,plan_revision INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL,source_ref TEXT NOT NULL,request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key),
 decision_id INTEGER NOT NULL,request_digest TEXT NOT NULL,checkpoint_ref TEXT NOT NULL,
 workflow_id TEXT NOT NULL,workflow_version TEXT NOT NULL,instance_id TEXT NOT NULL UNIQUE,
 nonce TEXT NOT NULL UNIQUE,recipe_sha TEXT NOT NULL,quota_ref TEXT NOT NULL,quota_until INTEGER NOT NULL,
 start_before INTEGER NOT NULL,return_before INTEGER NOT NULL,zero_cost INTEGER NOT NULL CHECK(zero_cost IN (0,1))
);
-- Candidate admission, predecessor acknowledgment and the one durable provider intent are one transaction.
CREATE TRIGGER h24_v6_workflow_next_attach_test AFTER INSERT ON h24_step_dispatch_v1
WHEN NEW.origin='native_callback' AND NEW.state='reserved' AND substr(NEW.claim_ref,1,4)='wfs_'
BEGIN
 INSERT INTO h24_v6_workflow_intent_test(claim_ref,workflow_id,workflow_version,instance_id,nonce,recipe_sha,request_digest,
  checkpoint_ref,quota_ref,quota_until,start_before,return_before,zero_cost)
 SELECT NEW.claim_ref,z.workflow_id,z.workflow_version,z.instance_id,z.nonce,z.recipe_sha,z.request_digest,
  z.checkpoint_ref,z.quota_ref,z.quota_until,z.start_before,z.return_before,z.zero_cost
 FROM h24_v6_workflow_next_test z JOIN h24_v6_workflow_proof_test o ON o.claim_ref=z.predecessor_ref
 JOIN h24_step_dispatch_v1 d ON d.claim_ref=o.claim_ref AND d.state='completed' AND d.project_id=z.project_id AND d.policy_revision=z.policy_revision
 JOIN h24_ready_step_v1 q ON q.project_id=d.project_id AND q.step_id=d.step_id AND q.plan_revision=d.plan_revision
  AND q.policy_revision=d.policy_revision AND q.state='verified' AND q.proof_ref=o.proof_ref
 JOIN h24_ready_queue_v1 s ON s.project_id=z.project_id AND s.step_id=z.step_id AND s.plan_revision=z.plan_revision
  AND s.policy_revision=z.policy_revision AND s.source_ref=z.source_ref AND s.checkpoint_ref=z.checkpoint_ref
  AND s.queue_status='CANDIDATE_PRECHECK'
 JOIN h24_supervision_routes r ON r.project_id=s.project_id AND r.mode='active' AND r.enabled=1 AND r.policy_revision=s.policy_revision
  AND r.exec_modes IN ('isolated_cloud','native_declared') AND r.read_handoff=1 AND r.write_decision=1
  AND r.onboarding_revision=s.onboarding_revision AND r.source_ref=s.source_ref AND r.spec_ref=s.spec_ref AND r.mandate_ref=s.mandate_ref
  AND length(trim(coalesce(r.capacity_ref,'')))>0
 JOIN h24_project_policy p ON p.project_id=s.project_id AND p.mode='active' AND p.policy_revision=s.policy_revision
 JOIN h24_handoff_request h ON h.request_key=z.request_key AND h.decision_id=z.decision_id AND h.project_id=z.project_id
  AND h.source_ref=z.source_ref AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0 AND h.digest=z.request_digest
 WHERE z.predecessor_ref=NEW.cause_ref AND o.signal='pending' AND o.digest=z.predecessor_digest
  AND z.project_id=NEW.project_id AND z.step_id=NEW.step_id AND z.plan_revision=NEW.plan_revision
  AND z.policy_revision=NEW.policy_revision AND z.request_key=NEW.request_key AND z.decision_id=NEW.decision_id
  AND z.zero_cost=1 AND min(z.start_before,z.quota_until)>unixepoch() AND z.return_before>z.start_before
  AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.source_ref=h.source_ref AND n.task=h.task AND n.revision>h.revision)
  AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=q.project_id AND n.step_id=q.step_id AND n.plan_revision>q.plan_revision)
  AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 open WHERE open.project_id=z.project_id AND open.claim_ref<>NEW.claim_ref
      AND open.state IN ('reserved','running','uncertain'));
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_WORKFLOW_NEXT_INTENT_NOT_UNIQUE') END;
 UPDATE h24_v6_workflow_proof_test SET signal='acknowledged'
 WHERE claim_ref=NEW.cause_ref AND signal='pending';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_WORKFLOW_NEXT_ACK_NOT_UNIQUE') END;
END;
