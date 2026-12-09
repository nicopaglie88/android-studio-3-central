-- Private CORE TEST only. The claim is canonical; this is a one-to-one receipt of outbox consumption.
CREATE TABLE h24_v6_codex_consumption_candidate(
 cause_claim TEXT PRIMARY KEY NOT NULL REFERENCES h24_v6_codex_outbox_candidate(claim_ref),
 next_claim TEXT NOT NULL UNIQUE,
 project_id TEXT NOT NULL,step_id TEXT NOT NULL,plan_revision INTEGER NOT NULL,
 request_key TEXT NOT NULL,decision_id INTEGER NOT NULL,policy_revision INTEGER NOT NULL
);
CREATE TRIGGER h24_v6_codex_consume_candidate AFTER INSERT ON h24_v6_codex_consumption_candidate
BEGIN
 INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state)
 VALUES(NEW.project_id,NEW.step_id,NEW.plan_revision,NEW.request_key,NEW.decision_id,NEW.policy_revision,'native_callback',NEW.cause_claim,NEW.next_claim,'reserved');
 UPDATE h24_v6_codex_outbox_candidate SET state='acked',updated_at=unixepoch() WHERE claim_ref=NEW.cause_claim AND state='pending';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_OUTBOX_ALREADY_CONSUMED') END;
END;
