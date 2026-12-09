PRAGMA foreign_keys=ON;
CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY,mode TEXT,policy_revision INTEGER);
CREATE TABLE h24_v6_project_gate(project_id TEXT PRIMARY KEY,mode TEXT);
CREATE TABLE h24_ready_step_v1(project_id TEXT,step_id TEXT,plan_revision INTEGER,policy_revision INTEGER,proof_ref TEXT,state TEXT,updated_at INTEGER,PRIMARY KEY(project_id,step_id,plan_revision));
CREATE TABLE h24_handoff_request(project_id TEXT,request_key TEXT PRIMARY KEY,task TEXT,revision INTEGER,
 decision_id INTEGER,status TEXT,outcome TEXT,conflict INTEGER);
CREATE TABLE h24_step_dispatch_v1 (
 project_id TEXT NOT NULL, step_id TEXT NOT NULL, plan_revision INTEGER NOT NULL,
 request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key), decision_id INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL, origin TEXT NOT NULL CHECK(origin IN ('manual','scheduled','native_callback')),
 cause_ref TEXT NOT NULL CHECK(length(trim(cause_ref))>0), claim_ref TEXT NOT NULL UNIQUE,
 state TEXT NOT NULL CHECK(state IN ('reserved','running','uncertain','completed','failed','blocked')),
 reserved_at INTEGER NOT NULL DEFAULT (unixepoch()), started_at INTEGER, finished_at INTEGER, exec_ref TEXT UNIQUE, proof_ref TEXT, reason TEXT,
 PRIMARY KEY(project_id,step_id,plan_revision),
 FOREIGN KEY(project_id,step_id,plan_revision) REFERENCES h24_ready_step_v1(project_id,step_id,plan_revision),
 CHECK((state NOT IN ('running','completed')) OR (started_at IS NOT NULL AND length(trim(coalesce(exec_ref,'')))>0)),
 CHECK(state<>'completed' OR (finished_at IS NOT NULL AND length(trim(coalesce(proof_ref,'')))>0)),
 CHECK(state NOT IN ('blocked','failed','uncertain') OR length(trim(coalesce(reason,'')))>0)
);

CREATE TRIGGER h24_v6_r1_verify_atomic
AFTER UPDATE ON h24_step_dispatch_v1
WHEN NEW.state='completed'
BEGIN
 UPDATE h24_ready_step_v1 SET state='verified',proof_ref=NEW.proof_ref,updated_at=unixepoch()
 WHERE project_id=NEW.project_id AND step_id=NEW.step_id AND plan_revision=NEW.plan_revision
 AND policy_revision=NEW.policy_revision AND state='candidate'
 AND EXISTS(SELECT 1 FROM h24_project_policy p WHERE p.project_id=NEW.project_id AND p.mode='active' AND p.policy_revision=NEW.policy_revision)
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 n WHERE n.project_id=NEW.project_id AND n.step_id=NEW.step_id AND n.plan_revision>NEW.plan_revision);
END;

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

CREATE TABLE h24_ai_r1_batch_wrapper_pin_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_ai_r1_batch_receipt_test(claim_ref),
 workflow_id TEXT NOT NULL, instance_id TEXT NOT NULL UNIQUE, graph_version TEXT NOT NULL, worker_release TEXT NOT NULL, step_name TEXT NOT NULL,
 accepted_ms INTEGER NOT NULL
) STRICT;
CREATE TRIGGER h24_ai_r1_batch_wrapper_pin_no_update BEFORE UPDATE ON h24_ai_r1_batch_wrapper_pin_test
 BEGIN SELECT RAISE(ABORT,'immutable_wrapper_pin'); END;

