import {test} from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {onTerminal} from './completion.mjs';
import {makeTestCloser} from './d1-close.mjs';

const claim={claimRef:'C',nonce:'a'.repeat(32),base:'c'.repeat(40),project:'P',task:'T',revision:7,policyRevision:9,environment:'E'};
const id='task_'+'b'.repeat(32), url='https://chatgpt.com/codex/tasks/'+id;
const run={id,url,environmentId:'E',status:'completed',correlation:claim.nonce,startedAt:12,finishedAt:13};
const proof={id,base:claim.base,nonce:claim.nonce,project:'P',task:'T',revision:7,verified:true,sha256:'d'.repeat(64),ref:'git-private:artifact'};
const event={kind:'provider-terminal-v1',nonce:claim.nonce,nativeId:id};

function setup(t,{receipt=true,r1Projection=true}={}){
 const db=new DatabaseSync(':memory:');t.after(()=>db.close());
 db.exec(`
 PRAGMA foreign_keys=ON;
 CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY,mode TEXT,policy_revision INT);
 CREATE TABLE h24_v6_project_gate(project_id TEXT PRIMARY KEY,mode TEXT);
 CREATE TABLE h24_step_dispatch_v1(claim_ref TEXT PRIMARY KEY,project_id TEXT,step_id TEXT,plan_revision INT,policy_revision INT,state TEXT,started_at INT,finished_at INT,exec_ref TEXT UNIQUE,proof_ref TEXT,reason TEXT);

 CREATE TABLE h24_ready_step_v1(project_id TEXT,step_id TEXT,plan_revision INT,policy_revision INT,state TEXT,proof_ref TEXT,updated_at INT, PRIMARY KEY(project_id,step_id,plan_revision));
 INSERT INTO h24_ready_step_v1 VALUES('P','T',7,9,'candidate',NULL,NULL);
 INSERT INTO h24_project_policy VALUES('P','active',9);
 INSERT INTO h24_v6_project_gate VALUES('P','isolated');
 INSERT INTO h24_step_dispatch_v1 VALUES('C','P','T',7,9,'uncertain',NULL,NULL,NULL,NULL,'entered');
 `);
 if(r1Projection)db.exec(readFileSync(new URL('./r1-projection-fixture.sql',import.meta.url),'utf8'));
 db.exec(readFileSync(new URL('./closure-candidate.sql',import.meta.url),'utf8'));
 const bind={prepare(sql){return {bind(...args){return {first:async()=>db.prepare(sql).get(...args)}}}}};
 const receipts=()=>db.prepare('SELECT native_id FROM h24_v6_codex_receipt_candidate WHERE claim_ref=?').get('C');
 const save=async(c,r)=>{db.prepare('INSERT INTO h24_v6_codex_receipt_candidate VALUES(?,?,?,?,?,?)').run(c.claimRef,c.nonce,r.id,c.base,10,11);return {id:r.id,url:r.url};};
 if(receipt)void save(claim,{id,url});
 const keys=[];
 const deps={authenticate:async()=>true,read:async()=>({claim,providerEnteredAt:10,receipt:receipts()?{id:receipts().native_id,url}:null}),
  lookup:async()=>[run],proofCheck:async()=>proof,closeAndOutbox:makeTestCloser({db:bind,scope:'TEST'}),notify:async k=>keys.push(k),
  recordRecoveredReceipt:save};
 return {db,deps,keys,state:()=>db.prepare('SELECT state FROM h24_step_dispatch_v1').get().state};
}

test('replay with diverging verified digest conflicts without overwriting proof or notifying',async t=>{
 const {db,deps,keys}=setup(t);
 assert.equal((await onTerminal(event,deps)).state,'verified');
 assert.equal((await onTerminal(event,deps)).state,'duplicate');
 assert.equal((await onTerminal(event,{...deps,proofCheck:async()=>({...proof,sha256:'e'.repeat(64)})})).state,'conflict');
 assert.equal(db.prepare('SELECT digest FROM h24_v6_codex_proof_candidate').get().digest,proof.sha256);
 assert.deepEqual(keys,['C']);
});

test('missing or invalid proof metadata is unverified before closure',async t=>{
 const {deps,state,keys}=setup(t);
 for(const replacement of [{lookup:async()=>[{...run,finishedAt:11}]},{proofCheck:async()=>({...proof,ref:''})}]){
  assert.equal((await onTerminal(event,{...deps,...replacement})).state,'unverified');
 }
 assert.equal(state(),'uncertain');assert.deepEqual(keys,[]);
});

test('recover a persisted entered attempt only from exact authenticated provider correlation',async t=>{
 const {deps,state,keys}=setup(t,{receipt:false});
 const noCorrelation={...run,correlation:undefined};
 assert.equal((await onTerminal(event,{...deps,lookup:async()=>[noCorrelation]})).state,'unknown_receipt');
 assert.equal(state(),'uncertain');
 assert.equal((await onTerminal(event,deps)).state,'verified');
 assert.equal((await onTerminal(event,deps)).state,'duplicate');
 assert.equal(state(),'completed');assert.deepEqual(keys,['C']);
});

test('ambiguous lookup, unentered claim and receipt conflict never close or notify',async t=>{
 const {deps,state,keys}=setup(t,{receipt:false});
 let lookups=0, writes=0;
 const tracked={...deps,lookup:async()=>{lookups++;return [run,run];},recordRecoveredReceipt:async()=>{writes++;}};
 assert.equal((await onTerminal(event,{...tracked,read:async()=>({claim,providerEnteredAt:null})})).state,'unknown_receipt');
 assert.equal(lookups,0);
 assert.equal((await onTerminal(event,tracked)).state,'unknown_receipt');
 assert.equal(writes,0);
 assert.equal((await onTerminal(event,{...deps,recordRecoveredReceipt:async()=>({id:'task_'+'e'.repeat(32),url})})).state,'receipt_conflict');
 assert.equal(state(),'uncertain');assert.deepEqual(keys,[]);
});

test('outbox-notification failure is repairable after committed closure, never by resubmitting',async t=>{
 const {deps,db,state,keys}=setup(t);
 assert.equal((await onTerminal(event,{...deps,notify:async()=>{throw Error('offline');}})).state,'verified_pending_recovery');
 assert.equal((await onTerminal(event,deps)).state,'duplicate');
 assert.equal(state(),'completed');
 assert.equal(db.prepare("SELECT count(*) n FROM h24_v6_codex_outbox_candidate WHERE state='pending'").get().n,1);
 assert.deepEqual(keys,[]);
});

test('closure without the existing R1 verified projection must not release a successor',async t=>{
 const {deps,state,keys}=setup(t,{r1Projection:false});
 assert.equal((await onTerminal(event,deps)).state,'verified');
 assert.equal(state(),'completed');
 assert.deepEqual(keys,[]);
});
test('historical result for an older ready revision must not release a successor',async t=>{
 const {deps,db,state,keys}=setup(t);
 db.exec("INSERT INTO h24_ready_step_v1 VALUES('P','T',8,9,'candidate',NULL,NULL)");
 assert.equal((await onTerminal(event,deps)).state,'verified');
 assert.equal(state(),'completed');
 assert.deepEqual(keys,[]);
});
