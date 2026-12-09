import { WorkflowEntrypoint } from 'cloudflare:workers';
import {projectBoundBatchStart} from './cf-ai-r1-bound-start-projection.mjs';
import {verifyTerminalAudit} from './cf-ai-r1-terminal-audit.mjs';
import {makeBatchWrapperStartWriter} from './cf-ai-batch-r1-wrapper-write.mjs';
import {receiveAiBatchReturn} from './cf-ai-batch-r1-return.mjs';
import {makeAiBatchProofCas} from './cf-ai-batch-r1-proof-d1.mjs';
const C=Object.freeze({"nm":"h24-r1-batch-terminal-20261209-lab","script":"h24-r1-batch-terminal-20261209-lab-worker","signal":"h24-r1-batch-terminal-20261209-lab-signal","submit":"h24-r1-batch-terminal-20261209-lab-submit","read":"h24-r1-batch-terminal-20261209-lab-read","seed":"r42-ai-terminal-audit-01","second":"r42-d1-audit-review-02","nonce":"${LAB_NONCE_REDACTED}","recipeSha":"802ead979407caebc783da8123f7412af79c3fffca57e58c1bb57747060dfc50","deadline":1796790234443,"model":"@cf/meta/llama-4-scout-17b-16e-instruct","cap":100,"claim":"r42-terminal-claim","nextClaim":"r42-reader-claim","proj":"h24-infrastructure-return-test","step":"provider-terminal-normalization","nextStep":"readback-terminal-proof","ext":"r42-terminal-audit-fixed","account":"92f83d4575de5265f658775965f07007","subscription":"462baaf419944939b3c644c39b6472b2"});
const prompt="Create a single compact JSON audit record from these real incident timestamps. A native provider accepted a batch request at 2026-12-09T04:03:55.468Z. Its terminal notification was emitted at 2026-12-09T04:04:09.415Z by the provider event source, not a local poll or wrapper stop. Return exactly JSON object keys acceptanceUtc, terminalEventUtc, terminalSource. Preserve both timestamps exactly, use the literal provider_event for terminalSource, and do not infer an inference start or recommend any action. No markdown or extra keys.";
const label='one terminal-audit batch-1';
const first=(d,q,...a)=>d.prepare(q).bind(...a).first();
const hash=async s=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(s))),x=>x.toString(16).padStart(2,'0')).join('');
const trace=(d,stage,v)=>d.prepare("INSERT INTO r42_trace(stage,value,at_ms) VALUES(?,?,CAST(unixepoch('now','subsec')*1000 AS INTEGER)) ON CONFLICT(stage) DO NOTHING").bind(stage,JSON.stringify(v)).run();
function payload(p){
 if(typeof p==='string'&&p.length<350)try{return JSON.parse(p);}catch{return null;}
 return p&&typeof p==='object'?p:null;
}
async function bindingJSON(r){
 if(!(r instanceof Response))return r;
 if(!r.ok||!r.headers.get('content-type')?.toLowerCase().startsWith('application/json'))return null;
 const rd=r.body?.getReader();if(!rd)return null;const arr=new Uint8Array(16000);let n=0;
 try{for(;;){const x=await rd.read();if(x.done)break;if(n+x.value.byteLength>arr.byteLength){await rd.cancel();return null;}arr.set(x.value,n);n+=x.value.byteLength;}
 return JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(arr.subarray(0,n)));
 }catch{return null;}finally{rd.releaseLock();}
}
const outer=x=>x?.result&&!x.responses&&!x.results?x.result:x;
const now=()=>Date.now();
async function verifiedConfig(env){
 const q=await first(env.TEST_DB,"SELECT * FROM r42_config WHERE id='R42' AND marker='isolated-only'");
 return q&&q.expires_ms===C.deadline&&q.configured_ms<=now()&&now()<q.expires_ms&&q.worker_release===env.CF_VERSION_METADATA?.id&&q.quota_neurons>=0&&q.quota_neurons<9600?q:null;
}
export class R42Submit extends WorkflowEntrypoint{
 async run(e,step){
  const cfg=await verifiedConfig(this.env),p=payload(e.payload);
  if(!cfg||e.instanceId!==C.seed||p?.nonce!==C.nonce||p.recipeSha!==C.recipeSha||Object.keys(p).length!==2)throw Error('test_submit_scope_closed');
  return step.do('one terminal-audit batch',{timeout:'55 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const db=this.env.TEST_DB;
   if(await hash(prompt)!==C.recipeSha)throw Error('terminal_recipe_hash_mismatch');
   const b=await first(db,`INSERT INTO r42_effect(claim_ref,opened_ms,release,cap)
    SELECT ?,CAST(unixepoch('now','subsec')*1000 AS INTEGER),worker_release,? FROM r42_config
    WHERE id='R42' AND worker_release=? AND unixepoch('now','subsec')*1000 < expires_ms
    AND quota_neurons<9600 ON CONFLICT(claim_ref) DO NOTHING RETURNING opened_ms`,C.claim,C.cap,cfg.worker_release);
   if(!b?.opened_ms)throw Error('batch_already_entered');
   const raw=await bindingJSON(await this.env.AI.run(C.model,{requests:[{external_reference:C.ext,messages:[{role:'user',content:prompt}],max_tokens:C.cap,stream:false,temperature:0}]},{queueRequest:true}));
   const x=outer(raw);
   if(!/^[a-zA-Z0-9_-]{20,100}$/.test(x?.request_id??'')||!['queued','running'].includes(x?.status)||(x.model!==undefined&&x.model!==C.model)){
    await trace(db,'submit_ambiguous',{valueType:typeof x,hasStatus:typeof x?.status==='string',hasRequestId:typeof x?.request_id==='string'});
    throw Error('provider_submission_needs_reconciliation');
   }
   const a=await first(db,"INSERT INTO r42_acceptance VALUES (?,?,CAST(unixepoch('now','subsec')*1000 AS INTEGER),?,?) ON CONFLICT(claim_ref) DO NOTHING RETURNING accepted_ms",C.claim,x.request_id,x.status,cfg.worker_release);
   if(!a?.accepted_ms)throw Error('receipt_needs_reconciliation');
   await trace(db,'batch_accepted',{requestId:x.request_id,acceptedAtMs:a.accepted_ms,status:x.status});
   return {requestId:x.request_id,workerReleaseId:cfg.worker_release,nonce:C.nonce,recipeSha:C.recipeSha,oneBatch:true,cap:C.cap};
  });
 }
}
export class R42Read extends WorkflowEntrypoint{
 async run(e,step){
  const cfg=await verifiedConfig(this.env),p=payload(e.payload);
  if(!cfg||e.instanceId!==C.second||p?.nonce!==C.nonce||!/^[a-f0-9]{64}$/.test(p.digest??'')||Object.keys(p).length!==2)throw Error('test_reader_scope_closed');
  return step.do('audit terminal proof from durable ledger',{timeout:'25 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const db=this.env.TEST_DB,workStart=Math.floor(now()/1000);
   const v=await first(db,`SELECT p.artifact,p.sha256,p.event_at,d.started_at,d.finished_at,d.exec_ref,a.status,a.request_id,
       n.native_event_ms,o.signal FROM h24_ai_r1_batch_proof_test p JOIN h24_step_dispatch_v1 d USING(claim_ref)
       JOIN r42_acceptance a USING(claim_ref) JOIN h24_ai_r1_signal_outbox_test o USING(claim_ref)
       JOIN r42_next_gate n ON n.predecessor_ref=p.claim_ref AND n.sha256=p.sha256
       WHERE p.claim_ref=? AND d.state='completed' AND p.kind='success' AND n.native_id=?`,C.claim,C.second);
   if(v?.sha256!==p.digest||v.signal!=='acknowledged'||!verifyTerminalAudit(v.artifact)||await hash(v.artifact)!==p.digest||
      v.exec_ref!=='workers-ai-batch:'+v.request_id||v.started_at>v.finished_at||Date.parse(v.event_at)!==v.native_event_ms)
      throw Error('independent_terminal_proof_invalid');
   const extracted=JSON.parse(v.artifact.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,''));
   const archivedEventLagMs=Date.parse(extracted.terminalEventUtc)-Date.parse(extracted.acceptanceUtc);
   if(archivedEventLagMs!==13947)throw Error('archived_terminal_lag_invalid');
   const result={archivedEventLagMs,predecessorDigest:v.sha256,wrapperStartOnly:v.started_at,modelStartMs:null,providerReceiptState:v.status,terminalNativeEventMs:v.native_event_ms,proved:true,workerReleaseId:cfg.worker_release};
   const raw=JSON.stringify(result),sha=await hash(raw);
   const x=await first(db,"INSERT INTO r42_reader_proof VALUES (?,?,?,?,?,?) ON CONFLICT(native_id) DO NOTHING RETURNING native_id",C.second,v.sha256,raw,sha,workStart,Math.floor(now()/1000));
   if(x?.native_id!==C.second)throw Error('reader_reconciliation_required');
   return {...result,productSha256:sha};
  });
 }
}
async function readWrapper(env){
 const statuses=['workflow_started','attempt_started','attempt_completed','attempt_errored','workflow_completed','workflow_errored','workflow_terminated'];
 const inst=await env.WRAP.get(C.seed);using stream=await inst.subscribe({filter:statuses});
 const seen=[]; let time;const end=now()+6500;
 try{while(seen.length<24){let pull;try{pull=await Promise.race([stream.next(),new Promise(resolve=>time=setTimeout(()=>resolve(null),Math.max(1,end-now())))]);
 }finally{if(time)clearTimeout(time);}
 if(!pull||pull.done||!pull.value)break;
 seen.push(pull.value);
 if(['workflow_completed','workflow_errored','workflow_terminated'].includes(pull.value.type))break;
 }}finally{if(time)clearTimeout(time);}
 return seen;
}
export default {async queue(batch,env){
 const cfg=await verifiedConfig(env);if(!cfg||batch.queue!==C.signal){batch.ackAll();return;}
 const db=env.TEST_DB,writer=makeBatchWrapperStartWriter({scope:'TEST',db}),commit=makeAiBatchProofCas({scope:'TEST',db});
 for(const msg of batch.messages){
  const ev=msg.body;
  if(ev?.metadata?.eventSubscriptionId!==C.subscription||ev.metadata.accountId!==C.account||ev.source?.modelName!==C.model||!['cf.workersAi.model.batch.succeeded','cf.workersAi.model.batch.failed'].includes(ev.type)){msg.ack();continue;}
  const r=await first(db,`SELECT p.*,a.status,a.accepted_ms,a.release FROM h24_ai_r1_batch_receipt_test p JOIN r42_acceptance a USING(claim_ref) WHERE p.claim_ref=?`,C.claim);
  if(!r){const opened=await first(db,"SELECT claim_ref FROM r42_effect WHERE claim_ref=?",C.claim);if(opened)msg.retry({delaySeconds:8});else msg.ack();continue;}
  if(![r.request_id,'req-'+r.request_id].includes(ev.payload?.requestId)){msg.ack();continue;}
  const receipt={claimRef:r.claim_ref,projectId:r.project_id,stepId:r.step_id,policyRevision:r.policy_revision,fence:r.fence,model:r.model,requestId:r.request_id,externalRef:r.external_ref,openedAt:r.opened_ms,expiresAt:r.expires_ms};
  const acceptance={requestId:r.request_id,workerRelease:r.release,status:r.status,recordedAtMs:r.accepted_ms};
  const expected={workflowId:cfg.workflow_id,instanceId:C.seed,graphVersion:cfg.graph_id,release:cfg.worker_release,step:label};
  let history;try{history=await readWrapper(env);}catch{await trace(db,'wrapper_read_retry',{kind:'binding_read'});msg.retry({delaySeconds:10});continue;}
  const p=projectBoundBatchStart({scope:'TEST',expected,nonce:C.nonce,recipeSha:C.recipeSha,openedAt:cfg.configured_ms,returnBefore:cfg.expires_ms},acceptance,history);
  if(p.state==='pending'){msg.retry({delaySeconds:10});continue;}
  if(p.state!=='observed'){await trace(db,'wrapper_unverified',{state:p.state,types:history.map(x=>x.type)});msg.ack();continue;}
  const w=await writer(C.claim,{scope:'TEST',expected,receipt:acceptance,readback:p.readback});
  if(!['started','duplicate'].includes(w.state)){await trace(db,'start_reconciliation_required',{state:w.state});msg.ack();continue;}
  await trace(db,'wrapper_start_verified',{nativeRef:w.nativeRef,start:w.startedAt,modelStartMs:null,events:history.map(x=>[x.type,x.eventId,x.timestamp])});
  const out=await receiveAiBatchReturn({scope:'TEST',event:ev,queue:C.signal,queueName:batch.queue,now:now(),account:C.account,subscription:C.subscription,receipt},{
   lookup:async(q)=>await bindingJSON(await env.AI.run(q.model,{request_id:q.request_id},{queueRequest:true})),
   verify:async p=>verifyTerminalAudit(p.artifact),commit
  });
  if(['pending_readback','reconcile'].includes(out.state)){msg.retry({delaySeconds:10});continue;}
  if(out.state!=='ignored')await trace(db,'batch_terminal_'+out.state,{requestId:r.request_id,nativeQueueMsg:msg.id,eventAt:ev.metadata.eventTimestamp});
  if(out.state==='recorded_success'||out.state==='duplicate'){
    const x=await first(db,`INSERT INTO r42_next_gate(native_id,predecessor_ref,sha256,native_event_ms)
     SELECT ?,p.claim_ref,p.sha256,CAST(ROUND(unixepoch(p.event_at,'subsec')*1000) AS INTEGER) FROM h24_ai_r1_batch_proof_test p
      JOIN h24_ai_r1_signal_pending_test o USING(claim_ref)
     WHERE p.claim_ref=? AND p.kind='success' AND EXISTS(SELECT 1 FROM r42_config WHERE expires_ms>unixepoch('now','subsec')*1000)
     ON CONFLICT(native_id) DO NOTHING RETURNING sha256`,C.second,C.claim);
    if(x?.sha256)try {
      const n=await env.NEXT.create({id:C.second,params:{nonce:C.nonce,digest:x.sha256}});
      if(n?.id!==C.second)throw Error('successor_identity_wrong');
      await trace(db,'successor_binding_accepted',{id:n.id,digest:x.sha256});
    }catch{await trace(db,'successor_binding_uncertain',{expectedId:C.second,digest:x.sha256});}
  }
  msg.ack();
 }
}};
