CREATE TABLE h24_project_policy (project_id TEXT PRIMARY KEY NOT NULL REFERENCES project_registry(id), mode TEXT NOT NULL CHECK(mode IN ('active','paused')), policy_revision INTEGER NOT NULL DEFAULT 1 CHECK(policy_revision>=1), changed_at INTEGER NOT NULL DEFAULT (unixepoch()));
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
CREATE TABLE h24_handoff_dispatch (
 request_key TEXT PRIMARY KEY REFERENCES h24_handoff_request(request_key), decision_id INTEGER NOT NULL,
 project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), policy_revision INTEGER NOT NULL,
 task TEXT NOT NULL, base_sha TEXT NOT NULL, state TEXT NOT NULL CHECK(state IN ('reserved','running','completed','blocked','failed','uncertain')),
 reserved_at INTEGER NOT NULL DEFAULT (unixepoch()), native_ref TEXT UNIQUE, status_at INTEGER,
 evidence TEXT, CHECK(state<>'running' OR native_ref IS NOT NULL)
);
CREATE TABLE h24_dispatch_claims (event_id TEXT PRIMARY KEY NOT NULL REFERENCES h24_executor_events(event_id), project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), policy_revision INTEGER NOT NULL, state TEXT NOT NULL CHECK(state IN ('reserved','confirmed','uncertain','cancelled')), reserved_at INTEGER NOT NULL DEFAULT (unixepoch()), successor_native_ref TEXT);
CREATE TABLE h24_executor_runs (run_id TEXT PRIMARY KEY NOT NULL, project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), executor_kind TEXT NOT NULL CHECK(executor_kind IN ('native-agent','native-thread','github-run')), native_ref TEXT NOT NULL, status TEXT NOT NULL CHECK(status IN ('running','completed','blocked','failed','cancelled','unknown')), observed_at INTEGER NOT NULL, checkpoint_url TEXT, heartbeat_at INTEGER, lease_until INTEGER, CHECK(lease_until IS NULL OR (heartbeat_at IS NOT NULL AND lease_until>=heartbeat_at)));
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
