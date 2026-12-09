import { WorkflowEntrypoint, WorkerEntrypoint } from 'cloudflare:workers';
const recipe={"recipe":"release-gate-review","model":"@cf/meta/llama-3.3-70b-instruct-fp8-fast","cap":280,"prompt":"Perform a concrete independent release-readiness review for a software job orchestrator. Verified facts: in an isolated cloud chain four read-only deterministic jobs finished with three automatic successor handoffs and no duplicates. The production queue has no currently eligible jobs because candidate revisions are stale. A previous app build has unresolved acceptance gates. Permanent host restart and delivery from production sources have not been proven. Recommend one next action and one concrete verification; do not claim readiness based on the lab. Return one JSON object with fields decision (one of KEEP_DISARMED or PROMOTE), priority (one of RECONCILE_CURRENT_REVISION or REPLAY_OLD_WORK), and check (one concrete sentence that can be acted on). No markdown, no side effects, do not request credentials.","hash":"9d392c12c992ff7444af1f9b82ab8759926fb6334a85ccb5dc09852c023de74e"};
export class H24R1AuditRecipe extends WorkflowEntrypoint{
 async run(e,step){
  let p=e.payload;if(typeof p==='string'&&p.length<300)p=JSON.parse(p);
  if(e.instanceId!=='h24-e2e-r33-1'||p?.recipeSha!==recipe.hash||Object.keys(p).length!==2||!/^[a-f0-9]{32}$/.test(p.nonce))throw Error('test_ai_scope_closed');
  return await step.do('run scoped recipe',{timeout:'55 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const gated=await this.env.SCOPE_TEST.prepare(`INSERT INTO h24_ai_r33_budget(claim_ref,cap_tokens)
    SELECT i.claim_ref,? FROM h24_v6_workflow_intent_test i JOIN h24_step_dispatch_v1 d USING(claim_ref)
    JOIN h24_project_policy q ON q.project_id=d.project_id AND q.policy_revision=d.policy_revision AND q.mode='active'
    JOIN h24_supervision_routes r ON r.project_id=d.project_id AND r.policy_revision=d.policy_revision AND r.mode='active' AND r.enabled=1
    WHERE i.instance_id=? AND i.nonce=? AND i.recipe_sha=? AND i.stage IN ('entered','submitted')
     AND d.state='uncertain' AND d.reason='workflow_provider_entered' AND r.exec_modes='isolated_cloud'
     AND i.zero_cost=1 AND i.return_before>unixepoch() AND i.quota_until>unixepoch() AND i.quota_ref='workers-free-r33-280-tokens'
    ON CONFLICT(claim_ref) DO NOTHING RETURNING claim_ref`).bind(recipe.cap,e.instanceId,p.nonce,p.recipeSha).first();
   if(!gated?.claim_ref)throw Error('test_ai_effect_barrier');
   const workerReleaseId=this.env.CF_VERSION_METADATA?.id;if(!workerReleaseId)throw Error('test_native_release_absent');
   const v=await this.env.AI.run(recipe.model,{messages:[{role:'user',content:recipe.prompt}],max_tokens:recipe.cap,temperature:0.1});
   const content=v?.response??v?.choices?.[0]?.message?.content;
   if(typeof content!=='string'||content.length>2048)throw Error('test_model_no_bounded_response');
   let review=null;try{review=JSON.parse(content.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,''));}catch{}
   const usage=v?.usage&&Object.fromEntries(['prompt_tokens','completion_tokens','total_tokens'].filter(k=>Number.isSafeInteger(v.usage[k])).map(k=>[k,v.usage[k]]));
   return {workerReleaseId,nonce:p.nonce,recipeSha:p.recipeSha,recipe:recipe.recipe,model:recipe.model,modelCalls:1,maxTokens:recipe.cap,review,usage:usage??null,mutations:0};
  });
 }
}
export class ReleaseAttestation extends WorkerEntrypoint{
 info(){const r=this.env.CF_VERSION_METADATA;if(!r?.id)throw Error('test_native_release_absent');return {id:r.id,scope:'h24-r33-closed-test'};}
}
