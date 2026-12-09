CREATE TABLE h24_ai_r1_batch_wrapper_pin_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_ai_r1_batch_receipt_test(claim_ref),
 workflow_id TEXT NOT NULL, instance_id TEXT NOT NULL UNIQUE, graph_version TEXT NOT NULL, worker_release TEXT NOT NULL, step_name TEXT NOT NULL,
 accepted_ms INTEGER NOT NULL
) STRICT;
CREATE TRIGGER h24_ai_r1_batch_wrapper_pin_no_update BEFORE UPDATE ON h24_ai_r1_batch_wrapper_pin_test
 BEGIN SELECT RAISE(ABORT,'immutable_wrapper_pin'); END;
