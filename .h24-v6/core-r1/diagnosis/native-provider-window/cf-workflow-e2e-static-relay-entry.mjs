import {makePrivateWorkflowRelay} from './cf-workflow-private-wiring.mjs';
const cfg=Object.freeze({"scope":"TEST","enabled":true,"safetyMarker":"h24-e2e-r31-marker","queue":"h24-r1-e2e-r31-relay","accountId":"92f83d4575de5265f658775965f07007","workflowName":"h24-r1-e2e-r31-exec","workerScript":"h24-r1-e2e-r31-exec","workflowId":"7718cf6d-dabe-4b3e-ae1c-7e06e646aed5","version":"ffa8b9d8-166f-4e33-a779-7a8b188a7afc","workerReleaseId":"030715ea-ec03-4e3f-88be-616b16aadaa7"});
const facts=Object.freeze({"ledger-overlap":{"open_count":0,"collision_count":0},"guards-sha":{"guards":2,"definition_sha":"6c6ec2a5aeda73d3354d93503efee62db78d3027ed3777c466387eb680fc56fe"},"proof-isolation":{"archived_receipts":1,"candidate_tables":0},"nonterminal-writer-recovery":{"open_windows":0,"expired_leases":0}});
const recipes=Object.freeze({"50df8217304b63f72e08dca6f6e33f6da4420b971273f186b0018bc2c04fea7f":"ledger-overlap","76c68f9aba8acc014d44b62211a07dbe87be366103cdcb27060dd060dbd9b61e":"guards-sha","e3fd6b9d4d6dd3adfce20ef0bdd5ce0d6452e4d466b2cb6dba20eb839dd8056e":"proof-isolation","106de3d0f8cc9828943aed65a569f383cf8da849a6a714c8e9de2268bf8f55ad":"nonterminal-writer-recovery"});
const expected=key=>recipes[key]?{recipeSha:key,workflowId:cfg.workflowId,versionId:cfg.version,step:'run scoped recipe-1'}:null;
const canonical=x=>x&&typeof x==='object'&&!Array.isArray(x)?JSON.stringify(Object.entries(x).sort(([a],[b])=>a.localeCompare(b))):null;
export default {async queue(batch,env){
 if(!env.WORKFLOW_METADATA_READ)throw new Error('test relay disarmed: private metadata secret absent');
 const relay=makePrivateWorkflowRelay({cfg,env,catalog:expected,async verify(p){
  const key=recipes[p.recipeSha];let raw;
  try{raw=JSON.parse(p.artifactJson);}catch{return {ok:false};}
  if(!key||raw.recipe!==key||raw.recipeSha!==p.recipeSha||raw.nonce!==p.nonce||raw.mutations!==0||canonical(raw.data)!==canonical(facts[key]))return {ok:false};
  await env.TEST_DB.prepare("INSERT INTO h24_e2e_r31_artifact(digest,claim_ref,body) VALUES(?,?,?) ON CONFLICT(claim_ref) DO NOTHING")
    .bind(p.sha256,p.claimRef,p.artifactJson).run();
  const x=await env.TEST_DB.prepare("SELECT digest,body FROM h24_e2e_r31_artifact WHERE claim_ref=?").bind(p.claimRef).first();
  return x?.digest===p.sha256&&x.body===p.artifactJson?{ok:true,ref:'test-d1://h24-e2e-r31/'+p.sha256,sha256:p.sha256}:{ok:false};
 }});
 await relay.queue(batch);
}};
