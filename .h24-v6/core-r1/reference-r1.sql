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

CREATE UNIQUE INDEX h24_step_dispatch_writer_v1 ON h24_step_dispatch_v1(project_id) WHERE state IN ('reserved','running','uncertain');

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

CREATE TRIGGER h24_step_lock_handoff_insert_v1 BEFORE INSERT ON h24_handoff_dispatch WHEN NEW.state IN ('reserved','running','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_handoff_update_v1 BEFORE UPDATE ON h24_handoff_dispatch WHEN NEW.state IN ('reserved','running','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_callback_insert_v1 BEFORE INSERT ON h24_dispatch_claims WHEN NEW.state IN ('reserved','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_callback_update_v1 BEFORE UPDATE ON h24_dispatch_claims WHEN NEW.state IN ('reserved','uncertain') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_executor_insert_v1 BEFORE INSERT ON h24_executor_runs WHEN NEW.status IN ('running','unknown') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;

CREATE TRIGGER h24_step_lock_executor_update_v1 BEFORE UPDATE ON h24_executor_runs WHEN NEW.status IN ('running','unknown') AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) BEGIN SELECT RAISE(ABORT,'H24_STEP_WRITER_BUSY'); END;
