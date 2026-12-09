-- Isolated TEST only. Foreign key targets and ready projection must be the genuine R1 schema.
-- This table is provider evidence, not a second ready queue.
CREATE TABLE h24_v6_ai_receipt_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_step_dispatch_v1(claim_ref),
 item TEXT NOT NULL UNIQUE,
 model TEXT NOT NULL,
 proof_gate TEXT NOT NULL,
 entered_ms INTEGER NOT NULL,
 return_until_ms INTEGER NOT NULL CHECK(return_until_ms>entered_ms),
 native_started_ms INTEGER CHECK(native_started_ms IS NULL OR native_started_ms BETWEEN entered_ms AND return_until_ms),
 request_id TEXT UNIQUE
);
CREATE TABLE h24_v6_ai_proof_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_v6_ai_receipt_test(claim_ref),
 request_id TEXT NOT NULL UNIQUE,
 digest TEXT NOT NULL CHECK(length(digest)=64 AND digest NOT GLOB '*[^a-f0-9]*'),
 proof_ref TEXT NOT NULL,
 event_ms INTEGER NOT NULL,
 signal TEXT NOT NULL DEFAULT 'suppressed' CHECK(signal IN ('suppressed','pending','acked'))
);
CREATE TRIGGER h24_v6_ai_verify_test AFTER INSERT ON h24_v6_ai_proof_test
BEGIN
 UPDATE h24_v6_ai_receipt_test SET request_id=NEW.request_id
 WHERE claim_ref=NEW.claim_ref AND (request_id IS NULL OR request_id=NEW.request_id);
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'AI_RECEIPT_CONFLICT') END;
 UPDATE h24_step_dispatch_v1 SET state='completed',reason=NULL,
  started_at=(SELECT CAST(native_started_ms/1000 AS INTEGER) FROM h24_v6_ai_receipt_test r WHERE r.claim_ref=NEW.claim_ref),
  finished_at=CAST(NEW.event_ms/1000 AS INTEGER),exec_ref='workers-ai:'||NEW.request_id,proof_ref=NEW.proof_ref
 WHERE claim_ref=NEW.claim_ref AND state IN ('uncertain','running')
 AND EXISTS(SELECT 1 FROM h24_v6_ai_receipt_test r WHERE r.claim_ref=NEW.claim_ref
   AND r.native_started_ms BETWEEN r.entered_ms AND NEW.event_ms);
 UPDATE h24_v6_ai_proof_test SET signal='pending' WHERE claim_ref=NEW.claim_ref AND EXISTS(
 SELECT 1 FROM h24_step_dispatch_v1 s
 JOIN h24_project_policy p ON p.project_id=s.project_id AND p.mode='active' AND p.policy_revision=s.policy_revision
 JOIN h24_ready_step_v1 v ON v.project_id=s.project_id AND v.step_id=s.step_id AND v.plan_revision=s.plan_revision
 AND v.policy_revision=s.policy_revision AND v.state='verified' AND v.proof_ref=NEW.proof_ref
 WHERE s.claim_ref=NEW.claim_ref AND s.state='completed' AND s.proof_ref=NEW.proof_ref
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=v.project_id AND n.step_id=v.step_id AND n.plan_revision>v.plan_revision));
END;
