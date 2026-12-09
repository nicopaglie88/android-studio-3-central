import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {makeAiBatchProofCas} from './cf-ai-batch-r1-proof-d1.mjs';
const schema=['r37-r1-fixture.sql','r1-projection-fixture.sql','cf-ai-batch-r1-proof-test.sql','cf-ai-batch-r1-adopt-test.sql'];
const receipt={claimRef:'c1',projectId:'p1',stepId:'s1',policyRevision:2,fence:3,model:'@cf/test/model',requestId:'uuid-000000000000000000001',externalRef:'test-external-ref'};
const artifact='proof-01';
const digest='528c9f4708e1e170c24df6ed1b607dacfe3a62e88240dd5407f02246ed348f94';
function fixture({mode='active',fence=3,supersede=false,validWindow=true,noStart=false,wrongRef=false}={}){
 const sql=new DatabaseSync(':memory:');for(const file of schema)sql.exec(readFileSync(new URL('./'+file,import.meta.url),'utf8'));
 const now=Date.now(),x={...receipt,openedAt:now-6000,expiresAt:validWindow?now+12000:now-1000};
 sql.prepare("INSERT INTO h24_project_policy VALUES ('p1',?,2)").run(mode);
 sql.exec("INSERT INTO h24_v6_project_gate VALUES ('p1','isolated'); INSERT INTO h24_ready_step_v1 VALUES ('p1','s1',1,2,NULL,'candidate',NULL); INSERT INTO h24_handoff_request VALUES ('p1','r1','task',1,44,'decided','PROSEGUI',0);");
 if(supersede)sql.exec("INSERT INTO h24_handoff_request VALUES ('p1','r2','task',2,45,'pending',NULL,0); INSERT INTO h24_ready_step_v1 VALUES ('p1','s1',2,2,NULL,'candidate',NULL);");
 sql.prepare("INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state,started_at,exec_ref,reason) VALUES ('p1','s1',1,'r1',44,2,'scheduled','fixture','c1',?,?,?,?)")
 .run(noStart?'uncertain':'running',noStart?null:Math.floor((now-1000)/1000),noStart?null:wrongRef?'workers-ai-batch:unexpected':'workers-ai-batch:'+x.requestId,noStart?'fixture_uncertain':null);
 sql.prepare("INSERT INTO h24_ai_r1_batch_pin_test VALUES ('c1','p1','s1',1,2,'r1',44,?,'@cf/test/model')").run(fence);
 sql.prepare("INSERT INTO h24_ai_r1_batch_receipt_test VALUES ('c1','p1','s1',2,3,'@cf/test/model',?,?,?,?)").run(x.requestId,x.externalRef,x.openedAt,x.expiresAt);
 const db={prepare(s){return {bind(...v){return {first:async()=>sql.prepare(s).get(...v)??null}}}}};
 return {sql,db,proof:{receipt:x,kind:'success',artifact,sha256:digest,eventAt:new Date(now).toISOString()}};
}
const count=(db,t)=>db.prepare('SELECT count(*) n FROM '+t).get().n;
test('accepted proof closes R1 and writes durable outbox in one transaction',async()=>{
 const x=fixture();assert.equal(await makeAiBatchProofCas({scope:'TEST',db:x.db})(x.proof),'recorded');
 const step=x.sql.prepare("SELECT * FROM h24_step_dispatch_v1 WHERE claim_ref='c1'").get();
 assert.equal(step.state,'completed');assert.ok(step.started_at>0);assert.equal(step.exec_ref,'workers-ai-batch:'+receipt.requestId);
 assert.equal(step.proof_ref,'ai-batch-test:'+receipt.requestId+'/'+digest);
 assert.equal(x.sql.prepare("SELECT state FROM h24_ready_step_v1 WHERE plan_revision=1").get().state,'verified');
 // Simulate process loss immediately after commit: a newly initialized reader sees the pending signal.
 const o=x.sql.prepare("SELECT claim_ref,kind,signal FROM h24_ai_r1_signal_outbox_test").get();
 assert.equal(o?.claim_ref,'c1');assert.equal(o?.signal,'pending');
 assert.equal(await makeAiBatchProofCas({scope:'TEST',db:x.db})(x.proof),'duplicate');
 assert.equal(count(x.sql,'h24_ai_r1_signal_outbox_test'),1);
});
test('pause and newer decision admit historical completion only',async()=>{
 for(const a of [{mode:'paused'},{supersede:true}]){
  const x=fixture(a);await makeAiBatchProofCas({scope:'TEST',db:x.db})(x.proof);
  assert.equal(x.sql.prepare('SELECT state FROM h24_step_dispatch_v1').get().state,'completed');
  assert.equal(count(x.sql,'h24_ai_r1_signal_outbox_test'),0);
 }
});
test('wrong fence rolls back both proof and signal; expired event is not adopted',async()=>{
 const x=fixture({fence:4});
 await assert.rejects(makeAiBatchProofCas({scope:'TEST',db:x.db})(x.proof),/H24_UNPROVEN_BATCH_CLOSE/);
 assert.equal(x.sql.prepare('SELECT state FROM h24_step_dispatch_v1').get().state,'running');
 assert.equal(count(x.sql,'h24_ai_r1_batch_proof_test'),0);
 assert.equal(count(x.sql,'h24_ai_r1_signal_outbox_test'),0);
 const y=fixture({validWindow:false});
 assert.equal(await makeAiBatchProofCas({scope:'TEST',db:y.db})(y.proof),'stale');
 assert.equal(count(y.sql,'h24_ai_r1_signal_outbox_test'),0);
});
test('authentic terminal failure is recorded as failed, never verified and never signals',async()=>{
 const x=fixture();
 assert.equal(await makeAiBatchProofCas({scope:'TEST',db:x.db})({...x.proof,kind:'failure',artifact:null,sha256:null}),'recorded');
 assert.equal(x.sql.prepare('SELECT state FROM h24_step_dispatch_v1').get().state,'failed');
 assert.equal(count(x.sql,'h24_ai_r1_signal_outbox_test'),0);
});

test('native start must exist and point to this receipt; never invent it from a terminal event',async()=>{
 for(const a of [{noStart:true},{wrongRef:true}]){
  const k=fixture(a);
  await assert.rejects(makeAiBatchProofCas({scope:'TEST',db:k.db})(k.proof),/H24_UNPROVEN_BATCH_CLOSE/);
  assert.equal(count(k.sql,'h24_ai_r1_batch_proof_test'),0);
 }
});
test('policy stop after close suppresses recovery view without losing the durable signal',async()=>{
 const x=fixture();await makeAiBatchProofCas({scope:'TEST',db:x.db})(x.proof);
 assert.equal(count(x.sql,'h24_ai_r1_signal_pending_test'),1);
 x.sql.exec("UPDATE h24_project_policy SET mode='paused' WHERE project_id='p1'");
 assert.equal(count(x.sql,'h24_ai_r1_signal_pending_test'),0);
 assert.equal(count(x.sql,'h24_ai_r1_signal_outbox_test'),1);
});
