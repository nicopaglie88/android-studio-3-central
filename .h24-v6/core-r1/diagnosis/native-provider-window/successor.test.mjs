import {test} from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {makeTestSuccessor} from './successor.mjs';

const fresh=()=>({
 verified:true,quotaVerified:true,zeroExtraSpend:true,
 project:'p',step:'s',planRevision:1,policyRevision:1,source:'private-r1',request:'k',decision:15,
 checkpoint:'private-checkpoint',
 expiresAt:Math.floor(Date.now()/1000)+60,
});
function fixture(t){
 const db=new DatabaseSync(':memory:');t.after(()=>db.close());
 db.exec(`
 CREATE TABLE h24_v6_codex_outbox_candidate(claim_ref TEXT PRIMARY KEY,project_id TEXT,policy_revision INT,state TEXT,updated_at INT);
 CREATE TABLE h24_v6_project_gate(project_id TEXT PRIMARY KEY,mode TEXT);
 CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY,mode TEXT,policy_revision INT);
 CREATE TABLE h24_handoff_request(request_key TEXT PRIMARY KEY,project_id TEXT,source_ref TEXT,task TEXT,revision INT,decision_id INT,status TEXT,outcome TEXT,conflict INT,digest TEXT NOT NULL);
 CREATE TABLE h24_ready_queue_v1(project_id TEXT,step_id TEXT,plan_revision INT,policy_revision INT,source_ref TEXT,checkpoint_ref TEXT,queue_status TEXT);
 CREATE TABLE h24_step_dispatch_v1(project_id TEXT,step_id TEXT,plan_revision INT,request_key TEXT,decision_id INT,policy_revision INT,origin TEXT,cause_ref TEXT,claim_ref TEXT UNIQUE,state TEXT,reason TEXT,PRIMARY KEY(project_id,step_id,plan_revision));
 INSERT INTO h24_v6_codex_outbox_candidate VALUES('old','p',1,'pending',0);
 INSERT INTO h24_v6_project_gate VALUES('p','isolated');
 INSERT INTO h24_project_policy VALUES('p','active',1);
 INSERT INTO h24_handoff_request VALUES('k','p','private-r1','A',1,15,'decided','PROSEGUI',0,'digest-source-A');
 INSERT INTO h24_ready_queue_v1 VALUES('p','s',1,1,'private-r1','private-checkpoint','CANDIDATE_PRECHECK');
 INSERT INTO h24_step_dispatch_v1 VALUES('p','prev',1,'prev',1,1,'native_callback','oldest','old','completed',NULL);
 `);
 db.exec(readFileSync(new URL('./successor-candidate.sql',import.meta.url),'utf8'));
 db.exec("INSERT INTO h24_v6_codex_successor_authorization_candidate VALUES('old','p','s',1,1,'private-r1','k',15,'digest-source-A','private-checkpoint',unixepoch()+60)");
 const port={prepare:sql=>({bind:(...args)=>({execute:()=>({results:db.prepare(sql).all(...args)})})}),
  batch:async cmds=>{db.exec('BEGIN');try{const result=cmds.map(x=>x.execute());db.exec('COMMIT');return result;}catch(e){db.exec('ROLLBACK');throw e;}}};
 return {db,consume:makeTestSuccessor({scope:'TEST',db:port}),count:()=>db.prepare("SELECT count(*) n FROM h24_step_dispatch_v1 WHERE claim_ref<>'old'").get().n,
  state:()=>db.prepare('SELECT state FROM h24_v6_codex_outbox_candidate').get().state};
}

test('one committed durable successor on duplicate callbacks; separate calls cannot resubmit',async t=>{
 const {db,consume,count,state}=fixture(t);
 const first=await consume('old',fresh());assert.equal(first.state,'entered');assert.equal(count(),1);
 assert.equal(state(),'acked');
 const saved=db.prepare("SELECT state,claim_ref,origin,cause_ref FROM h24_step_dispatch_v1 WHERE step_id='s'").get();
 assert.deepEqual({...saved},{state:'uncertain',claim_ref:first.claimRef,origin:'native_callback',cause_ref:'old'});
 assert.equal((await consume('old',fresh())).state,'not_admitted');assert.equal(count(),1);
});

