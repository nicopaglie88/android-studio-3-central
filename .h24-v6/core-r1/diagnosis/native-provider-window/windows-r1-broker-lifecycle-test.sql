-- Isolated Windows broker projection beside a single R1 dispatch registry.
-- The verified runner and result are established by trusted ingress outside this SQL.
CREATE TABLE r45_grant_test(
 grant_ref TEXT PRIMARY KEY NOT NULL,project_id TEXT NOT NULL,step_id TEXT NOT NULL,plan_revision INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL,request_key TEXT NOT NULL,decision_id INTEGER NOT NULL,
 runner TEXT NOT NULL,fence INTEGER NOT NULL CHECK(fence>0),recipe TEXT NOT NULL,
 expected_digest TEXT NOT NULL CHECK(length(expected_digest)=64 AND expected_digest NOT GLOB '*[^a-f0-9]*'),
 grant_until INTEGER NOT NULL
) STRICT;
CREATE VIEW r45_current_grant_test AS
 SELECT g.* FROM r45_grant_test g
 JOIN h24_ready_step_v1 k ON k.project_id=g.project_id AND k.step_id=g.step_id AND k.plan_revision=g.plan_revision
      AND k.policy_revision=g.policy_revision AND k.state='candidate'
 JOIN h24_project_policy q ON q.project_id=g.project_id AND q.policy_revision=g.policy_revision AND q.mode='active'
 JOIN h24_v6_project_gate w ON w.project_id=g.project_id AND w.mode='isolated'
 JOIN h24_handoff_request h ON h.project_id=g.project_id AND h.request_key=g.request_key AND h.decision_id=g.decision_id
      AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
 WHERE g.grant_until>unixepoch()
  AND NOT EXISTS(SELECT 1 FROM h24_handoff_request d WHERE d.project_id=h.project_id AND d.task=h.task AND d.revision>h.revision)
  AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 r WHERE r.project_id=k.project_id AND r.step_id=k.step_id AND r.plan_revision>k.plan_revision);
