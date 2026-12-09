-- Additive read model only. Existing audit/dispatch tables remain authoritative.
CREATE VIEW h24_handoff_audit_with_r1_v1 AS
WITH scope AS (
 SELECT a.*, p.policy_revision AS r1_policy_revision
 FROM h24_handoff_audit_v1 a
 LEFT JOIN h24_project_policy p ON p.project_id=a.project_id
), stats AS (
 SELECT a.request_key,
  SUM(CASE WHEN t.project_id <> a.project_id OR t.decision_id IS NOT a.decision_id THEN 1 ELSE 0 END) AS unmatched_rows,
  SUM(CASE WHEN t.project_id=a.project_id AND t.decision_id=a.decision_id AND t.policy_revision IS NOT a.r1_policy_revision THEN 1 ELSE 0 END) AS other_policy_rows,
  SUM(CASE WHEN t.project_id=a.project_id AND t.decision_id=a.decision_id AND t.state='reserved' THEN 1 ELSE 0 END) AS reserved_count,
  SUM(CASE WHEN t.project_id=a.project_id AND t.decision_id=a.decision_id AND t.state='uncertain' THEN 1 ELSE 0 END) AS uncertain_count,
  SUM(CASE WHEN t.project_id=a.project_id AND t.decision_id=a.decision_id AND t.state='running' AND trim(coalesce(t.exec_ref,''))<>'' AND t.started_at IS NOT NULL THEN 1 ELSE 0 END) AS running_count,
  SUM(CASE WHEN t.project_id=a.project_id AND t.decision_id=a.decision_id AND t.state='completed' AND t.origin='manual' AND trim(coalesce(t.proof_ref,''))<>'' AND t.finished_at IS NOT NULL THEN 1 ELSE 0 END) AS manual_completed,
  SUM(CASE WHEN t.project_id=a.project_id AND t.decision_id=a.decision_id AND t.state='completed' AND t.origin='scheduled' AND trim(coalesce(t.proof_ref,''))<>'' AND t.finished_at IS NOT NULL THEN 1 ELSE 0 END) AS scheduled_completed,
  SUM(CASE WHEN t.project_id=a.project_id AND t.decision_id=a.decision_id AND t.state='completed' AND t.origin='native_callback' AND trim(coalesce(t.proof_ref,''))<>'' AND t.finished_at IS NOT NULL THEN 1 ELSE 0 END) AS callback_completed
 FROM scope a JOIN h24_step_dispatch_v1 t ON t.request_key=a.request_key
 GROUP BY a.request_key
)
SELECT a.*,
 a.dispatch_evidence AS legacy_dispatch_evidence,
 CASE WHEN a.policy_mode='active' AND a.revision=a.latest_revision AND a.conflict=0 THEN 1 ELSE 0 END AS r1_current_request,
 COALESCE(s.unmatched_rows,0) AS r1_unmatched_rows,
 COALESCE(s.other_policy_rows,0) AS r1_other_policy_rows,
 COALESCE(s.reserved_count,0) AS r1_reserved,
 COALESCE(s.uncertain_count,0) AS r1_uncertain,
 COALESCE(s.running_count,0) AS r1_running,
 COALESCE(s.manual_completed,0) AS r1_manual_completed,
 COALESCE(s.scheduled_completed,0) AS r1_scheduled_completed,
 COALESCE(s.callback_completed,0) AS r1_callback_completed,
 COALESCE(s.manual_completed+s.scheduled_completed+s.callback_completed,0) AS r1_completed
FROM scope a LEFT JOIN stats s ON s.request_key=a.request_key;