for (const [label,sql] of [
 ['pause after completion',"UPDATE h24_project_policy SET mode='paused'"],
 ['manual-only after completion',"UPDATE h24_v6_project_gate SET mode='manual_only'"],
 ['decision superseded',"INSERT INTO h24_handoff_request VALUES('new','p','private-r1','A',2,NULL,'pending',NULL,0,'digest-source-B')"],
 ['dependency still unresolved',"UPDATE h24_ready_queue_v1 SET queue_status='DEPENDENCY_NOT_VERIFIED'"],
 ['another writer entered',"INSERT INTO h24_step_dispatch_v1 VALUES('p','other',1,'other',5,1,'manual','manual','other','uncertain','pending')"],
 ['no verified predecessor',"UPDATE h24_step_dispatch_v1 SET state='uncertain' WHERE claim_ref='old'"],
]){
 test(label+' must not acknowledge or reserve the outbox',async t=>{
  const {db,consume,state}=fixture(t);db.exec(sql);
  assert.equal((await consume('old',fresh())).state,'not_admitted');
  assert.equal(state(),'pending');
  assert.equal(db.prepare("SELECT count(*) n FROM h24_step_dispatch_v1 WHERE step_id='s'").get().n,0);
 });
}
test('expiry and malformed quota never modify the ledger',async t=>{
 const {consume,state,count}=fixture(t);
 for(const override of [{expiresAt:1},{expiresAt:Math.floor(Date.now()/1000)+500},{quotaVerified:false},{checkpoint:'another-checkpoint'}])
  assert.equal((await consume('old',{...fresh(),...override})).state,'not_admitted');
 assert.equal(state(),'pending');assert.equal(count(),0);
});
test('failed outbox ack rolls back the successor entry',async t=>{
 const {db,consume,count,state}=fixture(t);
 db.exec("CREATE TRIGGER blocked_ack BEFORE UPDATE ON h24_v6_codex_outbox_candidate BEGIN SELECT RAISE(ABORT,'test'); END");
 assert.equal((await consume('old',fresh())).state,'reconcile');
 assert.equal(state(),'pending');assert.equal(count(),0);
});

test('approval for one R1 step cannot be spent on a cousin under the same request and source',async t=>{
 const {db,consume,count,state}=fixture(t);
 db.exec("INSERT INTO h24_ready_queue_v1 VALUES('p','cousin',1,1,'private-r1','another-source-checkpoint','CANDIDATE_PRECHECK')");
 assert.equal((await consume('old',{...fresh(),step:'cousin',checkpoint:'another-source-checkpoint'})).state,'not_admitted');
 assert.equal(count(),0);assert.equal(state(),'pending');
});

test('callback admission is not inferred solely from booleans and a live PROSEGUI',async t=>{
 const {db,consume,count,state}=fixture(t);
 db.exec("DELETE FROM h24_v6_codex_successor_authorization_candidate WHERE predecessor_ref='old'");
 assert.equal((await consume('old',fresh())).state,'not_admitted');
 assert.equal(count(),0);assert.equal(state(),'pending');
});

test('a different PROSEGUI on the same project cannot replace the pinned decision',async t=>{
 const {db,consume,count,state}=fixture(t);
 db.exec("INSERT INTO h24_handoff_request(request_key,project_id,source_ref,task,revision,decision_id,status,outcome,conflict,digest) VALUES('cousin-request','p','private-r1','other-job',1,16,'decided','PROSEGUI',0,'digest-cousin')");
 assert.equal((await consume('old',{...fresh(),request:'cousin-request',decision:16})).state,'not_admitted');
 assert.equal(count(),0);assert.equal(state(),'pending');
});

for(const [label,sql] of [
 ['source edited after authorization',"UPDATE h24_handoff_request SET digest='changed-source' WHERE request_key='k'"],
 ['authorization outlives valid window',"UPDATE h24_v6_codex_successor_authorization_candidate SET valid_until=unixepoch()-1"],
 ['new policy after authorization',"UPDATE h24_v6_codex_successor_authorization_candidate SET policy_revision=2"],
]){
 test(label+' must preserve the predecessor signal without opening a successor',async t=>{
  const {db,consume,count,state}=fixture(t);db.exec(sql);
  assert.equal((await consume('old',fresh())).state,'not_admitted');
  assert.equal(count(),0);assert.equal(state(),'pending');
 });
}
