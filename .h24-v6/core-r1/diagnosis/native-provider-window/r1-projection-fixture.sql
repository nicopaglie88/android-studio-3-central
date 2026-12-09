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
