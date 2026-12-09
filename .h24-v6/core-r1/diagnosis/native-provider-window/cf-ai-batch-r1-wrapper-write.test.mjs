import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {makeBatchWrapperStartWriter} from './cf-ai-batch-r1-wrapper-write.mjs';
import {makeAiBatchProofCas} from './cf-ai-batch-r1-proof-d1.mjs';
const a=JSON.parse(readFileSync(new URL('./cf-ai-batch-r35-native-proof.json',import.meta.url)));
const original=a.submitRun,r=JSON.parse(a.terminal[0].value);
const expected={workflowId:a.isolation.submitWorkflowId,instanceId:'h24-r35-batch-20261209-01',graphVersion:original.versionId,release:a.isolation.release,step:original.steps[0].name};
const receiptTemplate={...r,recordedAtMs:a.terminal[0].at_ms};
const iso=x=>new Date(x).toISOString();
function fixture({why='workers_ai_batch_provider_entered',fence=3}={}){
 const sql=new DatabaseSync(':memory:');
 for(const f of ['r37-r1-fixture.sql','r1-projection-fixture.sql','cf-ai-batch-r1-proof-test.sql','cf-ai-batch-r1-adopt-test.sql','cf-ai-batch-r1-wrapper-write-test.sql'])
  sql.exec(readFileSync(new URL('./'+f,import.meta.url),'utf8'));
 const now=Date.now(),delta=now-2000-Date.parse(original.end),run=structuredClone(original);
 for(const k of ['queued','start','end'])run[k]=iso(Date.parse(run[k])+delta);
 for(const k of ['start','end']){run.steps[0][k]=iso(Date.parse(run.steps[0][k])+delta);run.steps[0].attempts[0][k]=run.steps[0][k];}
 const recordedAtMs=receiptTemplate.recordedAtMs+delta,openedMs=Date.parse(run.steps[0].start)+10,expiresMs=now+12000;
 const x={claimRef:'c1',projectId:'p1',stepId:'s1',policyRevision:2,fence:3,model:'@cf/test/model',requestId:r.requestId,externalRef:'test-external-ref',openedAt:openedMs,expiresAt:expiresMs};
 sql.exec("INSERT INTO h24_project_policy VALUES ('p1','active',2); INSERT INTO h24_v6_project_gate VALUES ('p1','isolated'); INSERT INTO h24_ready_step_v1 VALUES ('p1','s1',1,2,NULL,'candidate',NULL); INSERT INTO h24_handoff_request VALUES ('p1','r1','task',1,44,'decided','PROSEGUI',0);");
 sql.prepare("INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state,reason) VALUES ('p1','s1',1,'r1',44,2,'scheduled','fixture','c1','uncertain',?)").run(why);
 sql.prepare("INSERT INTO h24_ai_r1_batch_pin_test VALUES ('c1','p1','s1',1,2,'r1',44,?,'@cf/test/model')").run(fence);
 sql.prepare("INSERT INTO h24_ai_r1_batch_receipt_test VALUES ('c1','p1','s1',2,3,'@cf/test/model',?,?,?,?)").run(r.requestId,x.externalRef,openedMs,expiresMs);
 sql.prepare('INSERT INTO h24_ai_r1_batch_wrapper_pin_test VALUES (?,?,?,?,?,?,?)').run(x.claimRef,expected.workflowId,expected.instanceId,expected.graphVersion,expected.release,expected.step,recordedAtMs);
 const db={prepare(s){return {bind(...v){return {first:async()=>sql.prepare(s).get(...v)??null}}}}};
 return {sql,db,x,now,run,a:{scope:'TEST',expected,receipt:{...receiptTemplate,recordedAtMs},readback:{...expected,run}}};
}
test('conditionally records real wrapper chronology from an exact, pinned accepted receipt then adopts terminal through the existing CAS',async()=>{
 const x=fixture();const start=makeBatchWrapperStartWriter({scope:'TEST',db:x.db});
 const s=await start('c1',x.a);assert.equal(s.state,'started');
 assert.equal(s.startedAt,Math.floor(x.x.openedAt/1000));assert.equal(s.modelStartMs,null);
 assert.equal((await start('c1',x.a)).state,'duplicate');
 const proof={receipt:x.x,kind:'success',artifact:'proof-01',sha256:'528c9f4708e1e170c24df6ed1b607dacfe3a62e88240dd5407f02246ed348f94',eventAt:iso(x.now)};
 assert.equal(await makeAiBatchProofCas({scope:'TEST',db:x.db})(proof),'recorded');
 assert.equal(x.sql.prepare("SELECT signal FROM h24_ai_r1_signal_outbox_test").get().signal,'pending');
});
test('wrong fence or uncertain cause cannot adopt this start',async()=>{
 for(const z of [{why:'other_executor_uncertain'},{fence:4}]){
  const x=fixture(z);assert.equal((await makeBatchWrapperStartWriter({scope:'TEST',db:x.db})('c1',x.a)).state,'reconcile');
  assert.equal(x.sql.prepare("SELECT state FROM h24_step_dispatch_v1").get().state,'uncertain');
 }
});
test('event or queued receipt alone can never pin a start',async()=>{
 const x=fixture();x.a.readback.run=null;assert.equal((await makeBatchWrapperStartWriter({scope:'TEST',db:x.db})('c1',x.a)).state,'unverified');
 assert.throws(()=>makeBatchWrapperStartWriter({scope:'LIVE',db:x.db}));
});
