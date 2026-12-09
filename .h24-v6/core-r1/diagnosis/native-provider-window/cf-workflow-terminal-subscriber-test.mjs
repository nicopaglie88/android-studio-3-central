import { WorkflowEntrypoint } from 'cloudflare:workers';
const instanceId='h24-r1-subscriber-audit-20261209-01';
const nonce='r1-wf-terminal-20261209-v1';
const queue='h24-r1-subscriber-20261209-lab';
const essential=['h24_step_transition_guard_v1','h24_v6_claim_scope','h24_v6_claim_scope_immutable','h24_v6_quarantine_receipt'];
export class CheckR1 extends WorkflowEntrypoint {
 async run(e,step){
  let p=e.payload;if(typeof p==='string'&&p.length<180)p=JSON.parse(p);
  if(e.instanceId!==instanceId||!p||Object.keys(p).length!==1||p.nonce!==nonce)throw new Error('test_scope_closed');
  return step.do('audit native R1 claim safety inventory',{timeout:'15 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const q=await this.env.SOURCE_TEST.prepare("SELECT name FROM sqlite_master WHERE type='trigger' AND name IN (?,?,?,?) ORDER BY name").bind(...essential).all();
   const topology=q.results.map(r=>r.name);
   if(JSON.stringify(topology)!==JSON.stringify(essential))throw new Error('isolated_r1_guard_missing');
   return {nonce,topology,mutations:0};
  });
 }
}
async function receipt(env,m){
 const instance=await env.LAB_WF.get(instanceId);
 using listener=await instance.subscribe({filter:['workflow_completed','workflow_errored','workflow_terminated']});
 let timeout;
 try{
  const read=await Promise.race([listener.next(),new Promise((_,no)=>{timeout=setTimeout(()=>no(new Error('bounded_event_wait')),8000);})]);
  if(read.done||read.value?.type!=='workflow_completed')throw new Error('no_verified_terminal_event');
  const ev=read.value.output;
  const status=await instance.status();
  const api=status.output;
  const checks=x=>x?.nonce===nonce&&x.mutations===0&&JSON.stringify(x.topology)===JSON.stringify(essential);
  if(status.status!=='complete'||!checks(ev)||!checks(api))throw new Error('provider_readback_mismatch');
  const proof=JSON.stringify({nonce,topology:essential,mutations:0});
  const digest=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(proof))),x=>x.toString(16).padStart(2,'0')).join('');
  await env.EVIDENCE_TEST.prepare("INSERT INTO h24_wf_event_test_20261209_0240(instance_id,queue_msg,terminal_type,observed_at,output_sha256,proof) VALUES(?,?,?,unixepoch(),?,?) ON CONFLICT(instance_id) DO NOTHING")
    .bind(instanceId,m.id,read.value.type,digest,proof).run();
  const saved=await env.EVIDENCE_TEST.prepare("SELECT output_sha256 FROM h24_wf_event_test_20261209_0240 WHERE instance_id=?").bind(instanceId).first();
  if(saved?.output_sha256!==digest)throw new Error('immutable_receipt_conflict');
 }finally{if(timeout)clearTimeout(timeout);}
}
export default {async queue(batch,env){
 for(const m of batch.messages){
  if(batch.queue!==queue||m.body?.instanceId!==instanceId||m.body?.nonce!==nonce){m.ack();continue;}
  try{await receipt(env,m);m.ack();}catch(e){console.error(e.message);m.retry();}
 }
}};
