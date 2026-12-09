-- Isolated SQLite/D1 lab only; not a migration or an independent dispatcher.
CREATE TABLE h24_ai_r1_batch_receipt_test(
 claim_ref TEXT PRIMARY KEY, project_id TEXT NOT NULL,step_id TEXT NOT NULL,
 policy_revision INTEGER NOT NULL CHECK(policy_revision>0),fence INTEGER NOT NULL CHECK(fence>0),
 model TEXT NOT NULL,request_id TEXT NOT NULL UNIQUE,external_ref TEXT NOT NULL UNIQUE,
 opened_ms INTEGER NOT NULL,expires_ms INTEGER NOT NULL CHECK(expires_ms>opened_ms)
) STRICT;
CREATE TABLE h24_ai_r1_batch_proof_test(
 claim_ref TEXT PRIMARY KEY REFERENCES h24_ai_r1_batch_receipt_test(claim_ref),
 kind TEXT NOT NULL CHECK(kind IN ('success','failure')), artifact TEXT,sha256 TEXT, event_at TEXT NOT NULL,
 CHECK((kind='failure' AND artifact IS NULL AND sha256 IS NULL) OR
       (kind='success' AND artifact IS NOT NULL AND sha256 IS NOT NULL AND
        length(CAST(artifact AS BLOB)) BETWEEN 1 AND 12000 AND length(sha256)=64))
) STRICT;
CREATE TRIGGER h24_ai_r1_batch_receipt_test_no_update BEFORE UPDATE ON h24_ai_r1_batch_receipt_test
 BEGIN SELECT RAISE(ABORT,'immutable_test_receipt'); END;
CREATE TRIGGER h24_ai_r1_batch_proof_test_no_update BEFORE UPDATE ON h24_ai_r1_batch_proof_test
 BEGIN SELECT RAISE(ABORT,'immutable_test_proof'); END;
