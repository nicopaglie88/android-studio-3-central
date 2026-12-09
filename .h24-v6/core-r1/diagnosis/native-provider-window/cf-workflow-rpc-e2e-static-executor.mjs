import { WorkflowEntrypoint, WorkerEntrypoint } from 'cloudflare:workers';
const recipes=Object.freeze({"50df8217304b63f72e08dca6f6e33f6da4420b971273f186b0018bc2c04fea7f":"ledger-overlap","76c68f9aba8acc014d44b62211a07dbe87be366103cdcb27060dd060dbd9b61e":"guards-sha","e3fd6b9d4d6dd3adfce20ef0bdd5ce0d6452e4d466b2cb6dba20eb839dd8056e":"proof-isolation","106de3d0f8cc9828943aed65a569f383cf8da849a6a714c8e9de2268bf8f55ad":"nonterminal-writer-recovery"});
const bytes=new TextEncoder();
const hash=async s=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',bytes.encode(s))),x=>x.toString(16).padStart(2,'0')).join('');
export class H24R1AuditRecipe extends WorkflowEntrypoint {
 async run(e,step){
  let p=e.payload;if(typeof p==='string'&&p.length<300)p=JSON.parse(p);
  const recipe=recipes[p?.recipeSha];
  if(!recipe||Object.keys(p).length!==2||!/^[a-f0-9]{32}$/.test(p.nonce)||
     typeof e.instanceId!=='string'||!/^h24-e2e-[a-z0-9-]{1,60}$/.test(e.instanceId))
    throw new Error('test_recipe_scope_closed');
  return await step.do('run scoped recipe',{timeout:'15 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const attested=await this.env.SCOPE_TEST.prepare(`SELECT i.claim_ref FROM h24_v6_workflow_intent_test i
    JOIN h24_step_dispatch_v1 d USING(claim_ref) JOIN h24_project_policy q ON q.project_id=d.project_id AND q.policy_revision=d.policy_revision
    JOIN h24_supervision_routes r ON r.project_id=d.project_id AND r.policy_revision=d.policy_revision AND r.mode='active' AND r.enabled=1
    WHERE i.instance_id=? AND i.nonce=? AND i.recipe_sha=? AND i.stage IN ('entered','submitted')
      AND d.state='uncertain' AND d.reason='workflow_provider_entered' AND q.mode='active'
      AND r.exec_modes='isolated_cloud' AND i.zero_cost=1 AND i.return_before>unixepoch()`).bind(e.instanceId,p.nonce,p.recipeSha).first();
   if(!attested)throw new Error('test_r1_effect_boundary');
   let data;
   if(recipe==='ledger-overlap'){
    data=await this.env.SOURCE_TEST.prepare(`SELECT coalesce(sum(n),0) open_count,coalesce(sum(n>1),0) collision_count FROM
      (SELECT count(*) n FROM h24_step_dispatch_v1 WHERE state IN ('reserved','running','uncertain') GROUP BY project_id)`).first();
   }else if(recipe==='guards-sha'){
    const a=await this.env.SOURCE_TEST.prepare("SELECT name,sql FROM sqlite_master WHERE type='trigger' AND name IN ('h24_step_claim_guard_v1','h24_step_transition_guard_v1') ORDER BY name").all();
    if(a.results.length!==2)throw new Error('scope_guard_schema_mismatch');
    data={guards:2,definition_sha:await hash(a.results.map(x=>x.name+'\n'+x.sql).join('\n'))};
   }else if(recipe==='proof-isolation'){
    data=await this.env.SOURCE_TEST.prepare(`SELECT (SELECT count(*) FROM h24_ai_return_lab_20261209 WHERE status='recorded') archived_receipts,
     (SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('h24_v6_workflow_intent_test','h24_v6_workflow_proof_test')) candidate_tables`).first();
   }else if(recipe==='nonterminal-writer-recovery'){
    data=await this.env.HISTORICAL_TEST.prepare(`SELECT count(*) FILTER(WHERE state IN('leased','reconcile')) open_windows,
     count(*) FILTER(WHERE state='leased' AND lease_until<unixepoch()) expired_leases FROM h24_v6_test_broker_job_v2`).first();
   }else throw new Error('recipe_unknown');
   const workerReleaseId=this.env.CF_VERSION_METADATA?.id;
   if(!workerReleaseId)throw new Error('test_native_release_absent');
   return {workerReleaseId,nonce:p.nonce,recipeSha:p.recipeSha,recipe,data,mutations:0};
  });
 }
}

export class ReleaseAttestation extends WorkerEntrypoint {
 info(){const r=this.env.CF_VERSION_METADATA; if(!r?.id)throw new Error('test_native_release_absent'); return {id:r.id,scope:'h24-r32-closed-test'};}
}
