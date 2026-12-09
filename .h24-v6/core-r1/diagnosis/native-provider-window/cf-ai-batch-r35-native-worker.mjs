import { WorkflowEntrypoint } from 'cloudflare:workers';
import { receiveAiBatchReturn } from './cf-ai-batch-r1-return.mjs';
import { makeAiBatchProofCas } from './cf-ai-batch-r1-proof-d1.mjs';
const C=Object.freeze({"nm":"h24-r1-batch-cas-20261209-lab","relay":"h24-r1-batch-cas-20261209-lab-worker","nq":"h24-r1-batch-cas-20261209-lab-signal","start":"h24-r1-batch-cas-20261209-lab-start","next":"h24-r1-batch-cas-20261209-lab-check","nonce":"${LAB_NONCE_REDACTED}","seed":"h24-r35-batch-20261209-01","second":"h24-r35-reader-20261209-02","deadline":1796786492792,"model":"@cf/meta/llama-4-scout-17b-16e-instruct","cap":98,"account":"92f83d4575de5265f658775965f07007","subscription":"9e5966ee77a94193b746aa8c02dfdbbc","claimRef":"r35-batch-unique-01","projectId":"h24-test-infrastructure","stepId":"ai-cas-review","policyRevision":1,"fence":1,"externalRef":"h24-r35-cas-check-20261209"});
const expected=Object.freeze({lost:'RECONCILE',repeat:'DEDUPLICATE',foreign:'QUARANTINE',paused:'DO_NOT_START'});
const prompt='Classify four job-orchestrator observations. A lost provider acknowledgement must not cause another external submission. An authenticated byte-identical terminal result already committed should not open a second successor. A terminal result for a different immutable job reference cannot replace the original. A paused queue must not open a successor even if old work later finishes. Return exactly JSON object keys lost, repeat, foreign, paused; choose the corresponding label from DO_NOT_START, QUARANTINE, RECONCILE, DEDUPLICATE. No prose or extra keys.';
const sha=async s=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(s))),v=>v.toString(16).padStart(2,'0')).join('');
const allowed=async (env)=>Date.now()<C.deadline&&(await env.TEST_DB.prepare("SELECT v FROM r35_marker WHERE v='closed-test-only'").first())?.v==='closed-test-only';
const note=async (db,stage,value)=>db.prepare("INSERT INTO r35_trace(stage,value,at_ms) VALUES(?,?,CAST(unixepoch('now','subsec')*1000 AS INTEGER)) ON CONFLICT(stage) DO NOTHING").bind(stage,JSON.stringify(value)).run();
function checkArtifact(text){
 if(typeof text!=='string'||text.length>500)return false;
 try{const x=JSON.parse(text.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,''));return Object.keys(x).length===4&&Object.entries(expected).every(([k,v])=>Object.hasOwn(x,k)&&x[k]===v);}catch{return false;}
}
async function fromBinding(r){
 if(!(r instanceof Response))return r;
 if(!r.ok||!r.headers.get('content-type')?.toLowerCase().startsWith('application/json'))return null;
 const rd=r.body?.getReader();if(!rd)return null;
 const b=new Uint8Array(16000);let n=0;try{for(;;){let x=await rd.read();if(x.done)break;if(n+x.value.byteLength>b.byteLength){await rd.cancel();return null;}b.set(x.value,n);n+=x.value.byteLength;}
 return JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(b.subarray(0,n)));
 }catch{return null;}finally{rd.releaseLock();}
}
const data=r=>r?.result&&!r.responses?r.result:r;
function scrubEmptyTools(r){
 const x=data(r), res=x?.responses?.[0]?.result;
 if(res&&Array.isArray(res.tool_calls)&&res.tool_calls.length===0) delete res.tool_calls;
 const m=res?.choices?.[0]?.message;
 if(m&&Array.isArray(m.tool_calls)&&m.tool_calls.length===0) delete m.tool_calls;
 return r;
}
const saneJobId=s=>typeof s==='string'&&/^(?:req-)?[a-zA-Z0-9_-]{20,100}$/.test(s);
export class R35Submit extends WorkflowEntrypoint{
 async run(e,step){
  let params=e.payload;if(typeof params==='string'&&params.length<180)params=JSON.parse(params);
  if(e.instanceId!==C.seed||params?.nonce!==C.nonce||Object.keys(params).length!==1||!await allowed(this.env))throw Error('test_submit_scope_closed');
  return step.do('submit distinct batch once',{timeout:'55 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const db=this.env.TEST_DB,rel=this.env.CF_VERSION_METADATA?.id;if(typeof rel!=='string')throw Error('worker_release_absent');
   const b=await db.prepare("INSERT INTO r35_start_intent(k,opened_ms,expires_ms,cap,release) SELECT ?,CAST(unixepoch('now','subsec')*1000 AS INTEGER),?,?,? WHERE unixepoch('now','subsec')*1000<? ON CONFLICT(k) DO NOTHING RETURNING opened_ms")
    .bind(C.claimRef,C.deadline,C.cap,rel,C.deadline).first();
   if(!b?.opened_ms)throw Error('model_effect_already_entered');
   const rr=await fromBinding(await this.env.AI.run(C.model,{requests:[{external_reference:C.externalRef,messages:[{role:'user',content:prompt}],max_tokens:C.cap,stream:false,temperature:0}]},{queueRequest:true}));
   const x=data(rr);
   if(!saneJobId(x?.request_id)||!['queued','running'].includes(x?.status)||(x.model!==undefined&&x.model!==C.model)){
    await note(db,'binding_submit_ambiguous',{outerType:typeof x,hasStatus:typeof x?.status==='string',hasRequestId:typeof x?.request_id==='string'});
    throw Error('provider_submission_needs_reconciliation');
   }
   const result=await db.prepare("INSERT INTO h24_ai_r1_batch_receipt_test(claim_ref,project_id,step_id,policy_revision,fence,model,request_id,external_ref,opened_ms,expires_ms) VALUES(?,?,?,?,?,?,?,?,?,?) ON CONFLICT(claim_ref) DO NOTHING RETURNING request_id")
    .bind(C.claimRef,C.projectId,C.stepId,C.policyRevision,C.fence,C.model,x.request_id,C.externalRef,b.opened_ms,C.deadline).first();
   if(result?.request_id!==x.request_id)throw Error('provider_receipt_needs_reconciliation');
   await note(db,'accepted',{requestId:x.request_id,workerRelease:rel,status:x.status});
   return {requestId:x.request_id,release:rel,oneBatch:true,cap:C.cap};
  });
 }
}
export class R35Read extends WorkflowEntrypoint{
 async run(e,step){
  let p=e.payload;if(typeof p==='string'&&p.length<300)p=JSON.parse(p);
  if(e.instanceId!==C.second||p?.nonce!==C.nonce||!/^[a-f0-9]{64}$/.test(p.digest)||!await allowed(this.env))throw Error('test_reader_scope_closed');
  return step.do('independently attest ledger terminal bytes',{timeout:'25 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const db=this.env.TEST_DB;
   const q=await db.prepare(`SELECT t.native_event_ms,p.sha256,p.artifact,r.release
    FROM r35_next_gate t JOIN h24_ai_r1_batch_proof_test p ON p.claim_ref=t.claim_ref
      JOIN r35_start_intent r ON r.k=p.claim_ref
    WHERE t.native_id=? AND p.kind='success' AND t.sha256=p.sha256 AND p.sha256=?`).bind(C.second,p.digest).first();
   if(!q||await sha(q.artifact)!==p.digest||!checkArtifact(q.artifact))throw Error('ledger_proof_does_not_match');
   const state={sha256:p.digest,passed:true,eventMs:q.native_event_ms,release:this.env.CF_VERSION_METADATA?.id};
   await note(db,'independent_reader',state);
   return state;
  });
 }
}
export default {async queue(batch,env){
 if(batch.queue!==C.nq||!await allowed(env)){batch.ackAll();return;}
 const db=env.TEST_DB,commit=makeAiBatchProofCas({scope:'TEST',db});
 for(const msg of batch.messages){
  const ev=msg.body;
  if(ev?.metadata?.eventSubscriptionId!==C.subscription||ev.metadata.accountId!==C.account||ev.source?.modelName!==C.model){msg.ack();continue;}
  const r=await db.prepare('SELECT * FROM h24_ai_r1_batch_receipt_test WHERE claim_ref=?').bind(C.claimRef).first();
  if(!r){const entered=await db.prepare('SELECT k FROM r35_start_intent WHERE k=?').bind(C.claimRef).first();if(entered){msg.retry({delaySeconds:8});}else msg.ack();continue;}
  const receipt={claimRef:r.claim_ref,projectId:r.project_id,stepId:r.step_id,policyRevision:r.policy_revision,fence:r.fence,model:r.model,requestId:r.request_id,externalRef:r.external_ref,openedAt:r.opened_ms,expiresAt:r.expires_ms};
  const out=await receiveAiBatchReturn({scope:'TEST',event:ev,queue:C.nq,queueName:batch.queue,now:Date.now(),account:C.account,subscription:C.subscription,receipt},{
   lookup:async(q)=>scrubEmptyTools(await fromBinding(await env.AI.run(q.model,{request_id:q.request_id},{queueRequest:true}))),
   verify:async p=>checkArtifact(p.artifact),commit
  });
  if(out.state==='pending_readback'||out.state==='reconcile'){msg.retry({delaySeconds:10});continue;}
  if(out.state!=='ignored')await note(db,'batch_terminal_'+out.state,{requestId:r.request_id,eventId:msg.id,eventAt:ev.metadata.eventTimestamp,kind:ev.type});
  if(out.state==='recorded_success'||out.state==='duplicate'){
   const t=Date.parse(ev.metadata.eventTimestamp);
   const p=await db.prepare(`INSERT INTO r35_next_gate(native_id,claim_ref,sha256,native_event_ms)
     SELECT ?,p.claim_ref,p.sha256,? FROM h24_ai_r1_batch_proof_test p
      JOIN h24_ai_r1_batch_receipt_test b USING(claim_ref)
     WHERE p.claim_ref=? AND p.kind='success' AND b.request_id=? AND unixepoch('now','subsec')*1000<b.expires_ms
     ON CONFLICT(native_id) DO NOTHING RETURNING sha256`).bind(C.second,t,C.claimRef,r.request_id).first();
   if(p?.sha256){
    try{
     const inst=await env.NEXT.create({id:C.second,params:{nonce:C.nonce,digest:p.sha256}});
     if(inst?.id!==C.second)throw Error('unexpected_native_id');
     await note(db,'reader_received',{nativeId:inst.id,sha256:p.sha256});
    }catch{await note(db,'reader_submit_uncertain',{expectedId:C.second,sha256:p.sha256});}
   }
  }
  msg.ack();
 }
}};
