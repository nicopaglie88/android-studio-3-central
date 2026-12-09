-- H24 R1 TEST candidate; do not apply to production or point at Gmail outbox.
CREATE TABLE h24_v6_codex_receipt_candidate (
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_step_dispatch_v1(claim_ref),
 nonce TEXT NOT NULL UNIQUE CHECK(length(nonce)=32 AND nonce NOT GLOB '*[^a-f0-9]*'),
 native_id TEXT NOT NULL UNIQUE CHECK(substr(native_id,1,5)='task_' AND length(native_id) BETWEEN 21 AND 101 AND substr(native_id,6) NOT GLOB '*[^A-Za-z0-9_-]*'),
 base_sha TEXT NOT NULL CHECK(length(base_sha)=40 AND base_sha NOT GLOB '*[^a-f0-9]*'),
 entered_at INTEGER NOT NULL, recorded_at INTEGER NOT NULL CHECK(recorded_at>=entered_at)
);
CREATE TABLE h24_v6_codex_proof_candidate (
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_v6_codex_receipt_candidate(claim_ref),
 nonce TEXT NOT NULL,native_id TEXT NOT NULL UNIQUE,base_sha TEXT NOT NULL,
 digest TEXT NOT NULL CHECK(length(digest)=64 AND digest NOT GLOB '*[^a-f0-9]*'),
 proof_ref TEXT NOT NULL CHECK(length(trim(proof_ref)) BETWEEN 1 AND 2048),
 started_at INTEGER NOT NULL, finished_at INTEGER NOT NULL CHECK(finished_at>=started_at)
);
CREATE TABLE h24_v6_codex_outbox_candidate (
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_v6_codex_proof_candidate(claim_ref),
 project_id TEXT NOT NULL, policy_revision INTEGER NOT NULL,
 state TEXT NOT NULL DEFAULT 'pending' CHECK(state IN ('pending','acked','superseded')),
 created_at INTEGER NOT NULL DEFAULT (unixepoch()),
 updated_at INTEGER NOT NULL DEFAULT (unixepoch())
);
CREATE TRIGGER h24_v6_codex_close_candidate AFTER INSERT ON h24_v6_codex_proof_candidate
BEGIN
 UPDATE h24_step_dispatch_v1 SET state='completed', started_at=NEW.started_at, finished_at=NEW.finished_at,
  exec_ref='codex-cloud:'||NEW.native_id, proof_ref=NEW.proof_ref, reason=NULL
 WHERE claim_ref=NEW.claim_ref AND state IN ('uncertain','running')
   AND EXISTS(SELECT 1 FROM h24_v6_codex_receipt_candidate r WHERE r.claim_ref=NEW.claim_ref
     AND r.nonce=NEW.nonce AND r.native_id=NEW.native_id AND r.base_sha=NEW.base_sha AND r.entered_at<=NEW.started_at);
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_UNPROVEN_CODEX_COMPLETION') END;
 INSERT INTO h24_v6_codex_outbox_candidate(claim_ref,project_id,policy_revision)
 SELECT s.claim_ref,s.project_id,s.policy_revision FROM h24_step_dispatch_v1 s
 JOIN h24_project_policy p ON p.project_id=s.project_id AND p.mode='active' AND p.policy_revision=s.policy_revision
 JOIN h24_v6_project_gate g ON g.project_id=s.project_id AND g.mode='isolated'
 -- Keep R1 as the sole writer of the ready-step projection; without it, fail closed
 -- for the next job, not for the historical result. No second availability registry.
 JOIN h24_ready_step_v1 v ON v.project_id=s.project_id AND v.step_id=s.step_id
   AND v.plan_revision=s.plan_revision AND v.policy_revision=s.policy_revision
   AND v.state='verified' AND v.proof_ref=NEW.proof_ref
 WHERE s.claim_ref=NEW.claim_ref
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=v.project_id
                AND n.step_id=v.step_id AND n.plan_revision>v.plan_revision);
END;
