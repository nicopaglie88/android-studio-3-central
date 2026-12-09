-- TEST ONLY. Fresh dedicated D1. Never use on an existing service database.
CREATE TABLE project_registry (id TEXT PRIMARY KEY, source_kind TEXT NOT NULL, source_ref TEXT NOT NULL UNIQUE, source_state TEXT NOT NULL, source_updated TEXT NOT NULL, observed INTEGER NOT NULL, live_feed INTEGER NOT NULL DEFAULT 0 CHECK(live_feed IN(0,1)));

CREATE TABLE h24_project_policy (project_id TEXT PRIMARY KEY NOT NULL REFERENCES project_registry(id), mode TEXT NOT NULL CHECK(mode IN ('active','paused')), policy_revision INTEGER NOT NULL DEFAULT 1 CHECK(policy_revision>=1), changed_at INTEGER NOT NULL DEFAULT (unixepoch()));

CREATE TABLE h24_handoff_route (
 source_ref TEXT PRIMARY KEY, project_id TEXT NOT NULL UNIQUE,
 backend TEXT NOT NULL CHECK(backend IN ('cloudflare','native')),
 min_comment_id INTEGER NOT NULL, cursor_at TEXT NOT NULL, cursor_id INTEGER NOT NULL,
 checked_at INTEGER NOT NULL DEFAULT 0, last_ok INTEGER NOT NULL DEFAULT 0,
 failures INTEGER NOT NULL DEFAULT 0, retry_after INTEGER NOT NULL DEFAULT 0,
 status TEXT NOT NULL DEFAULT 'configured'
);

CREATE TABLE h24_handoff_request (
 request_key TEXT PRIMARY KEY, source_ref TEXT NOT NULL REFERENCES h24_handoff_route(source_ref),
 project_id TEXT NOT NULL, task TEXT NOT NULL, revision INTEGER NOT NULL CHECK(revision>0),
 comment_id INTEGER NOT NULL, updated_at TEXT NOT NULL, digest TEXT NOT NULL,
 status TEXT NOT NULL DEFAULT 'pending' CHECK(status IN ('pending','claimed','decided')),
 conflict INTEGER NOT NULL DEFAULT 0 CHECK(conflict IN (0,1)),
 claim_ref TEXT, claimed_at INTEGER, claim_attempts INTEGER NOT NULL DEFAULT 0, decision_id INTEGER UNIQUE, outcome TEXT, dispatch TEXT, decided_at INTEGER, checkpoint_ref TEXT,
 CHECK(status='pending' OR claim_ref IS NOT NULL),
 FOREIGN KEY(source_ref) REFERENCES h24_handoff_route(source_ref)
);

CREATE TABLE h24_ready_step_v1 (
 project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id),
 step_id TEXT NOT NULL CHECK(length(trim(step_id))>0),
 plan_revision INTEGER NOT NULL CHECK(plan_revision>0),
 onboarding_revision INTEGER NOT NULL CHECK(onboarding_revision>0),
 policy_revision INTEGER NOT NULL CHECK(policy_revision>0),
 source_ref TEXT NOT NULL CHECK(length(trim(source_ref))>0),
 mandate_ref TEXT NOT NULL CHECK(length(trim(mandate_ref))>0),
 spec_ref TEXT NOT NULL CHECK(length(trim(spec_ref))>0),
 checkpoint_kind TEXT NOT NULL CHECK(checkpoint_kind IN ('commit','artifact','manifest','document_version')),
 checkpoint_ref TEXT NOT NULL CHECK(length(trim(checkpoint_ref))>0),
 expected_result TEXT NOT NULL CHECK(length(trim(expected_result))>0),
 proof_gate TEXT NOT NULL CHECK(length(trim(proof_gate))>0),
 priority INTEGER NOT NULL CHECK(priority BETWEEN 1 AND 100),
 state TEXT NOT NULL CHECK(state IN ('candidate','blocked','verified','superseded')),
 reason TEXT,
 proof_ref TEXT,
 updated_at INTEGER NOT NULL DEFAULT (unixepoch()),
 PRIMARY KEY(project_id,step_id,plan_revision),
 CHECK(state<>'blocked' OR length(trim(coalesce(reason,'')))>0),
 CHECK(state<>'verified' OR length(trim(coalesce(proof_ref,'')))>0)
);

