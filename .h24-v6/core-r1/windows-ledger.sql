-- Additive, empty on install. Isolated candidate only. No second work queue.
CREATE TABLE h24_v6_windows_pilot_gate(
 id INTEGER PRIMARY KEY CHECK(id=1),armed INTEGER NOT NULL CHECK(armed IN (0,1)),
 before_at INTEGER NOT NULL, until_at INTEGER NOT NULL CHECK(until_at>before_at),
 runner TEXT NOT NULL
);
CREATE TABLE h24_v6_windows_pilot_allow(
 project_id TEXT NOT NULL,step_id TEXT NOT NULL,plan_revision INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL,onboarding_revision INTEGER NOT NULL,
 request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key),decision_id INTEGER NOT NULL,
 operation TEXT NOT NULL CHECK(operation='sha256-fixture'),expected_digest TEXT NOT NULL CHECK(length(expected_digest)=64),
 PRIMARY KEY(project_id,step_id,plan_revision),
 FOREIGN KEY(project_id,step_id,plan_revision) REFERENCES h24_ready_step_v1(project_id,step_id,plan_revision)
);
CREATE TABLE h24_v6_windows_attempt(
 claim_ref TEXT PRIMARY KEY REFERENCES h24_step_dispatch_v1(claim_ref),
 runner TEXT NOT NULL,fence INTEGER NOT NULL CHECK(fence=1),
 operation TEXT NOT NULL CHECK(operation='sha256-fixture'),expected_digest TEXT NOT NULL CHECK(length(expected_digest)=64),
 closed_at INTEGER, disposition TEXT CHECK(disposition IN ('verified','historical')),
 CHECK((closed_at IS NULL)=(disposition IS NULL))
);
CREATE UNIQUE INDEX h24_v6_windows_one_open ON h24_v6_windows_attempt(runner) WHERE closed_at IS NULL;
CREATE VIEW h24_v6_windows_pilot_ready AS
SELECT a.*,q.priority FROM h24_v6_windows_pilot_allow a
 JOIN h24_ready_queue_v1 q USING(project_id,step_id,plan_revision,policy_revision,onboarding_revision)
 JOIN h24_project_policy p ON p.project_id=a.project_id AND p.mode='active' AND p.policy_revision=a.policy_revision
 JOIN h24_handoff_request h ON h.request_key=a.request_key AND h.decision_id=a.decision_id
WHERE q.queue_status='CANDIDATE_PRECHECK'
 AND h.project_id=a.project_id AND h.task=a.step_id AND h.revision=a.plan_revision AND h.source_ref=q.source_ref
 AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.task=h.task AND n.revision>h.revision);
CREATE TABLE h24_v6_windows_identity (
 key_id TEXT PRIMARY KEY, runner TEXT NOT NULL, public_hex TEXT NOT NULL CHECK(length(public_hex)=64),
 active INTEGER NOT NULL CHECK(active IN(0,1)), not_before INTEGER NOT NULL, expires_at INTEGER NOT NULL CHECK(expires_at>not_before)
);
CREATE TABLE h24_v6_windows_nonce (
 key_id TEXT NOT NULL REFERENCES h24_v6_windows_identity(key_id),nonce TEXT NOT NULL CHECK(length(nonce)=32), consumed_at INTEGER NOT NULL,
 PRIMARY KEY(key_id,nonce)
);
CREATE INDEX h24_v6_windows_nonce_time ON h24_v6_windows_nonce(consumed_at);
