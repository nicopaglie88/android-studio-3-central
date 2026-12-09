import {makePrivateWorkflowRelay} from './cf-workflow-rpc-wiring.mjs';
const cfg=Object.freeze({"scope":"TEST","enabled":true,"safetyMarker":"h24-e2e-r32-marker","queue":"h24-r1-e2e-r32-relay","workflowName":"h24-r1-e2e-r32-exec","workerScript":"h24-r1-e2e-r32-exec","workflowId":"4da96866-dfca-4227-bd95-c497285229d8","version":"cfe3e270-c53e-4b5b-b536-6a69c290258b","workerReleaseId":"112c2b16-f9df-410b-8476-c8f91bacc36a"});
const facts=Object.freeze({"ledger-overlap":{"open_count":0,"collision_count":0},"guards-sha":{"guards":2,"definition_sha":"6c6ec2a5aeda73d3354d93503efee62db78d3027ed3777c466387eb680fc56fe"},"proof-isolation":{"archived_receipts":1,"candidate_tables":0},"nonterminal-writer-recovery":{"open_windows":0,"expired_leases":0}});
const recipes=Object.freeze({"50df8217304b63f72e08dca6f6e33f6da4420b971273f186b0018bc2c04fea7f":"ledger-overlap","76c68f9aba8acc014d44b62211a07dbe87be366103cdcb27060dd060dbd9b61e":"guards-sha","e3fd6b9d4d6dd3adfce20ef0bdd5ce0d6452e4d466b2cb6dba20eb839dd8056e":"proof-isolation","106de3d0f8cc9828943aed65a569f383cf8da849a6a714c8e9de2268bf8f55ad":"nonterminal-writer-recovery"});
const expected=key=>recipes[key]?{recipeSha:key,workflowId:cfg.workflowId,versionId:cfg.version,step:'run scoped recipe-1'}:null;
const canonical=x=>x&&typeof x==='object'&&!Array.isArray(x)?JSON.stringify(Object.entries(x).sort(([a],[b])=>a.localeCompare(b))):null;
export default {async queue(batch,env){
 const relay=makePrivateWorkflowRelay({cfg,env,catalog:expected,async verify(p){
  const key=recipes[p.recipeSha];let raw;
  try{raw=JSON.parse(p.artifactJson);}catch{return {ok:false};}
  if(!key||raw.recipe!==key||raw.recipeSha!==p.recipeSha||raw.nonce!==p.nonce||raw.mutations!==0||raw.workerReleaseId!==cfg.workerReleaseId||canonical(raw.data)!==canonical(facts[key]))return {ok:false};
  await env.TEST_DB.prepare("INSERT INTO h24_e2e_r32_artifact(digest,claim_ref,body) VALUES(?,?,?) ON CONFLICT(claim_ref) DO NOTHING")
    .bind(p.sha256,p.claimRef,p.artifactJson).run();
  const x=await env.TEST_DB.prepare("SELECT digest,body FROM h24_e2e_r32_artifact WHERE claim_ref=?").bind(p.claimRef).first();
  return x?.digest===p.sha256&&x.body===p.artifactJson?{ok:true,ref:'test-d1://h24-e2e-r32/'+p.sha256,sha256:p.sha256}:{ok:false};
 }});
 await relay.queue(batch);
}};
