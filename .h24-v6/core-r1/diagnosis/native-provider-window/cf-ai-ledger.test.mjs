import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {createAiLedger} from './cf-ai-ledger.mjs';
import fs from 'node:fs';
const ddl=fs.readFileSync(new URL('./cf-ai-ledger.sql',import.meta.url),'utf8');
const item='h24-abcdef0123456789abcdef0123456789';
const req='d4f7b02a-9b26-48b2-bca9-4adad395bb03';
const a={claim:'claim',model:'model',item,requestId:req,digest:'c'.repeat(64),ref:'artifact:1',proofGate:'gate',eventAt:10100};
const fixture=`
CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY,mode TEXT,policy_revision INTEGER);
CREATE TABLE h24_ready_step_v1(project_id TEXT,step_id TEXT,plan_revision INTEGER,policy_revision INTEGER,state TEXT,proof_ref TEXT,PRIMARY KEY(project_id,step_id,plan_revision));
CREATE TABLE h24_step_dispatch_v1(claim_ref TEXT PRIMARY KEY,project_id TEXT,step_id TEXT,plan_revision INTEGER,policy_revision INTEGER,state TEXT,reason TEXT,started_at INTEGER,finished_at INTEGER,exec_ref TEXT UNIQUE,proof_ref TEXT);
CREATE TRIGGER mock_r1_projection AFTER UPDATE ON h24_step_dispatch_v1 WHEN NEW.state='completed'
BEGIN UPDATE h24_ready_step_v1 SET state='verified',proof_ref=NEW.proof_ref WHERE project_id=NEW.project_id AND step_id=NEW.step_id
AND plan_revision=NEW.plan_revision AND EXISTS (SELECT 1 FROM h24_project_policy WHERE project_id=NEW.project_id AND mode='active' AND policy_revision=NEW.policy_revision);
END;
INSERT INTO h24_project_policy VALUES('p','active',2);
INSERT INTO h24_ready_step_v1 VALUES('p','s',3,2,'candidate',NULL);
INSERT INTO h24_step_dispatch_v1 VALUES('claim','p','s',3,2,'uncertain','cf_ai_entered',NULL,NULL,NULL,NULL);`;
function setup(t){
 const sql=new DatabaseSync(':memory:');
 t.after(()=>sql.close());
 sql.exec(fixture);sql.exec(ddl);
 sql.prepare('INSERT INTO h24_v6_ai_receipt_test (claim_ref,item,model,proof_gate,entered_ms,return_until_ms,native_started_ms) VALUES (?,?,?,?,?,?,?)').run('claim',item,'model','gate',10000,30000,10040);
 const db={prepare(q){return {bind(...params){return {first:async()=>sql.prepare(q).get(...params)??null}}}}};
 return {sql,ledger:createAiLedger({scope:'TEST',db,now:()=>15000})};
}
test('real SQLite atomically binds missing receipt, preserves digest and projects one signal',async t=>{
 const {sql,ledger}=setup(t);
 assert.equal((await ledger.get(item)).requestId,null);
 assert.equal((await ledger.finish(a)).state,'verified');
 const row=sql.prepare('SELECT * FROM h24_step_dispatch_v1').get();
 assert.equal(row.state,'completed');assert.equal(row.exec_ref,'workers-ai:'+req);
 assert.equal(sql.prepare('SELECT signal FROM h24_v6_ai_proof_test').get().signal,'pending');
 assert.equal((await ledger.finish(a)).state,'duplicate');
 assert.equal(sql.prepare('SELECT count(*) n FROM h24_v6_ai_proof_test').get().n,1);
});
test('a different digest cannot supersede the first immutable evidence',async t=>{
 const {sql,ledger}=setup(t);
 await ledger.finish(a);
 assert.equal((await ledger.finish({...a,digest:'d'.repeat(64)})).state,'conflict');
 assert.equal(sql.prepare('SELECT digest FROM h24_v6_ai_proof_test').get().digest,a.digest);
});
test('pause or newer step preserves historical proof without a ready signal',async t=>{
 for(const change of ["UPDATE h24_project_policy SET mode='paused'","INSERT INTO h24_ready_step_v1 VALUES('p','s',4,2,'candidate',NULL)"]){
  const {sql,ledger}=setup(t);sql.exec(change);
  assert.equal((await ledger.finish(a)).state,'verified');
  assert.equal(sql.prepare('SELECT signal FROM h24_v6_ai_proof_test').get().signal,'suppressed');
 }
});
test('a different pinned receipt and wrong proof gate do not close',async t=>{
 const {sql,ledger}=setup(t);
 assert.equal((await ledger.finish({...a,proofGate:'wrong'})).state,'reconcile');
 sql.exec("UPDATE h24_v6_ai_receipt_test SET request_id='wrong'");
 assert.equal((await ledger.finish(a)).state,'reconcile');
 assert.equal(sql.prepare('SELECT state FROM h24_step_dispatch_v1').get().state,'uncertain');
});
test('transaction failure rolls back the provider receipt and result',async t=>{
 const {sql,ledger}=setup(t);
 sql.exec("CREATE TRIGGER reject_update BEFORE UPDATE ON h24_step_dispatch_v1 BEGIN SELECT RAISE(ABORT,'gate'); END;");
 assert.equal((await ledger.finish(a)).state,'reconcile');
 assert.equal((await ledger.get(item)).requestId,null);
 assert.equal(sql.prepare('SELECT count(*) n FROM h24_v6_ai_proof_test').get().n,0);
});
test('without native start attestation only preserves terminal proof, no R1 completion',async t=>{
 const {sql,ledger}=setup(t);
 sql.exec('UPDATE h24_v6_ai_receipt_test SET native_started_ms=NULL');
 assert.equal((await ledger.finish(a)).state,'reconcile');
 assert.equal(sql.prepare('SELECT state FROM h24_step_dispatch_v1').get().state,'uncertain');
 assert.equal(sql.prepare('SELECT signal FROM h24_v6_ai_proof_test').get().signal,'suppressed');
});
