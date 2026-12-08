import {test} from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync as file} from 'node:fs';
import {makeWindowsCore} from './windows-ledger.mjs';
import {bindIsolatedWindowsPilot} from './windows-core-binding.mjs';
import {createWindowsAuthorization} from './windows-auth.mjs';
import {createPilotBroker} from './windows-pilot/pilot-bridge.mjs';
test('uses canonical CORE queue and claim, enforces policy and verifies historical closure',async()=>{
 const x=new DatabaseSync(':memory:');
 x.exec(`PRAGMA foreign_keys=ON;
 CREATE TABLE project_registry(id TEXT PRIMARY KEY);
 CREATE TABLE h24_executor_events(event_id TEXT PRIMARY KEY);
 CREATE TABLE h24_handoff_request(request_key TEXT PRIMARY KEY, source_ref TEXT,project_id TEXT,task TEXT,revision INTEGER,decision_id INTEGER,status TEXT,outcome TEXT, conflict INTEGER);
 CREATE TABLE h24_supervision_routes(project_id TEXT PRIMARY KEY, enabled INTEGER,mode TEXT,policy_revision INTEGER,exec_modes TEXT,onboarding_revision INTEGER,source_ref TEXT,mandate_ref TEXT,spec_ref TEXT,read_handoff INTEGER);`);
 for(const n of ['schema-extract.sql','reference-r1.sql','additive.sql','windows-ledger.sql'])x.exec(file(new URL(n,import.meta.url),'utf8'));
 const ps=(sql,vals=[])=>({bind(...v){return ps(sql,v)},first(){return x.prepare(sql).get(...vals)??null},all(){return {results:x.prepare(sql).all(...vals)}}});
 const db={prepare:ps,batch(s){x.exec('BEGIN IMMEDIATE');try{const o=s.map(p=>p.all());x.exec('COMMIT');return o}catch(e){x.exec('ROLLBACK');throw e}}};
 const q=(s,...a)=>x.prepare(s).run(...a);
 const bytes=new TextEncoder().encode('isolated proof');
 const hash=Buffer.from(await crypto.subtle.digest('SHA-256',bytes)).toString('hex'),now=100;
 for(const id of ['P','MG','CTRL']){
  const mode=id==='MG'?'paused':'active',exec=id==='CTRL'?'manual_only':'isolated_cloud';
  q('INSERT INTO project_registry VALUES(?)',id);q('INSERT INTO h24_project_policy VALUES(?,?,1,0)',id,mode);
  q('INSERT INTO h24_supervision_routes VALUES(?,1,?,1,?,1,?,?,?,1)',id,mode,exec,id+'/source','owner','spec');
 }
 const add=(id,task,decision,priority)=>{
  const k=id+'/'+task;
  q("INSERT INTO h24_handoff_request VALUES(?,?,?,?,1,?,'decided','PROSEGUI',0)",k,id+'/source',id,task,decision);
  q("INSERT INTO h24_ready_step_v1 VALUES(?,?,1,1,1,?,?,?,'commit',?,'expected','gate',?,'candidate',NULL,NULL,0)",id,task,id+'/source','owner','spec','b'.repeat(40),priority);
  q("INSERT INTO h24_v6_windows_pilot_allow VALUES(?,?,1,1,1,?,?,'sha256-fixture',?)",id,task,k,decision,hash);
 };
 let seq=0,proven=false;
 const c=makeWindowsCore({db,clock:()=>now,uuid:()=>String(++seq),verifyProduct:async a=>proven?{digest:hash,ref:'proof:fixture-'+a.claim_ref,execRef:'pilot-proof:'+a.claim_ref,startedAt:now,finishedAt:now}:null});
 assert.equal(await c.claimNext('nicola'),null);
 q("INSERT INTO h24_v6_windows_pilot_gate VALUES(1,1,50,150,'nicola')");
 assert.equal(await c.claimNext('nicola'),null);
 add('MG','bad1',1,1);add('CTRL','bad2',2,1);add('P','one',3,2);add('P','two',4,3);
 q("INSERT INTO h24_ready_dependency_v1 VALUES('P','two',1,'one',1)");
 assert.equal(await c.claimNext('other'),null);
 const first=await c.claimNext('nicola');assert.equal(first.task,'one');
 assert.equal(x.prepare("SELECT state FROM h24_step_dispatch_v1 WHERE step_id='one'").get().state,'reserved');
 assert.equal(await c.claimNext('nicola'),null);
 assert.equal(await c.acceptVerifiedResult('nicola',first,hash),'unknown');
 proven=true;assert.equal(await c.acceptVerifiedResult('other',first,hash),'unknown');
 assert.equal(await c.acceptVerifiedResult('nicola',first,hash),'verified');
 assert.equal(await c.reconcile('nicola',first),'verified');
 assert.equal(await c.acceptVerifiedResult('nicola',first,hash),'verified');
 const second=await c.claimNext('nicola');assert.equal(second.task,'two');
 q("UPDATE h24_project_policy SET mode='paused' WHERE project_id='P'");
 assert.equal(await c.acceptVerifiedResult('nicola',second,hash),'verified');
 assert.equal(await c.claimNext('nicola'),null);
 const proof=x.prepare("SELECT disposition FROM h24_v6_windows_attempt ORDER BY claim_ref").all().map(r=>r.disposition);
 assert.deepEqual(proof,['verified','historical']);
 assert.equal(x.prepare("SELECT state FROM h24_ready_step_v1 WHERE step_id='two'").get().state,'candidate');
 assert.equal(x.prepare("SELECT count(*) n FROM h24_step_dispatch_v1 WHERE state='completed'").get().n,2);
 // Same canonical database, new isolated project, exact authenticated over-the-wire contract.
 q("INSERT INTO project_registry VALUES('P2')");
 q("INSERT INTO h24_project_policy VALUES('P2','active',1,0)");
 q("INSERT INTO h24_supervision_routes VALUES('P2',1,'active',1,'isolated_cloud',1,'P2/source','owner','spec',1)");
 add('P2','real-contract',20,1);
 const keys=await crypto.subtle.generateKey('Ed25519',true,['sign','verify']);
 const publicHex=Buffer.from(await crypto.subtle.exportKey('raw',keys.publicKey)).toString('hex');
 q("INSERT INTO h24_v6_windows_identity VALUES('fixture-key','nicola',?,1,90,120)",publicHex);
 const origin='https://pilot.invalid';
 let proofMode='wrong';
 const ingress=bindIsolatedWindowsPilot({db,privateOrigin:origin,clock:()=>now,uuid:()=>String(++seq),proofReader:{
  async read(c){return {...c,bytes:proofMode==='wrong'?new Uint8Array([0]):bytes,ref:'proof:fixture-20',execRef:'pilot-proof:20',startedAt:now,finishedAt:now};}
 }});
 const client=createPilotBroker({origin,authorize:createWindowsAuthorization({origin,keyId:'fixture-key',privateKey:keys.privateKey,clock:()=>now}),
  fetcher:(u,o)=>ingress(new Request(u,o))});
 const third=await client.claim();assert.equal(third.task,'real-contract');
 assert.equal(await client.submit(third,{digest:hash}),'unknown');
 proofMode='correct';assert.equal(await client.submit(third,{digest:hash}),'verified');
 assert.equal(await client.reconcile(third),'verified');
 assert.equal(await client.claim(),null);
 x.close();
});
