-- Install only beside the H24 R1 and Codex TEST projections. Do not bind live.
-- An authenticated R1 gate must pin one exact successor per predecessor in TEST.
-- This is an authorization projection, not a second ready queue. The callback never writes it.
CREATE TABLE h24_v6_codex_successor_authorization_candidate (
 predecessor_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_v6_codex_outbox_candidate(claim_ref),
 project_id TEXT NOT NULL, step_id TEXT NOT NULL,
 plan_revision INTEGER NOT NULL CHECK(plan_revision>0),
 policy_revision INTEGER NOT NULL CHECK(policy_revision>0),
 source_ref TEXT NOT NULL,
 request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key),
 decision_id INTEGER NOT NULL CHECK(decision_id>0),
 request_digest TEXT NOT NULL CHECK(length(trim(request_digest)) BETWEEN 1 AND 128),
 checkpoint_ref TEXT NOT NULL CHECK(length(trim(checkpoint_ref)) BETWEEN 1 AND 2048),
 valid_until INTEGER NOT NULL CHECK(valid_until>0)
);
-- Ack means the attempt is durably fenced, never that the provider accepted it.
CREATE TRIGGER h24_v6_codex_ack_successor_candidate
AFTER UPDATE ON h24_step_dispatch_v1
WHEN OLD.state='reserved' AND NEW.state='uncertain'
 AND NEW.origin='native_callback' AND NEW.reason='codex_successor_entered'
BEGIN
 UPDATE h24_v6_codex_outbox_candidate
 SET state='acked',updated_at=unixepoch()
 WHERE claim_ref=NEW.cause_ref AND project_id=NEW.project_id
 AND policy_revision=NEW.policy_revision AND state='pending';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_SUCCESSOR_ACK_NOT_UNIQUE') END;
END;
