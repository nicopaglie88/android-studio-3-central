const shape=(x,isCurrent)=>x?{
 claimRef:x.claim_ref,state:x.stage,project:x.project_id,step:x.step_id,planRevision:x.plan_revision,
 policyRevision:x.policy_revision,source:x.source_ref,decision:x.decision_id,request:x.request_key,
 recipient:'cloudflare-workflow-eu',workflowId:x.workflow_id,version:x.workflow_version,instanceId:x.instance_id,
 nonce:x.nonce,recipeSha:x.recipe_sha,zeroCost:x.zero_cost===1||isCurrent,quotaVerified:isCurrent,expiresAt:x.expires_at
}:null;
// Only records or reads the single existing R1 claim; it cannot provision workflows or choose job arguments.
export function makeWorkflowD1Ports({scope,db,provider,clock=()=>Math.floor(Date.now()/1000)}){
 if(scope!=='TEST'||typeof db?.prepare!=='function'||typeof provider?.submit!=='function'||typeof provider?.lookup!=='function')
  throw Error('workflow_d1_ports_test_only');
 const first=(q,...v)=>db.prepare(q).bind(...v).first();
 const current=async id=>shape(await first('SELECT * FROM h24_v6_workflow_current_test WHERE claim_ref=?',id),true);
 return {
  now:clock,
  async read(id){
   const live=await current(id);if(live)return live;
   return shape(await first(`SELECT i.*,s.project_id,s.step_id,s.plan_revision,s.policy_revision,h.source_ref,h.request_key,h.decision_id,
    min(i.start_before,i.quota_until) AS expires_at
    FROM h24_v6_workflow_intent_test i JOIN h24_step_dispatch_v1 s USING(claim_ref)
    JOIN h24_handoff_request h ON h.request_key=s.request_key WHERE i.claim_ref=? AND i.stage IN ('entered','submitted')`,id),false);
  },
  current,
  async fence(a){
   const x=await first(`UPDATE h24_v6_workflow_intent_test SET stage='entered',entered_at=unixepoch()
    WHERE claim_ref=? AND stage='reserved' AND workflow_id=? AND workflow_version=? AND instance_id=? AND nonce=? AND recipe_sha=?
    AND EXISTS(SELECT 1 FROM h24_v6_workflow_current_test h WHERE h.claim_ref=? AND h.project_id=? AND h.step_id=? AND h.plan_revision=?
    AND h.policy_revision=? AND h.source_ref=? AND h.request_key=? AND h.decision_id=? AND h.expires_at=?)
    RETURNING claim_ref`,a.claimRef,a.workflowId,a.version,a.instanceId,a.nonce,a.recipeSha,
      a.claimRef,a.project,a.step,a.planRevision,a.policyRevision,a.source,a.request,a.decision,a.expiresAt);
   return x?{...a,state:'entered'}:null;
  },
  submit:input=>provider.submit(input),
  lookup:input=>provider.lookup(input),
  async receipt(a,n){
   const x=await first(`UPDATE h24_v6_workflow_intent_test SET stage='submitted',receipt_at=unixepoch(),provider_status=?,watch_state='pending'
   WHERE claim_ref=? AND stage='entered' AND workflow_id=? AND workflow_version=? AND instance_id=? AND nonce=? AND recipe_sha=?
   RETURNING claim_ref,workflow_id,workflow_version,instance_id,nonce,recipe_sha,watch_state`,
   n.status,a.claimRef,n.workflowId,n.version,n.instanceId,n.nonce,n.recipeSha);
   return x?{claimRef:x.claim_ref,instanceId:x.instance_id,workflowId:x.workflow_id,version:x.workflow_version,
       nonce:x.nonce,recipeSha:x.recipe_sha,watchPending:x.watch_state==='pending'}:null;
  }
 };
}
