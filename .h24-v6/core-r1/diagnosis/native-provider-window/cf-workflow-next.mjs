// An authenticated result subscriber passes only claimRef. All successor input is the authoritative R1 projection.
export function makeWorkflowNext({scope,db,freshClaim}){
 if(scope!=='TEST'||typeof db?.prepare!=='function'||typeof freshClaim!=='function')throw Error('workflow_next_test_only');
 return async predecessor=>{
  if(typeof predecessor!=='string'||predecessor.length<1||predecessor.length>150||predecessor.trim()!==predecessor)return {state:'not_admitted'};
  const nonce=freshClaim();
  if(typeof nonce!=='string'||!/^[a-f0-9]{32}$/.test(nonce))return {state:'not_admitted'};
  const claim='wfs_'+nonce;
  try{
   const row=await db.prepare(`INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state)
    SELECT z.project_id,z.step_id,z.plan_revision,z.request_key,z.decision_id,z.policy_revision,'native_callback',z.predecessor_ref,?,'reserved'
    FROM h24_v6_workflow_next_test z JOIN h24_v6_workflow_proof_test o ON o.claim_ref=z.predecessor_ref AND o.signal='pending'
    WHERE z.predecessor_ref=? AND EXISTS(SELECT 1 FROM sqlite_master WHERE type='trigger' AND name='h24_v6_workflow_next_attach_test')
    ON CONFLICT(project_id,step_id,plan_revision) DO NOTHING RETURNING claim_ref`).bind(claim,predecessor).first();
   if(!row)return {state:'not_admitted'};
   const bound=await db.prepare(`SELECT i.claim_ref,o.signal FROM h24_v6_workflow_intent_test i
    JOIN h24_step_dispatch_v1 d USING(claim_ref) JOIN h24_v6_workflow_proof_test o ON o.claim_ref=d.cause_ref
    WHERE i.claim_ref=? AND o.claim_ref=?`).bind(claim,predecessor).first();
   return row.claim_ref===claim&&bound?.claim_ref===claim&&bound.signal==='acknowledged'?{state:'reserved',claimRef:claim}:{state:'reconcile'};
  }catch{return {state:'reconcile'};}
 };
}
