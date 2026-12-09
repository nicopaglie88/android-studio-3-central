import {WorkflowEntrypoint} from 'cloudflare:workers';
import {receiveAiBatchReturn} from './cf-ai-batch-r1-return.mjs';
import {compile,verify} from './asset-work.mjs';
import {productSHA, fileRows, facts, originGate} from './payload.mjs';
const request='EVOLUZIONE/EVO2-104-LIVE-ASSET-ISOLATION/3';
const model='@cf/meta/llama-4-scout-17b-16e-instruct';
const envelope={v:1,recipe:'asset-inventory',facts};
const textEncoder=new TextEncoder();
const hash=async b=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',textEncoder.encode(b))),x=>x.toString(16).padStart(2,'0')).join('');
const first=(d,s,...a)=>d.prepare(s).bind(...a).first();
const log=(d,s)=>d.prepare("INSERT OR IGNORE INTO unresolved VALUES (?,?)").bind(s,Date.now()).run();
async function readJSON(x){
 if(!(x instanceof Response))return x;
 if(!x.ok||!x.headers.get('content-type')?.toLowerCase().startsWith('application/json'))return null;
 const rd=x.body?.getReader(), out=new Uint8Array(16000);let n=0;if(!rd)return null;
 try{for(;;){const y=await rd.read();if(y.done)break;if(n+y.value.byteLength>out.length){await rd.cancel();return null;}out.set(y.value,n);n+=y.value.byteLength;}
 return JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(out.subarray(0,n)));}catch{return null;}finally{rd.releaseLock();}
}
async function config(e){
 if(!e.DB||!e.AI)return null;
 const g=await first(e.DB,'SELECT * FROM gate WHERE id=1 AND armed=1');
 const now=Date.now();
 return g?.request_key===request&&g.artifact_sha===productSHA&&g.release_id===e.VERSION?.id&&
  g.opened_after<=now&&now<g.deadline&&g.quota_checked_at<=now&&now-g.quota_checked_at<360000&&g.quota_headroom>1000?g:null;
}
export class EV3Stage extends WorkflowEntrypoint{
 async run(e,step){
  let p=e.payload;if(typeof p==='string'){try{p=JSON.parse(p);}catch{p=null;}}
  const g=await config(this.env);
  if(!g||e.instanceId!==g.instance_id||p?.nonce!==g.nonce||p?.productSHA!==productSHA||Object.keys(p).length!==2)
   throw Error('stage_gate_closed');
  return step.do('submit one bounded project review',{timeout:'55 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const fresh=await config(this.env), db=this.env.DB;
   if(!fresh||fresh.nonce!==g.nonce)throw Error('expired');
   const started=await first(db,'INSERT INTO effect(id,at_ms) SELECT 1,? FROM gate WHERE id=1 AND armed=1 AND nonce=? AND deadline>? ON CONFLICT(id) DO NOTHING RETURNING at_ms',Date.now(),g.nonce,Date.now());
   if(!started)throw Error('no_replay');
   const z=await readJSON(await this.env.AI.run(model,compile(envelope,g.nonce),{queueRequest:true}));
   const a=z?.result??z;
   if(!/^[A-Za-z0-9_-]{20,100}$/.test(a?.request_id??'')||!['queued','running'].includes(a.status)||(a.model!==undefined&&a.model!==model)){
    await log(db,'submission_needs_reconciliation');throw Error('submission_unattested');
   }
   const receipt=await first(db,'INSERT INTO receipt VALUES(1,?,?,?) ON CONFLICT(id) DO NOTHING RETURNING provider_ref',a.request_id,a.status,Date.now());
   if(receipt?.provider_ref!==a.request_id)throw Error('receipt_needs_reconciliation');
   return {id:e.instanceId,providerRef:a.request_id,sourceSha:g.source_sha,productSha:productSHA};
  });
 }
}
export default {fetch(){return new Response(null,{status:404});},async queue(batch,env){
 const g=await config(env); if(!g||g.queue_name!==batch.queue){batch.ackAll();return;}
 const db=env.DB;
 for(const msg of batch.messages){
  const event=msg.body;
  if(event?.metadata?.eventSubscriptionId!==g.subscription_id||event.metadata.accountId!==g.account_id||event.source?.modelName!==model||
   !['cf.workersAi.model.batch.succeeded','cf.workersAi.model.batch.failed'].includes(event.type)){msg.ack();continue;}
  const receipt=await first(db,'SELECT r.*,e.at_ms FROM receipt r JOIN effect e ON e.id=r.id WHERE r.id=1');
  if(!receipt){if(await first(db,'SELECT id FROM effect WHERE id=1'))msg.retry({delaySeconds:8});else msg.ack();continue;}
  const out=await receiveAiBatchReturn({scope:'TEST',event,queue:g.queue_name,queueName:batch.queue,now:Date.now(),
   account:g.account_id,subscription:g.subscription_id,receipt:{model,requestId:receipt.provider_ref,externalRef:g.nonce,claimRef:'ev3-stage-single',projectId:'EVOLUZIONE',stepId:'EVO2-104-LIVE-ASSET-ISOLATION',fence:1,policyRevision:5,openedAt:receipt.at_ms,expiresAt:g.deadline}},{
   lookup:async(q)=>readJSON(await env.AI.run(q.model,{request_id:q.request_id},{queueRequest:true})),
   verify:async(p)=>verify(envelope,p.artifact)!==null,
   commit:async(p)=>{
    const data={request,decision:g.decision_id,sourceSha:g.source_sha,candidateManifestSha:productSHA,originGate,
      files:fileRows,modelCheck:p.kind==='success'?verify(envelope,p.artifact):null};
    const s=JSON.stringify(data);const dup=await first(db,'SELECT provider_ref,kind,artifact_sha FROM terminal WHERE id=1');
    if(dup)return dup.provider_ref===receipt.provider_ref&&dup.kind===p.kind&&dup.artifact_sha===p.sha256?'duplicate':'conflict';
    const got=await first(db,'INSERT INTO terminal SELECT 1,?,?,?,?,?,?,? FROM gate WHERE id=1 AND armed=1 AND nonce=? AND deadline>? ON CONFLICT(id) DO NOTHING RETURNING provider_ref',receipt.provider_ref,p.eventAt,msg.id,p.kind,p.artifact,p.sha256,s,Date.now(),g.nonce,Date.now());
    return got?.provider_ref===receipt.provider_ref?'recorded':'conflict';
   }});
  if(out.state==='pending_readback'||out.state==='reconcile')msg.retry({delaySeconds:8});
  else {if(!['recorded_success','recorded_failure','ignored','duplicate'].includes(out.state))await log(db,out.state);msg.ack();}
 }
}};
