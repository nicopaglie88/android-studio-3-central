-- Isolated sovereign TEST path. R1 remains the only source of ready work, decisions and claims.
CREATE TABLE h24_v6_workflow_intent_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_step_dispatch_v1(claim_ref),
 workflow_id TEXT NOT NULL, workflow_version TEXT NOT NULL, instance_id TEXT NOT NULL UNIQUE,
 nonce TEXT NOT NULL UNIQUE CHECK(length(nonce)=32 AND nonce NOT GLOB '*[^a-f0-9]*'),
 recipe_sha TEXT NOT NULL CHECK(length(recipe_sha)=64 AND recipe_sha NOT GLOB '*[^a-f0-9]*'),
 request_digest TEXT NOT NULL, checkpoint_ref TEXT NOT NULL, quota_ref TEXT NOT NULL CHECK(length(trim(quota_ref))>0),
 quota_until INTEGER NOT NULL, start_before INTEGER NOT NULL, return_before INTEGER NOT NULL CHECK(return_before>start_before), zero_cost INTEGER NOT NULL CHECK(zero_cost IN(0,1)),
 stage TEXT NOT NULL DEFAULT 'reserved' CHECK(stage IN ('reserved','entered','submitted')),
 entered_at INTEGER, receipt_at INTEGER, provider_status TEXT,
 watch_state TEXT CHECK(watch_state IN ('pending','acknowledged')),
 CHECK((stage='reserved')=(entered_at IS NULL)),
 CHECK((stage='submitted')=(receipt_at IS NOT NULL AND provider_status IS NOT NULL AND watch_state IS NOT NULL))
);
CREATE VIEW h24_v6_workflow_current_test AS
 SELECT i.claim_ref,i.workflow_id,i.workflow_version,i.instance_id,i.nonce,i.recipe_sha,i.stage,i.request_digest,i.checkpoint_ref,
 s.project_id,s.step_id,s.plan_revision,s.policy_revision,h.source_ref,h.request_key,h.decision_id,
 min(i.start_before,i.quota_until) AS expires_at
 FROM h24_v6_workflow_intent_test i JOIN h24_step_dispatch_v1 s USING(claim_ref)
 JOIN h24_project_policy p ON p.project_id=s.project_id AND p.mode='active' AND p.policy_revision=s.policy_revision
 JOIN h24_ready_queue_v1 q ON q.project_id=s.project_id AND q.step_id=s.step_id
 AND q.plan_revision=s.plan_revision AND q.policy_revision=s.policy_revision
 AND q.queue_status='CANDIDATE_PRECHECK' AND q.checkpoint_ref=i.checkpoint_ref
 JOIN h24_supervision_routes r ON r.project_id=s.project_id AND r.mode='active' AND r.enabled=1
 AND r.policy_revision=s.policy_revision AND q.onboarding_revision=r.onboarding_revision
 AND r.exec_modes IN ('isolated_cloud','native_declared') AND r.read_handoff=1 AND r.write_decision=1
 AND length(trim(coalesce(r.capacity_ref,'')))>0 AND r.source_ref=q.source_ref
 AND r.spec_ref=q.spec_ref AND r.mandate_ref=q.mandate_ref
 JOIN h24_handoff_request h ON h.project_id=s.project_id AND h.request_key=s.request_key AND h.decision_id=s.decision_id
 AND h.source_ref=q.source_ref AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0 AND h.digest=i.request_digest
 WHERE i.zero_cost=1 AND min(i.start_before,i.quota_until)>unixepoch()
 AND ((i.stage='reserved' AND s.state='reserved') OR (i.stage='entered' AND s.state='uncertain' AND s.reason='workflow_provider_entered'))
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request h2 WHERE h2.project_id=h.project_id
 AND h2.source_ref=h.source_ref AND h2.task=h.task AND h2.revision>h.revision)
 AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 other WHERE other.project_id=s.project_id
 AND other.claim_ref<>s.claim_ref AND other.state IN ('reserved','running','uncertain'));
CREATE TRIGGER h24_v6_workflow_immutable_test BEFORE UPDATE ON h24_v6_workflow_intent_test
BEGIN
 SELECT CASE WHEN NEW.claim_ref IS NOT OLD.claim_ref OR NEW.workflow_id IS NOT OLD.workflow_id
 OR NEW.workflow_version IS NOT OLD.workflow_version OR NEW.instance_id IS NOT OLD.instance_id
 OR NEW.nonce IS NOT OLD.nonce OR NEW.recipe_sha IS NOT OLD.recipe_sha OR NEW.request_digest IS NOT OLD.request_digest
 OR NEW.checkpoint_ref IS NOT OLD.checkpoint_ref OR NEW.quota_ref IS NOT OLD.quota_ref OR NEW.quota_until IS NOT OLD.quota_until
 OR NEW.start_before IS NOT OLD.start_before OR NEW.return_before IS NOT OLD.return_before OR NEW.zero_cost IS NOT OLD.zero_cost
 OR (OLD.entered_at IS NOT NULL AND NEW.entered_at IS NOT OLD.entered_at)
 OR (OLD.receipt_at IS NOT NULL AND NEW.receipt_at IS NOT OLD.receipt_at)
 OR (OLD.provider_status IS NOT NULL AND NEW.provider_status IS NOT OLD.provider_status)
 THEN RAISE(ABORT,'H24_WORKFLOW_INTENT_IMMUTABLE') END;
 SELECT CASE WHEN NOT (
  (OLD.stage='reserved' AND NEW.stage='entered' AND NEW.entered_at=unixepoch()
   AND EXISTS(SELECT 1 FROM h24_v6_workflow_current_test x WHERE x.claim_ref=OLD.claim_ref AND x.stage='reserved'))
  OR (OLD.stage='entered' AND NEW.stage='submitted' AND NEW.receipt_at>=OLD.entered_at AND NEW.watch_state='pending'
   AND NEW.provider_status IN ('queued','running','waiting','paused','complete','errored','terminated'))
  OR (OLD.stage='submitted' AND NEW.stage='submitted' AND OLD.watch_state='pending' AND NEW.watch_state='acknowledged')
 ) THEN RAISE(ABORT,'H24_WORKFLOW_INTENT_TRANSITION') END;
END;
CREATE TRIGGER h24_v6_workflow_enter_test AFTER UPDATE ON h24_v6_workflow_intent_test
WHEN OLD.stage='reserved' AND NEW.stage='entered'
BEGIN
 UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='workflow_provider_entered'
 WHERE claim_ref=NEW.claim_ref AND state='reserved';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_WORKFLOW_FENCE_MISSING') END;
END;
CREATE TRIGGER h24_v6_workflow_seed_test BEFORE INSERT ON h24_v6_workflow_intent_test
BEGIN
 SELECT CASE WHEN NEW.stage<>'reserved' OR NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1
 WHERE claim_ref=NEW.claim_ref AND state='reserved')
 THEN RAISE(ABORT,'H24_WORKFLOW_SEED_REQUIRES_R1_RESERVATION') END;
END;
