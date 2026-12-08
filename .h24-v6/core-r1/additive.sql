-- Candidate migration: nothing armed or inserted by installation.
CREATE TABLE h24_v6_runtime (
 id INTEGER PRIMARY KEY CHECK(id=1), armed INTEGER NOT NULL CHECK(armed IN(0,1)),
 zero_spend INTEGER NOT NULL CHECK(zero_spend IN(0,1)),
 budget_checked_at INTEGER NOT NULL, budget_valid_until INTEGER NOT NULL,
 parallel_cap INTEGER NOT NULL CHECK(parallel_cap BETWEEN 1 AND 5),
 starts_per_hour INTEGER NOT NULL CHECK(starts_per_hour BETWEEN 1 AND 10),
 CHECK(budget_valid_until>budget_checked_at AND budget_valid_until<=budget_checked_at+900)
);
-- Capability evidence is separate from task authorization. No seed rows on installation.
CREATE TABLE h24_v6_project_gate (
 project_id TEXT PRIMARY KEY REFERENCES h24_project_policy(project_id),
 mode TEXT NOT NULL CHECK(mode IN ('isolated','manual_only','paused'))
);
CREATE TABLE h24_v6_capability (
 project_id TEXT NOT NULL REFERENCES h24_project_policy(project_id), operation TEXT NOT NULL,
 adapter TEXT NOT NULL, capability_state TEXT NOT NULL CHECK(capability_state IN ('candidate','available','blocked')),
 output_kind TEXT NOT NULL, prerequisites TEXT NOT NULL, rights TEXT NOT NULL,
 quota_kind TEXT NOT NULL CHECK(quota_kind IN ('actions','workers','work','device','none')),
 resume_when TEXT NOT NULL,
 PRIMARY KEY(project_id,operation)
);
CREATE TABLE h24_v6_allow (
 project_id TEXT NOT NULL, step_id TEXT NOT NULL, plan_revision INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL,onboarding_revision INTEGER NOT NULL,
 request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key), decision_id INTEGER NOT NULL,
 repo_id INTEGER NOT NULL CHECK(repo_id>0), workflow_id INTEGER NOT NULL CHECK(workflow_id>0),
 repo_full TEXT NOT NULL, branch TEXT NOT NULL, head TEXT NOT NULL CHECK(length(head)=40),
 proof_digest TEXT NOT NULL CHECK(length(proof_digest)=64),
 operation TEXT NOT NULL CHECK(operation IN ('commit-offline','sync-diagnosis','update-offline')),
 read_scope TEXT CHECK(read_scope IN ('ev104-sync-fixtures','ev104-update-fixtures')),
 CHECK((operation='commit-offline' AND read_scope IS NULL) OR
   (project_id='EVOLUZIONE' AND ((operation='sync-diagnosis' AND step_id='EVO2-104-SYNC-DIAG-OFFLINE' AND read_scope IS 'ev104-sync-fixtures') OR
    (operation='update-offline' AND step_id='EVO2-104-UPDATE-COMPONENT-OFFLINE' AND read_scope IS 'ev104-update-fixtures')))),
 PRIMARY KEY(project_id,step_id,plan_revision),
 FOREIGN KEY(project_id,step_id,plan_revision) REFERENCES h24_ready_step_v1(project_id,step_id,plan_revision)
);
CREATE TABLE h24_v6_read_overlap (
 project_id TEXT PRIMARY KEY REFERENCES h24_project_policy(project_id),
 cap INTEGER NOT NULL CHECK(cap BETWEEN 1 AND 2)
);
ALTER TABLE h24_step_dispatch_v1 ADD COLUMN v6_read_scope TEXT
 CHECK(v6_read_scope IN ('ev104-sync-fixtures','ev104-update-fixtures'));
DROP INDEX h24_step_dispatch_writer_v1;
CREATE UNIQUE INDEX h24_v6_read_scope_once
 ON h24_step_dispatch_v1(project_id,v6_read_scope)
 WHERE v6_read_scope IS NOT NULL AND state IN ('reserved','running','uncertain');
CREATE INDEX h24_v6_open_project ON h24_step_dispatch_v1(project_id,state);
CREATE TRIGGER h24_v6_claim_scope BEFORE INSERT ON h24_step_dispatch_v1 BEGIN
 SELECT CASE WHEN NEW.v6_read_scope IS NOT NULL AND NOT EXISTS (
   SELECT 1 FROM h24_v6_authorized a WHERE a.project_id=NEW.project_id AND a.step_id=NEW.step_id
   AND a.plan_revision=NEW.plan_revision AND a.request_key=NEW.request_key AND a.decision_id=NEW.decision_id
   AND a.policy_revision=NEW.policy_revision AND a.read_scope IS NEW.v6_read_scope AND NEW.origin='scheduled'
 ) THEN RAISE(ABORT,'H24_UNAPPROVED_READ_SCOPE') END;
 SELECT CASE WHEN EXISTS (
   SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')
   AND (NEW.v6_read_scope IS NULL OR s.v6_read_scope IS NULL OR s.v6_read_scope=NEW.v6_read_scope)
 ) OR (SELECT count(*) FROM h24_step_dispatch_v1 s WHERE s.project_id=NEW.project_id AND s.state IN ('reserved','running','uncertain')) >=
   coalesce((SELECT cap FROM h24_v6_read_overlap WHERE project_id=NEW.project_id),1)
 THEN RAISE(ABORT,'H24_SCOPE_BUSY') END;