CREATE TABLE r42_config(id TEXT PRIMARY KEY CHECK(id='R42'), workflow_id TEXT NOT NULL,graph_id TEXT NOT NULL,read_workflow_id TEXT NOT NULL,read_graph_id TEXT NOT NULL,worker_release TEXT NOT NULL,configured_ms INTEGER NOT NULL,expires_ms INTEGER NOT NULL,quota_neurons REAL NOT NULL,marker TEXT NOT NULL CHECK(marker='isolated-only')) STRICT;
CREATE TRIGGER r42_config_no_update BEFORE UPDATE ON r42_config BEGIN SELECT RAISE(ABORT,'immutable_config'); END;
CREATE TABLE r42_effect(claim_ref TEXT PRIMARY KEY, opened_ms INTEGER NOT NULL,release TEXT NOT NULL,cap INTEGER NOT NULL CHECK(cap=100)) STRICT;
CREATE TRIGGER r42_enter_once AFTER INSERT ON r42_effect BEGIN
 UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='workers_ai_batch_provider_entered'
 WHERE claim_ref=NEW.claim_ref AND state='reserved' AND project_id='h24-infrastructure-return-test' AND step_id='provider-terminal-normalization'
 AND EXISTS(SELECT 1 FROM h24_project_policy q JOIN h24_v6_project_gate g USING(project_id)
   WHERE q.project_id=h24_step_dispatch_v1.project_id AND q.policy_revision=h24_step_dispatch_v1.policy_revision AND q.mode='active' AND g.mode='isolated');
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'test_effect_barrier_not_unique') END;
END;
CREATE TABLE r42_acceptance(claim_ref TEXT PRIMARY KEY,request_id TEXT NOT NULL UNIQUE,accepted_ms INTEGER NOT NULL,status TEXT NOT NULL CHECK(status IN('queued','running')),release TEXT NOT NULL) STRICT;
CREATE TRIGGER r42_proof_of_receipt AFTER INSERT ON r42_acceptance BEGIN
 INSERT INTO h24_ai_r1_batch_receipt_test (claim_ref,project_id,step_id,policy_revision,fence,model,request_id,external_ref,opened_ms,expires_ms)
 SELECT p.claim_ref,p.project_id,p.step_id,p.policy_revision,p.fence,p.model,NEW.request_id,'r42-terminal-audit-fixed',e.opened_ms,c.expires_ms
 FROM h24_ai_r1_batch_pin_test p JOIN r42_effect e ON e.claim_ref=p.claim_ref AND e.release=NEW.release
 JOIN r42_config c ON c.id='R42' AND c.worker_release=e.release
 WHERE p.claim_ref=NEW.claim_ref AND NEW.accepted_ms BETWEEN e.opened_ms AND c.expires_ms;
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'test_receipt_scope_absent') END;
 INSERT INTO h24_ai_r1_batch_wrapper_pin_test(claim_ref,workflow_id,instance_id,graph_version,worker_release,step_name,accepted_ms)
 SELECT NEW.claim_ref,c.workflow_id,'r42-ai-terminal-audit-01',c.graph_id,c.worker_release,'one terminal-audit batch-1',NEW.accepted_ms FROM r42_config c WHERE c.id='R42';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'test_wrapper_pin_absent') END;
END;
CREATE TABLE r42_trace(stage TEXT PRIMARY KEY,value TEXT NOT NULL,at_ms INTEGER NOT NULL) STRICT;
CREATE TABLE r42_next_gate(native_id TEXT PRIMARY KEY,predecessor_ref TEXT NOT NULL UNIQUE,sha256 TEXT NOT NULL,native_event_ms INTEGER NOT NULL) STRICT;
CREATE TRIGGER r42_next_reserved AFTER INSERT ON r42_next_gate BEGIN
 INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state)
 SELECT k.project_id,k.step_id,k.plan_revision,h.request_key,h.decision_id,k.policy_revision,'native_callback',o.claim_ref,'r42-reader-claim','reserved'
 FROM h24_ai_r1_signal_pending_test o JOIN h24_ready_step_v1 k ON k.project_id=o.project_id AND k.policy_revision=o.policy_revision AND k.step_id='readback-terminal-proof' AND k.plan_revision=1 AND k.state='candidate'
 JOIN h24_handoff_request h ON h.project_id=k.project_id AND h.request_key='h24-infrastructure-return-test/reader/1' AND h.decision_id=194 AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0 
 JOIN h24_ai_r1_batch_proof_test r ON r.claim_ref=o.claim_ref AND r.kind='success' AND r.sha256=NEW.sha256
 WHERE o.claim_ref=NEW.predecessor_ref 
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request n WHERE n.project_id=h.project_id AND n.task=h.task AND n.revision>h.revision)
 AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=k.project_id AND s.state IN('running','uncertain','reserved'));
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'test_successor_authority_missing') END;
 UPDATE h24_ai_r1_signal_outbox_test SET signal='acknowledged' WHERE claim_ref=NEW.predecessor_ref AND signal='pending';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'test_successor_ack_not_unique') END;
END;
CREATE TABLE r42_reader_proof(native_id TEXT PRIMARY KEY NOT NULL, predecessor_sha TEXT NOT NULL,product TEXT NOT NULL,product_sha TEXT NOT NULL,work_start INTEGER NOT NULL,work_end INTEGER NOT NULL) STRICT;
CREATE TRIGGER r42_reader_terminal AFTER INSERT ON r42_reader_proof BEGIN
 UPDATE h24_step_dispatch_v1 SET state='completed',started_at=NEW.work_start,finished_at=NEW.work_end,exec_ref='cloudflare-workflow:'||NEW.native_id,proof_ref='r42-reader:'||NEW.product_sha,reason=NULL
 WHERE claim_ref='r42-reader-claim' AND cause_ref='r42-terminal-claim' AND origin='native_callback' AND state='reserved'
 AND EXISTS(SELECT 1 FROM r42_next_gate g WHERE g.native_id=NEW.native_id AND g.predecessor_ref=h24_step_dispatch_v1.cause_ref AND g.sha256=NEW.predecessor_sha);
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'test_reader_close_not_unique') END;
END;
