const enterSql=`INSERT INTO h24_v6_codex_entry_candidate(claim_ref,nonce,base_sha,environment,branch,entered_at,expires_at)
SELECT s.claim_ref,?,?,?,?,unixepoch(),min(unixepoch()+30,r.budget_valid_until,?) FROM h24_step_dispatch_v1 s
JOIN h24_project_policy p ON p.project_id=s.project_id AND p.mode='active' AND p.policy_revision=s.policy_revision
JOIN h24_v6_project_gate g ON g.project_id=s.project_id AND g.mode='isolated'
JOIN h24_v6_runtime r ON r.id=1 AND r.armed=1 AND r.zero_spend=1 AND r.budget_valid_until>unixepoch()
JOIN h24_ready_step_v1 q ON q.project_id=s.project_id AND q.step_id=s.step_id AND q.plan_revision=s.plan_revision AND q.policy_revision=s.policy_revision AND q.state='candidate'
JOIN h24_supervision_routes z ON z.project_id=q.project_id AND z.policy_revision=q.policy_revision AND z.onboarding_revision=q.onboarding_revision
 AND z.enabled=1 AND z.read_handoff=1 AND z.write_decision=1 AND z.exec_modes='isolated_cloud' AND z.source_ref=q.source_ref AND z.mandate_ref=q.mandate_ref AND z.spec_ref=q.spec_ref
JOIN h24_handoff_request h ON h.request_key=s.request_key AND h.decision_id=s.decision_id AND h.project_id=q.project_id AND h.task=q.step_id AND h.revision=q.plan_revision
 AND h.source_ref=q.source_ref AND h.status='decided' AND h.outcome='PROSEGUI' AND h.conflict=0
WHERE s.claim_ref=? AND s.project_id=? AND s.step_id=? AND s.plan_revision=? AND s.policy_revision=? AND s.state='reserved' AND unixepoch()<?
 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request a WHERE a.project_id=h.project_id AND a.task=h.task AND a.revision>h.revision)
 AND NOT EXISTS(SELECT 1 FROM h24_ready_step_v1 a WHERE a.project_id=q.project_id AND a.step_id=q.step_id AND a.plan_revision>q.plan_revision)
ON CONFLICT(claim_ref) DO NOTHING RETURNING nonce,expires_at`;

export function makeTestEntry({db,scope}){
 if(scope!=='TEST'||typeof db?.prepare!=='function')throw Error('codex_entry_test_only');
 const bind=(s,...p)=>db.prepare(s).bind(...p);
 return {
  async enter(c,g){
   const ttl=Math.min(g.deadline-g.now,30);
   if(!Number.isSafeInteger(ttl)||ttl<1||typeof c.claimRef!=='string'||!c.claimRef)return null;
   const r=await bind(enterSql,c.nonce,c.base,c.environment,c.branch,g.deadline,c.claimRef,c.project,c.task,c.revision,c.policyRevision,g.deadline).first();
   if(r?.nonce!==c.nonce)return null;
   return {entered:true,nonce:r.nonce,expiresAt:r.expires_at};
  },
  async recordReceipt(c,native){
   if(!/^task_[A-Za-z0-9_-]{16,96}$/.test(native?.id??'')||native.url!=='https://chatgpt.com/codex/tasks/'+native.id)return false;
   const x=await bind(`INSERT INTO h24_v6_codex_receipt_candidate(claim_ref,nonce,native_id,base_sha,entered_at,recorded_at)
    SELECT e.claim_ref,e.nonce,?,e.base_sha,e.entered_at,unixepoch() FROM h24_v6_codex_entry_candidate e
    JOIN h24_step_dispatch_v1 s USING(claim_ref) WHERE e.claim_ref=? AND e.nonce=? AND e.base_sha=? AND s.state IN ('uncertain','running')
    ON CONFLICT(claim_ref) DO NOTHING RETURNING native_id`,native.id,c.claimRef,c.nonce,c.base).first();
   if(x?.native_id===native.id)return true;
   const old=await bind('SELECT native_id FROM h24_v6_codex_receipt_candidate WHERE claim_ref=? AND nonce=? AND base_sha=?',c.claimRef,c.nonce,c.base).first();
   return old?.native_id===native.id;
  }
 };
}