CREATE TABLE h24_executor_runs (run_id TEXT PRIMARY KEY NOT NULL, project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), executor_kind TEXT NOT NULL CHECK(executor_kind IN ('native-agent','native-thread','github-run')), native_ref TEXT NOT NULL, status TEXT NOT NULL CHECK(status IN ('running','completed','blocked','failed','cancelled','unknown')), observed_at INTEGER NOT NULL, checkpoint_url TEXT, heartbeat_at INTEGER, lease_until INTEGER, CHECK(lease_until IS NULL OR (heartbeat_at IS NOT NULL AND lease_until>=heartbeat_at)));

CREATE TABLE h24_executor_events (event_id TEXT PRIMARY KEY NOT NULL, project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), run_id TEXT NOT NULL REFERENCES h24_executor_runs(run_id), kind TEXT NOT NULL CHECK(kind IN ('verified_completion','verified_inactive')), checkpoint_url TEXT NOT NULL, occurred_at INTEGER NOT NULL, UNIQUE(run_id,kind));

CREATE TABLE h24_dispatch_claims (event_id TEXT PRIMARY KEY NOT NULL REFERENCES h24_executor_events(event_id), project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), policy_revision INTEGER NOT NULL, state TEXT NOT NULL CHECK(state IN ('reserved','confirmed','uncertain','cancelled')), reserved_at INTEGER NOT NULL DEFAULT (unixepoch()), successor_native_ref TEXT);

CREATE TABLE h24_handoff_dispatch (
 request_key TEXT PRIMARY KEY REFERENCES h24_handoff_request(request_key), decision_id INTEGER NOT NULL,
 project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), policy_revision INTEGER NOT NULL,
 task TEXT NOT NULL, base_sha TEXT NOT NULL, state TEXT NOT NULL CHECK(state IN ('reserved','running','completed','blocked','failed','uncertain')),
 reserved_at INTEGER NOT NULL DEFAULT (unixepoch()), native_ref TEXT UNIQUE, status_at INTEGER,
 evidence TEXT, CHECK(state<>'running' OR native_ref IS NOT NULL)
);

CREATE TABLE h24_ready_dependency_v1 (
 project_id TEXT NOT NULL,
 step_id TEXT NOT NULL,
 plan_revision INTEGER NOT NULL,
 needed_step_id TEXT NOT NULL,
 needed_revision INTEGER NOT NULL,
 PRIMARY KEY (project_id,step_id,plan_revision,needed_step_id,needed_revision),
 FOREIGN KEY(project_id,step_id,plan_revision) REFERENCES h24_ready_step_v1(project_id,step_id,plan_revision),
 FOREIGN KEY(project_id,needed_step_id,needed_revision) REFERENCES h24_ready_step_v1(project_id,step_id,plan_revision),
 CHECK(step_id<>needed_step_id)
);

