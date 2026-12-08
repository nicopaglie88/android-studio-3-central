-- Atomic migration only while disarmed. Preserve evidence and never replay.
CREATE TABLE h24_v6_reverse_gate (ok INTEGER NOT NULL CHECK(ok=1));
INSERT INTO h24_v6_reverse_gate SELECT CASE WHEN
 EXISTS(SELECT 1 FROM h24_v6_runtime WHERE armed=1)
 OR EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s JOIN h24_v6_execution USING(claim_ref)
   WHERE s.state IN ('reserved','running','uncertain'))
 THEN 0 ELSE 1 END;
CREATE UNIQUE INDEX h24_step_dispatch_writer_v1 ON h24_step_dispatch_v1(project_id)
 WHERE state IN ('reserved','running','uncertain');
DROP TABLE h24_v6_reverse_gate;