END;
CREATE TRIGGER h24_v6_claim_scope_immutable BEFORE UPDATE OF v6_read_scope ON h24_step_dispatch_v1
 WHEN NEW.v6_read_scope IS NOT OLD.v6_read_scope BEGIN SELECT RAISE(ABORT,'H24_SCOPE_IMMUTABLE'); END;
CREATE TABLE h24_v6_execution (
 claim_ref TEXT PRIMARY KEY REFERENCES h24_step_dispatch_v1(claim_ref),
 correlation TEXT NOT NULL UNIQUE CHECK(length(correlation)=64),
 submission_ref TEXT UNIQUE, sent_at INTEGER, provider_entered_at INTEGER,
 repo_id INTEGER NOT NULL, workflow_id INTEGER NOT NULL, repo_full TEXT NOT NULL,
 branch TEXT NOT NULL, head TEXT NOT NULL, proof_digest TEXT NOT NULL, operation TEXT NOT NULL,
 native_run INTEGER, observed_at INTEGER, completed_at INTEGER,
 completed_digest TEXT, product_sha256 TEXT, product_json TEXT, next_project TEXT, next_step TEXT, next_revision INTEGER,
 UNIQUE (repo_id,native_run),
 CHECK((submission_ref IS NULL)=(sent_at IS NULL)),
 CHECK(provider_entered_at IS NULL OR (sent_at IS NOT NULL AND provider_entered_at>=sent_at)),
 CHECK(completed_at IS NULL OR (native_run IS NOT NULL AND completed_digest=proof_digest))
);
CREATE INDEX h24_v6_submission_times ON h24_v6_execution(sent_at);
-- Only current, exact project/step authorization. The owner-attested mapping is
-- not produced from free text and is never added by the runner.
CREATE VIEW h24_v6_authorized AS
SELECT a.*, q.priority
FROM h24_v6_allow a
 JOIN h24_v6_project_gate pg ON pg.project_id=a.project_id AND pg.mode='isolated'
 JOIN h24_v6_capability cap ON cap.project_id=a.project_id AND cap.operation=a.operation
 JOIN h24_ready_step_v1 q USING(project_id,step_id,plan_revision,policy_revision,onboarding_revision)
 JOIN h24_project_policy p ON p.project_id=a.project_id AND p.mode='active' AND p.policy_revision=a.policy_revision
 JOIN h24_supervision_routes r ON r.project_id=a.project_id AND r.policy_revision=a.policy_revision AND r.onboarding_revision=a.onboarding_revision
 JOIN h24_handoff_request h ON h.request_key=a.request_key AND h.decision_id=a.decision_id
WHERE cap.capability_state='available' AND cap.adapter='github-private-v1' AND cap.quota_kind='actions' AND r.mode='active' AND r.enabled=1 AND r.read_handoff=1 AND r.exec_modes='isolated_cloud'
 AND r.source_ref=q.source_ref AND r.mandate_ref=q.mandate_ref AND r.spec_ref=q.spec_ref
 AND h.source_ref=q.source_ref AND h.project_id=q.project_id AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
 AND h.task=q.step_id AND h.revision=q.plan_revision
 AND q.state='candidate'
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request newer WHERE newer.project_id=h.project_id AND newer.task=h.task AND newer.revision>h.revision)
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 newer WHERE newer.project_id=q.project_id AND newer.step_id=q.step_id AND newer.plan_revision>q.plan_revision);
CREATE VIEW h24_v6_eligible AS
SELECT a.* FROM h24_v6_authorized a JOIN h24_ready_queue_v1 q USING(project_id,step_id,plan_revision)
WHERE q.queue_status='CANDIDATE_PRECHECK'
AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=a.project_id
 AND ((s.step_id=a.step_id AND s.plan_revision=a.plan_revision) OR
 (s.state IN ('reserved','running','uncertain') AND (a.read_scope IS NULL OR s.v6_read_scope IS NULL OR s.v6_read_scope=a.read_scope))))
AND (SELECT count(*) FROM h24_step_dispatch_v1 s WHERE s.project_id=a.project_id
 AND s.state IN ('reserved','running','uncertain')) < coalesce((SELECT cap FROM h24_v6_read_overlap WHERE project_id=a.project_id),1);

CREATE TABLE h24_v6_quarantine (
 claim_ref TEXT PRIMARY KEY REFERENCES h24_v6_execution(claim_ref),
 run_id INTEGER NOT NULL, concluded TEXT NOT NULL, disposition TEXT NOT NULL,
 observed_at INTEGER NOT NULL, started_at INTEGER NOT NULL, finished_at INTEGER NOT NULL,
 product_sha256 TEXT, product_json TEXT,
 CHECK(finished_at>=started_at AND observed_at>=finished_at),
 CHECK(disposition IN ('authorization_changed','proof_rejected'))
);
CREATE TRIGGER h24_v6_quarantine_receipt AFTER INSERT ON h24_v6_quarantine BEGIN
 UPDATE h24_step_dispatch_v1 SET state='blocked',reason='terminal_'||NEW.disposition,
   started_at=NEW.started_at,finished_at=NEW.finished_at,exec_ref='github-run:'||NEW.run_id
 WHERE claim_ref=NEW.claim_ref AND state IN ('uncertain','running')
 AND EXISTS(SELECT 1 FROM h24_v6_execution WHERE claim_ref=NEW.claim_ref AND native_run=NEW.run_id AND provider_entered_at IS NOT NULL);
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_UNPROVEN_TERMINAL') END;
END;
