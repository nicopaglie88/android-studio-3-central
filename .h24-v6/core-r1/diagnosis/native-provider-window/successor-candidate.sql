-- Install only beside the H24 R1 and Codex TEST projections. Do not bind live.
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
