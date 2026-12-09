import test from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {expiredWindowsReservation, listWindowsReconciliation} from './windows-r1-expiry-test.mjs';

const expected='a'.repeat(64),other='b'.repeat(64);
const now=()=>Math.floor(Date.now()/1000);
function make(clock){
 const d=new DatabaseSync(':memory:');
 if(typeof clock==='function')d.function('unixepoch',clock);
 for(const f of ['r37-r1-fixture.sql','r1-projection-fixture.sql','windows-r1-broker-lifecycle-test.sql'])
  d.exec(readFileSync(new URL('./'+f,import.meta.url),'utf8'));
 d.exec("INSERT INTO h24_project_policy VALUES ('p','active',2); INSERT INTO h24_v6_project_gate VALUES ('p','isolated'); INSERT INTO h24_ready_step_v1 VALUES ('p','s1',1,2,NULL,'candidate',NULL),('p','s2',1,2,NULL,'candidate',NULL); INSERT INTO h24_handoff_request VALUES ('p','request/1','task',1,30,'decided','PROSEGUI',0),('p','request2/1','task2',1,31,'decided','PROSEGUI',0);");
 d.prepare("INSERT INTO r45_grant_test VALUES ('g1','p','s1',1,2,'request/1',30,'runner-A',3,'fixed-read',?,?)").run(expected,now()+150);
 d.prepare("INSERT INTO r45_grant_test VALUES ('g2','p','s2',1,2,'request2/1',31,'runner-A',4,'fixed-read',?,?)").run(expected,now()+150);
 return d;
}
const lease=(d,grant='g1',claim='c1',runner='runner-A',fence=3,deadline=now()+60)=>d.prepare('INSERT INTO r45_lease_test VALUES (?,?,?,?,unixepoch(),?)').run(claim,grant,runner,fence,deadline);
const enter=(d,claim='c1',runner='runner-A',fence=3)=>d.prepare('INSERT INTO r45_enter_test VALUES (?,?,?,unixepoch())').run(claim,runner,fence);
const start=(d,claim='c1',runner='runner-A',fence=3,ref='windows-process:test-run-1')=>d.prepare('INSERT INTO r45_native_start_test VALUES (?,?,?,?,unixepoch())').run(claim,runner,fence,ref);
const close=(d,sha=expected,claim='c1',runner='runner-A',fence=3,ref='windows-process:test-run-1')=>d.prepare('INSERT INTO r45_proof_test VALUES (?,?,?,?,?,?,unixepoch()) ON CONFLICT(claim_ref) DO NOTHING').run(claim,runner,fence,ref,sha,'test-d1://windows/r45/'+sha);
const state=d=>d.prepare("SELECT state,started_at,exec_ref FROM h24_step_dispatch_v1 WHERE claim_ref='c1'").get();
test('a reservation never claims execution, a competing lease cannot obtain a second writer',()=>{
 const d=make();lease(d);assert.equal(state(d)?.state,'reserved');assert.equal(state(d).started_at,null);
 assert.throws(()=>lease(d,'g2','c2','runner-A',4),/R45_RESERVATION_NOT_ELIGIBLE/);
 assert.equal(d.prepare('SELECT count(*) n FROM r45_lease_test').get().n,1);
});
test('pause, expired scope and wrong fence prevent crossing the explicit effect barrier',()=>{
 const p=make();lease(p);p.exec("UPDATE h24_project_policy SET mode='paused'");assert.throws(()=>enter(p),/R45_ENTER_NOT_ELIGIBLE/);assert.equal(state(p).state,'reserved');
 const f=make();lease(f);assert.throws(()=>enter(f,'c1','runner-A',4),/R45_ENTER_NOT_ELIGIBLE/);assert.throws(()=>start(f),/R45_START_UNPROVEN/);assert.throws(()=>close(f),/R45_CLOSE_UNPROVEN/);
 const y=make();assert.throws(()=>lease(y,'g1','c1','runner-A',3,now()-2),/CHECK constraint failed|R45_RESERVATION_NOT_ELIGIBLE/);
});
test('entered remains uncertain until independent native start; wrong digest rolls back',()=>{
 const d=make();lease(d);enter(d);assert.equal(state(d).state,'uncertain');assert.equal(state(d).started_at,null);
 assert.throws(()=>close(d),/R45_CLOSE_UNPROVEN/);
 start(d);assert.equal(state(d).state,'running');assert.equal(state(d).exec_ref,'windows-process:test-run-1');
 assert.throws(()=>close(d,other),/R45_CLOSE_UNPROVEN/);assert.equal(state(d).state,'running');
 assert.equal(close(d).changes,1);assert.equal(state(d).state,'completed');assert.equal(close(d).changes,0);
 assert.throws(()=>close(d,other),/R45_CONFLICTING_RESULT/);
 assert.equal(d.prepare("SELECT count(*) n FROM r45_proof_test").get().n,1);
});
test('historical completion survives pause without publishing an available step',()=>{
 const d=make();lease(d);enter(d);start(d);d.exec("UPDATE h24_project_policy SET mode='paused'");close(d);
 assert.equal(state(d).state,'completed');assert.equal(d.prepare("SELECT state FROM h24_ready_step_v1 WHERE step_id='s1'").get().state,'candidate');
});

const port=d=>({prepare(s){return {bind(...v){return {first:async()=>d.prepare(s).get(...v)??null}}}}});
test('recover only an expired lease provably stopped before effect, without a new dispatch',async()=>{
 let time=now();const d=make(()=>time);
 lease(d,'g1','c1','runner-A',3,time+2);time+=3;
 const b=expiredWindowsReservation({scope:'TEST',db:port(d)});
 assert.equal((await b('c1')).state,'released_before_effect');assert.equal(state(d).state,'blocked');assert.equal(state(d).started_at,null);
 assert.equal((await b('c1')).state,'no_action');
 assert.equal(d.prepare('SELECT count(*) n FROM h24_step_dispatch_v1').get().n,1);
});
test('an expired entered lease remains fenced for reconciliation instead of replay',async()=>{
 let time=now();const d=make(()=>time);
 lease(d,'g1','c1','runner-A',3,time+2);enter(d);time+=3;
 const b=expiredWindowsReservation({scope:'TEST',db:port(d)});
 assert.equal((await b('c1')).state,'reconcile_only');assert.equal(state(d).state,'uncertain');
 assert.equal((await listWindowsReconciliation({scope:'TEST',db:port(d)})('c1'))?.state,'entered_or_running_need_readback');
 assert.throws(()=>expiredWindowsReservation({scope:'LIVE',db:port(d)}));
});
