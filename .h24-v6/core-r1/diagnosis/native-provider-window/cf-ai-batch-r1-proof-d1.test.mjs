import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {receiveAiBatchReturn} from './cf-ai-batch-r1-return.mjs';
import {makeAiBatchProofCas} from './cf-ai-batch-r1-proof-d1.mjs';
const schema=()=>readFileSync(new URL('./cf-ai-batch-r1-proof-test.sql',import.meta.url),'utf8');
const fixture=()=>{const sql=new DatabaseSync(':memory:');sql.exec(schema());
 const d1={prepare(s){return {bind(...values){return {first:async()=>sql.prepare(s).get(...values)??null};}};}};
 const t=Date.now();
 const r={projectId:'p',stepId:'s',policyRevision:2,fence:3,claimRef:'c',model:'@cf/t/m',requestId:'reqTest',externalRef:'itemTest',openedAt:t-1000,expiresAt:t+10000};
 sql.prepare('INSERT INTO h24_ai_r1_batch_receipt_test(claim_ref,project_id,step_id,policy_revision,fence,model,request_id,external_ref,opened_ms,expires_ms) VALUES(?,?,?,?,?,?,?,?,?,?)')
 .run(r.claimRef,r.projectId,r.stepId,r.policyRevision,r.fence,r.model,r.requestId,r.externalRef,r.openedAt,r.expiresAt);
 const p={receipt:r,kind:'success',artifact:'documented check',sha256:'f2e2e559a9d7ccc55ee2d2eafcd8db760352d34fa6af9a6909d21b86f43aa0e2',eventAt:new Date(t).toISOString()};
 return {commit:makeAiBatchProofCas({scope:'TEST',db:d1}),p,sql,d1};
};
test('first immutable proof, duplicate converges; discrepant proof conflicts',async()=>{
 const {commit,p,sql}=fixture();
 assert.equal(await commit(p),'recorded');assert.equal(await commit(p),'duplicate');
 assert.equal(await commit({...p,artifact:'different',sha256:'9d6f965ac832e40a5df6c06afe983e3b449c07b843ff51ce76204de05c690d11'}),'conflict');
 const o=sql.prepare('SELECT artifact FROM h24_ai_r1_batch_proof_test').all();assert.equal(o.length,1);assert.equal(o[0].artifact,p.artifact);
});
test('stale fence, project and wrong route never write',async()=>{
 const {commit,p,sql,d1}=fixture();
 for(const x of [{fence:4},{projectId:'q'},{policyRevision:3},{externalRef:'other'}])
  assert.equal(await commit({...p,receipt:{...p.receipt,...x}}),'stale');
 assert.throws(()=>makeAiBatchProofCas({scope:'LIVE',db:d1}));
 assert.equal(sql.prepare('SELECT count(*) n FROM h24_ai_r1_batch_proof_test').get().n,0);
});
test('an accepted provider failure cannot become a success',async()=>{
 const {commit,p}=fixture(),f={...p,kind:'failure',artifact:null,sha256:null};
 assert.equal(await commit(f),'recorded');assert.equal(await commit(f),'duplicate');assert.equal(await commit(p),'conflict');
});
test('normalizer -> merit -> two racing receipts -> one SQLite proof',async()=>{
 const {commit,p,sql}=fixture(),r=p.receipt;
 const make=()=>({scope:'TEST',queue:'q',queueName:'q',now:Date.now(),account:'a',subscription:'b',receipt:r,event:{
  type:'cf.workersAi.model.batch.succeeded',metadata:{eventSchemaVersion:1,accountId:'a',eventSubscriptionId:'b',eventTimestamp:p.eventAt},
  payload:{requestId:r.requestId},source:{type:'workersAi.model',modelName:r.model}
 }});
 const native=(text)=>({responses:[{id:0,success:true,external_reference:r.externalRef,result:{response:text}}]});
 let observed=p.artifact;
 const ports={commit,verify:async()=>true,lookup:async()=>native(observed)};
 const outputs=await Promise.all([receiveAiBatchReturn(make(),ports),receiveAiBatchReturn(make(),ports)]);
 assert.deepEqual(outputs.map(x=>x.state).sort(),['duplicate','recorded_success']);
 observed='disagrees';assert.equal((await receiveAiBatchReturn(make(),ports)).state,'conflict');
 assert.equal(await commit({...p,artifact:'tampered digest without recompute'}),'stale');
 assert.equal(sql.prepare('SELECT count(*) n FROM h24_ai_r1_batch_proof_test').get().n,1);
});