CREATE TABLE h24_step_dispatch_v1 (
 project_id TEXT NOT NULL, step_id TEXT NOT NULL, plan_revision INTEGER NOT NULL,
 request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key), decision_id INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL, origin TEXT NOT NULL CHECK(origin IN ('manual','scheduled','native_callback')),
 cause_ref TEXT NOT NULL CHECK(length(trim(cause_ref))>0), claim_ref TEXT NOT NULL UNIQUE,
 state TEXT NOT NULL CHECK(state IN ('reserved','running','uncertain','completed','failed','blocked')),
 reserved_at INTEGER NOT NULL DEFAULT (unixepoch()), started_at INTEGER, finished_at INTEGER, exec_ref TEXT UNIQUE, proof_ref TEXT, reason TEXT,
 PRIMARY KEY(project_id,step_id,plan_revision),
 FOREIGN KEY(project_id,step_id,plan_revision) REFERENCES h24_ready_step_v1(project_id,step_id,plan_revision),
 CHECK((state NOT IN ('running','completed')) OR (started_at IS NOT NULL AND length(trim(coalesce(exec_ref,'')))>0)),
 CHECK(state<>'completed' OR (finished_at IS NOT NULL AND length(trim(coalesce(proof_ref,'')))>0)),
 CHECK(state NOT IN ('blocked','failed','uncertain') OR length(trim(coalesce(reason,'')))>0)
);

CREATE TABLE h24_supervision_routes(project_id TEXT PRIMARY KEY NOT NULL,mode TEXT NOT NULL,policy_revision INTEGER NOT NULL,enabled INTEGER NOT NULL,exec_modes TEXT NOT NULL,read_handoff INTEGER NOT NULL,write_decision INTEGER NOT NULL,onboarding_revision INTEGER NOT NULL,source_ref TEXT NOT NULL,capacity_ref TEXT NOT NULL,mandate_ref TEXT NOT NULL,spec_ref TEXT NOT NULL);

CREATE VIEW h24_ready_queue_v1 AS
SELECT q.*, CASE
 -- Results stay visible even when the project cannot start automatic work.
 WHEN q.state IN ('verified','blocked') AND r.project_id IS NOT NULL AND r.onboarding_revision=q.onboarding_revision
  AND r.policy_revision=q.policy_revision AND r.source_ref=q.source_ref
  AND r.mandate_ref=q.mandate_ref AND r.spec_ref IS q.spec_ref
  AND NOT EXISTS (
   SELECT 1 FROM h24_ready_step_v1 n
   WHERE n.project_id=q.project_id AND n.step_id=q.step_id AND n.plan_revision>q.plan_revision
  ) THEN upper(q.state)
 WHEN r.project_id IS NULL OR coalesce(r.enabled,0)<>1 OR r.read_handoff<>1 OR r.exec_modes NOT IN ('isolated_cloud','native_declared') THEN 'ROUTE_UNAVAILABLE'
 WHEN r.mode<>'active' THEN 'PAUSED'
 WHEN r.onboarding_revision<>q.onboarding_revision OR r.policy_revision<>q.policy_revision OR r.source_ref<>q.source_ref OR r.mandate_ref<>q.mandate_ref OR r.spec_ref IS NOT q.spec_ref OR EXISTS (
 SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=q.project_id AND n.step_id=q.step_id AND n.plan_revision>q.plan_revision
 ) THEN 'STALE'
 WHEN q.state<>'candidate' THEN upper(q.state)
 WHEN EXISTS (SELECT 1 FROM h24_handoff_dispatch x WHERE x.project_id=q.project_id AND x.state IN ('reserved','running','uncertain'))
 OR EXISTS (SELECT 1 FROM h24_dispatch_claims x WHERE x.project_id=q.project_id AND x.state IN ('reserved','uncertain'))
 OR EXISTS (SELECT 1 FROM h24_executor_runs x WHERE x.project_id=q.project_id AND x.status IN ('running','unknown'))
 THEN 'WRITER_BUSY_OR_UNCERTAIN'
 WHEN EXISTS (
 SELECT 1 FROM h24_ready_dependency_v1 d LEFT JOIN h24_ready_step_v1 p
 ON p.project_id=d.project_id AND p.step_id=d.needed_step_id AND p.plan_revision=d.needed_revision
 WHERE d.project_id=q.project_id AND d.step_id=q.step_id AND d.plan_revision=q.plan_revision
 AND (p.step_id IS NULL OR p.state<>'verified' OR p.policy_revision<>q.policy_revision OR p.onboarding_revision<>q.onboarding_revision OR p.spec_ref<>q.spec_ref OR EXISTS (
 SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=p.project_id AND n.step_id=p.step_id AND n.plan_revision>p.plan_revision
 ))
 ) THEN 'DEPENDENCY_NOT_VERIFIED'
 ELSE 'CANDIDATE_PRECHECK'
 END AS queue_status
