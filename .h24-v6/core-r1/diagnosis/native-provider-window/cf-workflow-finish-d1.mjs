import {normalizeWorkflowExecution} from './cf-workflow-normalize.mjs';
const utf8=new TextEncoder();
const hash=async s=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',utf8.encode(s))),x=>x.toString(16).padStart(2,'0')).join('');

// Catalog, provider read and artifact verifier are private ports. Do not select any of them from event JSON.
export function makeWorkflowFinishD1Ports({scope,db,catalog,readNative,verify}){
 if(scope!=='TEST'||typeof db?.prepare!=='function'||![catalog,readNative,verify].every(x=>typeof x==='function'))
  throw Error('workflow_finish_d1_test_only');
 const first=(q,...v)=>db.prepare(q).bind(...v).first();
 return {
  async read(id){
   const x=await first(`SELECT claim_ref,stage,watch_state,workflow_id,workflow_version,instance_id,nonce,recipe_sha,entered_at,return_before
      FROM h24_v6_workflow_intent_test WHERE claim_ref=? AND stage='submitted'`,id);
   if(!x)return null;
   const c=await catalog(x.recipe_sha);
   if(c?.recipeSha!==x.recipe_sha||c?.workflowId!==x.workflow_id||c?.versionId!==x.workflow_version||typeof c?.step!=='string')return null;
   return {claimRef:x.claim_ref,state:x.stage,watch:x.watch_state,recipeSha:x.recipe_sha,
    expected:{scope:'TEST',workflowId:x.workflow_id,instanceId:x.instance_id,versionId:x.workflow_version,step:c.step,nonce:x.nonce,
      source:'binding',receivedAtMs:x.entered_at*1000,returnUntilMs:x.return_before*1000}};
  },
  normalize:normalizeWorkflowExecution,readNative,verify,digest:hash,
  async close(a){
   const inserted=await first(`INSERT INTO h24_v6_workflow_proof_test(claim_ref,workflow_id,workflow_version,instance_id,nonce,recipe_sha,
     started_ms,finished_ms,terminal_ms,digest,proof_ref) VALUES(?,?,?,?,?,?,?,?,?,?,?)
     ON CONFLICT(claim_ref) DO NOTHING RETURNING claim_ref`,
     a.claimRef,a.workflowId,a.versionId,a.instanceId,a.nonce,a.recipeSha,a.startedMs,a.finishedMs,a.terminalMs,a.sha256,a.proofRef);
   const p=await first(`SELECT p.*,i.watch_state watch,s.state dispatch_state FROM h24_v6_workflow_proof_test p
     JOIN h24_v6_workflow_intent_test i USING(claim_ref) JOIN h24_step_dispatch_v1 s USING(claim_ref) WHERE p.claim_ref=?`,a.claimRef);
   if(!p||p.watch!=='acknowledged'||p.dispatch_state!=='completed')return {state:'reconcile'};
   if(p.workflow_id!==a.workflowId||p.workflow_version!==a.versionId||p.instance_id!==a.instanceId||p.nonce!==a.nonce||
      p.recipe_sha!==a.recipeSha||p.started_ms!==a.startedMs||p.finished_ms!==a.finishedMs||p.terminal_ms!==a.terminalMs||
      p.digest!==a.sha256||p.proof_ref!==a.proofRef)return {state:'conflict'};
   return {state:inserted?'verified':'duplicate',claimRef:p.claim_ref,instanceId:p.instance_id,sha256:p.digest,watch:p.watch};
  }
 };
}
