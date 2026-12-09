import { WorkflowEntrypoint } from 'cloudflare:workers';
const id='h24-r1-native-ledger-20261209-03';
const nonce='r1-persisted-receipt-audit-20261209-v1';
export class H24R1Audit extends WorkflowEntrypoint {
 async run(e,step) {
  let payload=e.payload;
  if(typeof payload==='string'&&payload.length<180){try{payload=JSON.parse(payload);}catch{payload=null;}}
  if(e.instanceId!==id||!payload||Object.keys(payload).length!==1||payload.nonce!==nonce) throw new Error('test_scope_closed');
  return await step.do('audit recovered proof and R1 isolation',{retries:{limit:0,delay:'1 second'},timeout:'15 seconds'},async()=>{
   const r=await this.env.TEST_DB.prepare("SELECT status,sha256,observed_at FROM h24_ai_return_lab_20261209 WHERE request_id=?")
    .bind('8fedc862-84a7-40fa-95b3-651a9a9d67e4').first();
   if(r?.status!=='recorded'||r.sha256!=='49c9b2d203e3ebddec05447cda1a03626ba7c2c5efdafd0c0483aa4ab028cb9d')throw new Error('missing_immutable_receipt');
   const schema=await this.env.TEST_DB.prepare("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('h24_step_dispatch_v1','h24_v6_ai_proof_test') ORDER BY name").all();
   const names=schema.results.map(x=>x.name);
   if(names.length!==1||names[0]!=='h24_step_dispatch_v1')throw new Error('unexpected_test_schema_boundary');
   return {job:nonce,receiptSha256:r.sha256,receiptedAt:r.observed_at,receiptStatus:r.status,r1DispatchPresent:true,candidateAiLedgerPresent:false,mutations:0};
  });
 }
}
