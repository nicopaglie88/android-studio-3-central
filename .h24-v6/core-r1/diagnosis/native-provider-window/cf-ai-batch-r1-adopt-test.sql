-- Isolation-only proof adoption, layered beside the R1 TEST projection.
-- No alternative job queue; the outbox contains only an existing completed claim signal.
CREATE TABLE h24_ai_r1_batch_pin_test(
 claim_ref TEXT PRIMARY KEY NOT NULL, project_id TEXT NOT NULL,step_id TEXT NOT NULL,
 plan_revision INTEGER NOT NULL CHECK(plan_revision>0), policy_revision INTEGER NOT NULL CHECK(policy_revision>0),
 request_key TEXT NOT NULL, decision_id INTEGER NOT NULL CHECK(decision_id>0),
 fence INTEGER NOT NULL CHECK(fence>0), model TEXT NOT NULL
) STRICT;
CREATE TRIGGER h24_ai_r1_batch_pin_test_no_update BEFORE UPDATE ON h24_ai_r1_batch_pin_test
 BEGIN SELECT RAISE(ABORT,'immutable_test_pin'); END;
CREATE TABLE h24_ai_r1_signal_outbox_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_ai_r1_batch_proof_test(claim_ref),
 project_id TEXT NOT NULL,policy_revision INTEGER NOT NULL,kind TEXT NOT NULL CHECK(kind='verified_claim'),
 created_at INTEGER NOT NULL DEFAULT (unixepoch()),
 signal TEXT NOT NULL DEFAULT 'pending' CHECK(signal IN ('pending','acknowledged','superseded'))
) STRICT;
CREATE TRIGGER h24_ai_r1_adopt_test AFTER INSERT ON h24_ai_r1_batch_proof_test
BEGIN
 UPDATE h24_step_dispatch_v1 SET state=CASE WHEN NEW.kind='success' THEN 'completed' ELSE 'failed' END,
   proof_ref=CASE WHEN NEW.kind='success' THEN 'ai-batch-test:'||(SELECT request_id FROM h24_ai_r1_batch_receipt_test WHERE claim_ref=NEW.claim_ref)||'/'||NEW.sha256 ELSE NULL END,
   finished_at=unixepoch(NEW.event_at),reason=CASE WHEN NEW.kind='failure' THEN 'workers_ai_batch_terminal_failed' ELSE NULL END
 WHERE h24_step_dispatch_v1.claim_ref=NEW.claim_ref AND h24_step_dispatch_v1.state IN ('uncertain','running')
  AND EXISTS(SELECT 1 FROM h24_ai_r1_batch_pin_test pin JOIN h24_ai_r1_batch_receipt_test r USING(claim_ref)
   WHERE pin.claim_ref=h24_step_dispatch_v1.claim_ref AND pin.project_id=h24_step_dispatch_v1.project_id AND pin.step_id=h24_step_dispatch_v1.step_id
     AND pin.plan_revision=h24_step_dispatch_v1.plan_revision AND pin.policy_revision=h24_step_dispatch_v1.policy_revision
     AND pin.request_key=h24_step_dispatch_v1.request_key AND pin.decision_id=h24_step_dispatch_v1.decision_id
     AND r.project_id=pin.project_id AND r.step_id=pin.step_id AND r.policy_revision=pin.policy_revision 
     AND r.fence=pin.fence AND r.model=pin.model
     AND h24_step_dispatch_v1.exec_ref='workers-ai-batch:'||r.request_id
     AND unixepoch(NEW.event_at,'subsec')*1000 BETWEEN r.opened_ms AND r.expires_ms
     AND h24_step_dispatch_v1.started_at BETWEEN CAST(r.opened_ms/1000 AS INTEGER) AND unixepoch(NEW.event_at));
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_UNPROVEN_BATCH_CLOSE') END;
 INSERT INTO h24_ai_r1_signal_outbox_test(claim_ref,project_id,policy_revision,kind)
 SELECT s.claim_ref,s.project_id,s.policy_revision,'verified_claim'
 FROM h24_step_dispatch_v1 s
 JOIN h24_project_policy p ON p.project_id=s.project_id AND p.policy_revision=s.policy_revision AND p.mode='active'
 JOIN h24_v6_project_gate g ON g.project_id=s.project_id AND g.mode='isolated'
 JOIN h24_ready_step_v1 k ON k.project_id=s.project_id AND k.step_id=s.step_id 
     AND k.plan_revision=s.plan_revision AND k.policy_revision=s.policy_revision
     AND k.state='verified' AND k.proof_ref=s.proof_ref
 JOIN h24_handoff_request h ON h.request_key=s.request_key AND h.decision_id=s.decision_id 
     AND h.project_id=s.project_id AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0 
 WHERE s.claim_ref=NEW.claim_ref AND NEW.kind='success'
  AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.task=h.task AND n.revision>h.revision)
  AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=k.project_id
          AND n.step_id=k.step_id AND n.plan_revision>k.plan_revision);
END;
-- Read-only recovery hint for the existing CORE turn. Its reader cannot claim or ACK any job.
CREATE VIEW h24_ai_r1_signal_pending_test AS
 SELECT o.claim_ref,o.project_id,o.policy_revision,o.created_at
 FROM h24_ai_r1_signal_outbox_test o
 JOIN h24_step_dispatch_v1 s ON s.claim_ref=o.claim_ref AND s.project_id=o.project_id AND s.policy_revision=o.policy_revision AND s.state='completed'
 JOIN h24_project_policy p ON p.project_id=o.project_id AND p.mode='active' AND p.policy_revision=o.policy_revision
 JOIN h24_v6_project_gate g ON g.project_id=o.project_id AND g.mode='isolated'
 JOIN h24_ready_step_v1 k ON k.project_id=s.project_id AND k.step_id=s.step_id AND k.plan_revision=s.plan_revision AND k.policy_revision=s.policy_revision AND k.proof_ref=s.proof_ref AND k.state='verified'
 JOIN h24_handoff_request h ON h.request_key=s.request_key AND h.decision_id=s.decision_id AND h.project_id=s.project_id AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0 
 WHERE o.signal='pending' AND o.kind='verified_claim'
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.task=h.task AND n.revision>h.revision)
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=k.project_id AND n.step_id=k.step_id AND n.plan_revision>k.plan_revision);
