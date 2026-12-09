-- TEST-only writer for exact native Workflow evidence. Do not mount beside a second live dispatcher.
CREATE TABLE h24_v6_workflow_proof_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_v6_workflow_intent_test(claim_ref),
 workflow_id TEXT NOT NULL,workflow_version TEXT NOT NULL,instance_id TEXT NOT NULL UNIQUE,
 nonce TEXT NOT NULL,recipe_sha TEXT NOT NULL,
 started_ms INTEGER NOT NULL,finished_ms INTEGER NOT NULL CHECK(finished_ms>=started_ms),
 terminal_ms INTEGER NOT NULL CHECK(terminal_ms>=finished_ms),
 digest TEXT NOT NULL CHECK(length(digest)=64 AND digest NOT GLOB '*[^a-f0-9]*'),
 proof_ref TEXT NOT NULL CHECK(length(trim(proof_ref)) BETWEEN 1 AND 2048),
 signal TEXT NOT NULL DEFAULT 'suppressed' CHECK(signal IN ('suppressed','pending','acknowledged'))
);
CREATE TRIGGER h24_v6_workflow_close_test AFTER INSERT ON h24_v6_workflow_proof_test
BEGIN
 UPDATE h24_step_dispatch_v1 SET state='completed',reason=NULL,started_at=CAST(NEW.started_ms/1000 AS INTEGER),
 finished_at=CAST(NEW.finished_ms/1000 AS INTEGER),exec_ref='workflow:'||NEW.instance_id,proof_ref=NEW.proof_ref
 WHERE claim_ref=NEW.claim_ref AND state IN ('uncertain','running')
 AND EXISTS(SELECT 1 FROM h24_v6_workflow_intent_test i WHERE i.claim_ref=NEW.claim_ref AND i.stage='submitted'
  AND i.watch_state='pending' AND i.workflow_id=NEW.workflow_id AND i.workflow_version=NEW.workflow_version
  AND i.instance_id=NEW.instance_id AND i.nonce=NEW.nonce AND i.recipe_sha=NEW.recipe_sha
  AND i.entered_at*1000<=NEW.started_ms AND i.return_before*1000>=NEW.terminal_ms);
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_WORKFLOW_PROOF_NOT_ADMISSIBLE') END;
 UPDATE h24_v6_workflow_intent_test SET watch_state='acknowledged' WHERE claim_ref=NEW.claim_ref AND stage='submitted' AND watch_state='pending';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_WORKFLOW_WATCH_ACK_MISSING') END;
 UPDATE h24_v6_workflow_proof_test SET signal='pending' WHERE claim_ref=NEW.claim_ref AND EXISTS(
 SELECT 1 FROM h24_step_dispatch_v1 d JOIN h24_ready_step_v1 q ON q.project_id=d.project_id AND q.step_id=d.step_id
  AND q.plan_revision=d.plan_revision AND q.policy_revision=d.policy_revision AND q.state='verified' AND q.proof_ref=NEW.proof_ref
 JOIN h24_project_policy p ON p.project_id=d.project_id AND p.mode='active' AND p.policy_revision=d.policy_revision
 JOIN h24_supervision_routes r ON r.project_id=d.project_id AND r.mode='active' AND r.enabled=1 AND r.policy_revision=d.policy_revision
  AND r.exec_modes IN ('isolated_cloud','native_declared') AND r.read_handoff=1 AND r.write_decision=1
  AND r.onboarding_revision=q.onboarding_revision AND r.source_ref=q.source_ref AND r.spec_ref=q.spec_ref AND r.mandate_ref=q.mandate_ref
  AND length(trim(coalesce(r.capacity_ref,'')))>0
 JOIN h24_handoff_request h ON h.project_id=d.project_id AND h.request_key=d.request_key AND h.decision_id=d.decision_id
  AND h.source_ref=q.source_ref AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
 JOIN h24_v6_workflow_intent_test i ON i.claim_ref=d.claim_ref AND i.request_digest=h.digest AND i.checkpoint_ref=q.checkpoint_ref
 WHERE d.claim_ref=NEW.claim_ref AND d.state='completed'
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.source_ref=h.source_ref AND n.task=h.task AND n.revision>h.revision)
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 newer WHERE newer.project_id=q.project_id AND newer.step_id=q.step_id AND newer.plan_revision>q.plan_revision));
END;
-- The transition lets R1 retain historical completion separately from authorization for another job.
CREATE TRIGGER h24_v6_workflow_project_test AFTER UPDATE ON h24_step_dispatch_v1
WHEN OLD.state IN ('uncertain','running') AND NEW.state='completed' AND substr(NEW.exec_ref,1,9)='workflow:'
BEGIN
 UPDATE h24_ready_step_v1 SET state='verified',proof_ref=NEW.proof_ref,updated_at=unixepoch()
 WHERE project_id=NEW.project_id AND step_id=NEW.step_id AND plan_revision=NEW.plan_revision
 AND policy_revision=NEW.policy_revision AND state='candidate'
 AND EXISTS(SELECT 1 FROM h24_v6_workflow_proof_test x JOIN h24_v6_workflow_intent_test i USING(claim_ref)
 JOIN h24_project_policy p ON p.project_id=NEW.project_id AND p.mode='active' AND p.policy_revision=NEW.policy_revision
 JOIN h24_supervision_routes r ON r.project_id=NEW.project_id AND r.mode='active' AND r.enabled=1
  AND r.policy_revision=NEW.policy_revision AND r.exec_modes IN ('isolated_cloud','native_declared')
  AND r.read_handoff=1 AND r.write_decision=1 AND length(trim(coalesce(r.capacity_ref,'')))>0
 JOIN h24_handoff_request h ON h.request_key=NEW.request_key AND h.project_id=NEW.project_id
  AND h.decision_id=NEW.decision_id AND h.source_ref=r.source_ref AND h.outcome='PROSEGUI' AND h.status='decided' AND h.conflict=0
 WHERE x.claim_ref=NEW.claim_ref AND NEW.exec_ref='workflow:'||x.instance_id AND x.proof_ref=NEW.proof_ref
 AND i.request_digest=h.digest AND i.checkpoint_ref=h24_ready_step_v1.checkpoint_ref
 AND r.onboarding_revision=h24_ready_step_v1.onboarding_revision AND r.source_ref=h24_ready_step_v1.source_ref
 AND r.spec_ref=h24_ready_step_v1.spec_ref AND r.mandate_ref=h24_ready_step_v1.mandate_ref
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.source_ref=h.source_ref
    AND n.task=h.task AND n.revision>h.revision))
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 newer WHERE newer.project_id=NEW.project_id AND newer.step_id=NEW.step_id AND newer.plan_revision>NEW.plan_revision);
END;