FROM h24_ready_step_v1 q LEFT JOIN h24_supervision_routes r ON r.project_id=q.project_id;

CREATE TRIGGER h24_step_claim_guard_v1 BEFORE INSERT ON h24_step_dispatch_v1 BEGIN
 SELECT CASE WHEN NEW.state<>'reserved' OR NOT EXISTS(
 SELECT 1 FROM h24_ready_queue_v1 q JOIN h24_handoff_request h ON q.project_id=h.project_id AND q.source_ref=h.source_ref
 WHERE q.project_id=NEW.project_id AND q.step_id=NEW.step_id AND q.plan_revision=NEW.plan_revision AND q.policy_revision=NEW.policy_revision AND q.queue_status='CANDIDATE_PRECHECK'
 AND h.request_key=NEW.request_key AND h.decision_id=NEW.decision_id AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.task=h.task AND n.revision>h.revision)
 ) THEN RAISE(ABORT,'H24_STEP_GATE') END;
END;

CREATE TRIGGER h24_step_transition_guard_v1 BEFORE UPDATE ON h24_step_dispatch_v1 BEGIN
 SELECT CASE WHEN NEW.project_id<>OLD.project_id OR NEW.step_id<>OLD.step_id OR NEW.plan_revision<>OLD.plan_revision OR NEW.request_key<>OLD.request_key OR NEW.decision_id<>OLD.decision_id OR NEW.claim_ref<>OLD.claim_ref OR NEW.policy_revision<>OLD.policy_revision OR NEW.origin<>OLD.origin OR NEW.cause_ref<>OLD.cause_ref OR NEW.reserved_at<>OLD.reserved_at OR (OLD.exec_ref IS NOT NULL AND NEW.exec_ref IS NOT OLD.exec_ref) OR NOT (
 (OLD.state='reserved' AND NEW.state IN ('running','uncertain','blocked','failed')) OR
 (OLD.state='running' AND NEW.state IN ('completed','uncertain','blocked','failed')) OR
 (OLD.state='uncertain' AND NEW.state IN ('running','completed','blocked','failed'))
 ) THEN RAISE(ABORT,'H24_STEP_TRANSITION') END;
 SELECT CASE WHEN NEW.state='running' AND NOT EXISTS(SELECT 1 FROM h24_supervision_routes r WHERE r.project_id=NEW.project_id AND r.enabled=1 AND r.mode='active' AND r.policy_revision=NEW.policy_revision AND r.exec_modes IN ('isolated_cloud','native_declared')) THEN RAISE(ABORT,'H24_STEP_PAUSED') END;
END;

CREATE TRIGGER h24_step_lock_callback_insert_v1 BEFORE INSERT ON h24_dispatch_claims WHEN NEW.state IN ('reserved','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_callback_update_v1 BEFORE UPDATE ON h24_dispatch_claims WHEN NEW.state IN ('reserved','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_executor_insert_v1 BEFORE INSERT ON h24_executor_runs WHEN NEW.status IN ('running','unknown') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_executor_update_v1 BEFORE UPDATE ON h24_executor_runs WHEN NEW.status IN ('running','unknown') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_handoff_insert_v1 BEFORE INSERT ON h24_handoff_dispatch WHEN NEW.state IN ('reserved','running','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_handoff_update_v1 BEFORE UPDATE ON h24_handoff_dispatch WHEN NEW.state IN ('reserved','running','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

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

CREATE TABLE h24_v6_test_workflow_safe_marker(marker TEXT PRIMARY KEY NOT NULL);

INSERT INTO h24_v6_test_workflow_safe_marker VALUES('h24-e2e-r31-marker');
