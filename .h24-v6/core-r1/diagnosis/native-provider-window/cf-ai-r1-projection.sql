-- Isolated candidate: one R1 writer projects already verified result into the existing ready ledger.
-- Apply only with cf-ai-ledger.sql and authenticated merit verification. This trigger does not dispatch.
CREATE TRIGGER h24_v6_ai_r1_project_test
AFTER UPDATE ON h24_step_dispatch_v1
WHEN OLD.state IN ('uncertain','running') AND NEW.state='completed'
 AND substr(NEW.exec_ref,1,11)='workers-ai:'
BEGIN
 UPDATE h24_ready_step_v1 SET state='verified',proof_ref=NEW.proof_ref,updated_at=unixepoch()
 WHERE project_id=NEW.project_id AND step_id=NEW.step_id AND plan_revision=NEW.plan_revision
 AND policy_revision=NEW.policy_revision AND state='candidate'
 AND EXISTS(
 SELECT 1 FROM h24_v6_ai_proof_test x JOIN h24_v6_ai_receipt_test w USING(claim_ref)
 JOIN h24_project_policy p ON p.project_id=NEW.project_id AND p.mode='active' AND p.policy_revision=NEW.policy_revision
 JOIN h24_supervision_routes r ON r.project_id=NEW.project_id AND r.enabled=1 AND r.mode='active'
 AND r.policy_revision=NEW.policy_revision AND r.exec_modes IN ('isolated_cloud','native_declared')
 AND r.read_handoff=1 AND r.write_decision=1 AND length(trim(coalesce(r.capacity_ref,'')))>0
 JOIN h24_handoff_request h ON h.request_key=NEW.request_key AND h.decision_id=NEW.decision_id
 AND h.project_id=NEW.project_id AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
 AND h.source_ref=r.source_ref
 WHERE x.claim_ref=NEW.claim_ref AND x.proof_ref=NEW.proof_ref AND x.request_id=w.request_id
 AND NEW.exec_ref='workers-ai:'||x.request_id
 AND r.onboarding_revision=h24_ready_step_v1.onboarding_revision
 AND r.source_ref=h24_ready_step_v1.source_ref AND r.mandate_ref=h24_ready_step_v1.mandate_ref
 AND r.spec_ref=h24_ready_step_v1.spec_ref
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request h2
  WHERE h2.project_id=h.project_id AND h2.source_ref=h.source_ref AND h2.task=h.task AND h2.revision>h.revision)
 )
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 q2 WHERE q2.project_id=NEW.project_id
 AND q2.step_id=NEW.step_id AND q2.plan_revision>NEW.plan_revision);
END;
