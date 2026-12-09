-- Trusted R1 may preselect an edge by stable step/version before the predecessor claim exists.
-- Callback/event payloads cannot populate this table. It holds authorization, not executable work.
CREATE TABLE h24_v6_workflow_edge_test(
 project_id TEXT NOT NULL,predecessor_step TEXT NOT NULL,predecessor_revision INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL,source_ref TEXT NOT NULL,predecessor_checkpoint TEXT NOT NULL,
 step_id TEXT NOT NULL,plan_revision INTEGER NOT NULL,request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key),
 decision_id INTEGER NOT NULL,request_digest TEXT NOT NULL,checkpoint_ref TEXT NOT NULL,
 workflow_id TEXT NOT NULL,workflow_version TEXT NOT NULL,instance_id TEXT NOT NULL UNIQUE,
 nonce TEXT NOT NULL UNIQUE,recipe_sha TEXT NOT NULL,quota_ref TEXT NOT NULL,quota_until INTEGER NOT NULL,
 start_before INTEGER NOT NULL,return_before INTEGER NOT NULL,zero_cost INTEGER NOT NULL CHECK(zero_cost IN (0,1)),
 PRIMARY KEY(project_id,predecessor_step,predecessor_revision,policy_revision),
 CHECK(predecessor_step<>step_id)
);
-- Hydrate only from the just-verified immutable proof and an already-authorized edge.
CREATE TRIGGER h24_v6_workflow_edge_hydrate_test AFTER UPDATE OF signal ON h24_v6_workflow_proof_test
WHEN OLD.signal='suppressed' AND NEW.signal='pending'
BEGIN
 INSERT INTO h24_v6_workflow_next_test(predecessor_ref,predecessor_digest,project_id,step_id,plan_revision,
 policy_revision,source_ref,request_key,decision_id,request_digest,checkpoint_ref,workflow_id,workflow_version,instance_id,
 nonce,recipe_sha,quota_ref,quota_until,start_before,return_before,zero_cost)
 SELECT NEW.claim_ref,NEW.digest,a.project_id,a.step_id,a.plan_revision,a.policy_revision,a.source_ref,a.request_key,
  a.decision_id,a.request_digest,a.checkpoint_ref,a.workflow_id,a.workflow_version,a.instance_id,a.nonce,a.recipe_sha,
  a.quota_ref,a.quota_until,a.start_before,a.return_before,a.zero_cost
 FROM h24_step_dispatch_v1 d JOIN h24_ready_step_v1 x ON x.project_id=d.project_id AND x.step_id=d.step_id
  AND x.plan_revision=d.plan_revision AND x.policy_revision=d.policy_revision AND x.state='verified' AND x.proof_ref=NEW.proof_ref
 JOIN h24_v6_workflow_edge_test a ON a.project_id=d.project_id AND a.predecessor_step=d.step_id
  AND a.predecessor_revision=d.plan_revision AND a.policy_revision=d.policy_revision AND a.source_ref=x.source_ref AND a.predecessor_checkpoint=x.checkpoint_ref
 JOIN h24_project_policy q ON q.project_id=a.project_id AND q.mode='active' AND q.policy_revision=a.policy_revision
 JOIN h24_ready_queue_v1 s ON s.project_id=a.project_id AND s.step_id=a.step_id AND s.plan_revision=a.plan_revision
  AND s.policy_revision=a.policy_revision AND s.source_ref=a.source_ref AND s.checkpoint_ref=a.checkpoint_ref AND s.queue_status='CANDIDATE_PRECHECK'
 JOIN h24_handoff_request h ON h.project_id=a.project_id AND h.source_ref=a.source_ref AND h.request_key=a.request_key
  AND h.decision_id=a.decision_id AND h.digest=a.request_digest AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
 WHERE d.claim_ref=NEW.claim_ref AND d.state='completed' AND a.zero_cost=1 AND min(a.start_before,a.quota_until)>unixepoch()
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.source_ref=h.source_ref AND n.task=h.task AND n.revision>h.revision)
 ON CONFLICT(predecessor_ref) DO NOTHING;
END;