CREATE TABLE r45_lease_test(
 claim_ref TEXT PRIMARY KEY NOT NULL,grant_ref TEXT NOT NULL UNIQUE REFERENCES r45_grant_test(grant_ref),
 runner TEXT NOT NULL,fence INTEGER NOT NULL,issued_at INTEGER NOT NULL,until_at INTEGER NOT NULL CHECK(until_at>issued_at)
) STRICT;
CREATE TABLE r45_enter_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES r45_lease_test(claim_ref),runner TEXT NOT NULL,fence INTEGER NOT NULL,entered_at INTEGER NOT NULL
) STRICT;
CREATE TABLE r45_native_start_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES r45_enter_test(claim_ref),runner TEXT NOT NULL,fence INTEGER NOT NULL,
 native_ref TEXT NOT NULL UNIQUE CHECK(length(native_ref) BETWEEN 24 AND 160 AND native_ref GLOB 'windows-process:?*'),
 started_at INTEGER NOT NULL
) STRICT;
CREATE TABLE r45_proof_test(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES r45_native_start_test(claim_ref),runner TEXT NOT NULL,fence INTEGER NOT NULL,
 native_ref TEXT NOT NULL,digest TEXT NOT NULL CHECK(length(digest)=64 AND digest NOT GLOB '*[^a-f0-9]*'),
 proof_ref TEXT NOT NULL CHECK(length(proof_ref) BETWEEN 32 AND 300 AND proof_ref GLOB 'test-d1://windows/r45/?*'),
 finished_at INTEGER NOT NULL
) STRICT;
CREATE TRIGGER r45_reserve AFTER INSERT ON r45_lease_test BEGIN
 INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state)
 SELECT g.project_id,g.step_id,g.plan_revision,g.request_key,g.decision_id,g.policy_revision,'scheduled',g.grant_ref,NEW.claim_ref,'reserved'
 FROM r45_current_grant_test g
 WHERE g.grant_ref=NEW.grant_ref AND g.runner=NEW.runner AND g.fence=NEW.fence
  AND NEW.issued_at BETWEEN unixepoch()-2 AND unixepoch()
  AND NEW.until_at BETWEEN unixepoch()+1 AND unixepoch()+120 AND NEW.until_at<=g.grant_until
  AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 a WHERE a.project_id=g.project_id AND a.state IN ('reserved','running','uncertain'))
 ON CONFLICT(project_id,step_id,plan_revision) DO NOTHING;
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'R45_RESERVATION_NOT_ELIGIBLE') END;
END;
CREATE TRIGGER r45_enter AFTER INSERT ON r45_enter_test BEGIN
 UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='windows_provider_entered'
 WHERE state='reserved' AND claim_ref=NEW.claim_ref AND EXISTS(
  SELECT 1 FROM r45_lease_test l JOIN r45_current_grant_test g USING(grant_ref)
  WHERE l.claim_ref=NEW.claim_ref AND l.runner=NEW.runner AND g.runner=NEW.runner AND l.fence=NEW.fence AND g.fence=NEW.fence
  AND unixepoch() BETWEEN l.issued_at AND l.until_at-1 AND NEW.entered_at BETWEEN l.issued_at AND unixepoch()
  AND h24_step_dispatch_v1.cause_ref=g.grant_ref AND h24_step_dispatch_v1.decision_id=g.decision_id);
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'R45_ENTER_NOT_ELIGIBLE') END;
END;
CREATE TRIGGER r45_start AFTER INSERT ON r45_native_start_test BEGIN
 UPDATE h24_step_dispatch_v1 SET state='running',reason=NULL,started_at=NEW.started_at,exec_ref=NEW.native_ref
 WHERE state='uncertain' AND reason='windows_provider_entered' AND claim_ref=NEW.claim_ref AND EXISTS(
  SELECT 1 FROM r45_lease_test l JOIN r45_enter_test e USING(claim_ref)
  WHERE e.claim_ref=NEW.claim_ref AND e.runner=NEW.runner AND l.runner=NEW.runner AND e.fence=NEW.fence AND l.fence=NEW.fence
  AND NEW.started_at BETWEEN e.entered_at AND l.until_at AND NEW.started_at<=unixepoch());
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'R45_START_UNPROVEN') END;
END;
CREATE TRIGGER r45_conflicting_result BEFORE INSERT ON r45_proof_test
WHEN EXISTS(SELECT 1 FROM r45_proof_test p WHERE p.claim_ref=NEW.claim_ref 
 AND (p.runner<>NEW.runner OR p.fence<>NEW.fence OR p.native_ref<>NEW.native_ref OR p.digest<>NEW.digest OR p.proof_ref<>NEW.proof_ref))
 BEGIN SELECT RAISE(ABORT,'R45_CONFLICTING_RESULT'); END;
CREATE TRIGGER r45_close AFTER INSERT ON r45_proof_test BEGIN
 UPDATE h24_step_dispatch_v1 SET state='completed',proof_ref=NEW.proof_ref,finished_at=NEW.finished_at,reason=NULL
 WHERE state='running' AND claim_ref=NEW.claim_ref AND exec_ref=NEW.native_ref AND EXISTS(
  SELECT 1 FROM r45_native_start_test a JOIN r45_lease_test l USING(claim_ref) JOIN r45_grant_test g USING(grant_ref)
  WHERE a.claim_ref=NEW.claim_ref AND a.runner=NEW.runner AND a.fence=NEW.fence AND a.native_ref=NEW.native_ref
  AND g.expected_digest=NEW.digest AND NEW.proof_ref='test-d1://windows/r45/'||NEW.digest
  AND NEW.finished_at BETWEEN a.started_at AND l.until_at+60 AND NEW.finished_at<=unixepoch());
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'R45_CLOSE_UNPROVEN') END;
END;
CREATE TRIGGER r45_grant_no_update BEFORE UPDATE ON r45_grant_test BEGIN SELECT RAISE(ABORT,'R45_IMMUTABLE'); END;
CREATE TRIGGER r45_lease_no_update BEFORE UPDATE ON r45_lease_test BEGIN SELECT RAISE(ABORT,'R45_IMMUTABLE'); END;
CREATE TRIGGER r45_enter_no_update BEFORE UPDATE ON r45_enter_test BEGIN SELECT RAISE(ABORT,'R45_IMMUTABLE'); END;
CREATE TRIGGER r45_native_start_no_update BEFORE UPDATE ON r45_native_start_test BEGIN SELECT RAISE(ABORT,'R45_IMMUTABLE'); END;
CREATE TRIGGER r45_proof_no_update BEFORE UPDATE ON r45_proof_test BEGIN SELECT RAISE(ABORT,'R45_IMMUTABLE'); END;
