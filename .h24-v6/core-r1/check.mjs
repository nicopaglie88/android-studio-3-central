import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync as file} from 'node:fs';
import {makeLedger} from './ledger.mjs';
import {verifiedCommit,digest,makeGitHub} from './transport.mjs';
import {cycle} from './cycle.mjs';
const schema=n=>file(new URL(n,import.meta.url),'utf8');
const crashMode=process.env.H24_CRASH_STAGE;
const x=new DatabaseSync(process.env.H24_CRASH_DB||':memory:');
if(crashMode!=='resume') {x.exec(`
PRAGMA foreign_keys=ON;
CREATE TABLE project_registry(id TEXT PRIMARY KEY);
CREATE TABLE h24_executor_events(event_id TEXT PRIMARY KEY);
CREATE TABLE h24_handoff_request(request_key TEXT PRIMARY KEY, source_ref TEXT,project_id TEXT,task TEXT,revision INTEGER,decision_id INTEGER,status TEXT,outcome TEXT, conflict INTEGER);
CREATE TABLE h24_supervision_routes(project_id TEXT PRIMARY KEY, enabled INTEGER,mode TEXT,policy_revision INTEGER,exec_modes TEXT,onboarding_revision INTEGER,source_ref TEXT,mandate_ref TEXT,spec_ref TEXT,read_handoff INTEGER);`);
x.exec(schema('schema-extract.sql'));x.exec(schema('reference-r1.sql'));x.exec(schema('additive.sql'));}
const wrap=(sql,vals=[])=>({sql,vals,bind(...v){return wrap(sql,v)},first(){return x.prepare(sql).get(...vals)??null},all(){return {results:x.prepare(sql).all(...vals)}}});
const db={prepare:wrap,batch(st){x.exec('BEGIN IMMEDIATE');try{const a=st.map(s=>s.all());x.exec('COMMIT');return a}catch(e){x.exec('ROLLBACK');throw e}}};
const fixed=1796698500, hash='a'.repeat(40), proof='b'.repeat(64), repo=42, wf=10;let now=fixed;
const q=(sql,...p)=>x.prepare(sql).run(...p);
const ld=makeLedger(db);
const addProject=(id,mode='active',exec='isolated_cloud')=>{
 q("INSERT INTO project_registry VALUES(?)",id);q('INSERT INTO h24_project_policy VALUES(?,?,1,0)',id,mode);
 q('INSERT INTO h24_v6_project_gate VALUES(?,?)',id,mode==='paused'?'paused':exec==='manual_only'?'manual_only':'isolated');
 q('INSERT INTO h24_supervision_routes VALUES(?,1,?,1,?,1,?,?,?,1)',id,mode,exec,id+'/source','owner','spec');
};
const add=(id,step,priority=10,op='commit-offline',scope=null)=>{
 q("INSERT OR IGNORE INTO h24_v6_capability VALUES(?,?,'github-private-v1','available','fixture','none','read','actions','none')",id,op);
 const req=id+'/'+step, decision=100+Number(x.prepare('SELECT count(*) n FROM h24_handoff_request').get().n);
 q("INSERT INTO h24_handoff_request VALUES(?,?,?,?,1,?,'decided','PROSEGUI',0)",req,id+'/source',id,step,decision);
 q("INSERT INTO h24_ready_step_v1 VALUES(?,?,1,1,1,?,?,?,'commit',?,'expected','gate',?,'candidate',NULL,NULL,0)",id,step,id+'/source','owner','spec',hash,priority);
 q("INSERT INTO h24_v6_allow VALUES(?,?,1,1,1,?,?,?,?,?,?,?,?,?,?)",id,step,req,decision,repo,wf,'repo-owner/repo-name','h24-v6/candidato-esecutore',hash,proof,op,scope);
};
if(crashMode){
 if(crashMode!=='resume'){
  addProject('CRASH');add('CRASH','A');
  q('INSERT INTO h24_v6_runtime VALUES(1,1,1,?,?,1,3)',now-1,now+600);
  const a=(await ld.eligible(now))[0], k=await digest(a);
  assert.ok(await ld.reserve(a,'persisted',k,now));assert.ok(await ld.begin('persisted','lease-before-death',now));
  if(crashMode==='after-entry'){
   assert.ok(await ld.enterProvider('persisted',k,now,'lease-before-death'));
   x.exec("CREATE TABLE simulated_provider_effect(n INTEGER);INSERT INTO simulated_provider_effect VALUES(1)");
  }
  console.log('READY: '+crashMode);
  setInterval(()=>{},1000);
 }else{
  const open=(await ld.open())[0];assert.equal(open.claim_ref,'persisted');now+=36;
  let sends=0;let searches=0;
  const provider={preflight:async()=>true,dispatch:async(a,k,c,lease)=>{
   assert.equal(await ld.enterProvider(c,k,now,'lease-before-death'),null);
   assert.ok(await ld.enterProvider(c,k,now,lease));sends++;return 301;
  },findExact:async()=>{searches++;return {id:302}},read:async()=>null};
  const go=()=>cycle({kind:'existing_core_tick',at:now,ledger:ld,provider,now:()=>now,uuid:()=> 'fresh-after-restart'});
  await go();await go();
  assert.equal(sends,open.provider_entered_at?0:1);
  assert.equal(searches,open.provider_entered_at?1:0);
  assert.equal(await ld.findRun('persisted'),open.provider_entered_at?302:301);
  if(open.provider_entered_at)assert.equal(x.prepare('SELECT count(*) n FROM simulated_provider_effect').get().n,1);
  console.log('PASS SIGKILL resume '+(open.provider_entered_at?'after entry, native reconciliation, no resend':'before entry, new fenced lease, one send'));
 }
}else{
for(const id of ['P1','P2','PAUSE','MANUAL'])addProject(id,id==='PAUSE'?'paused':'active',id==='MANUAL'?'manual_only':'isolated_cloud');
add('P1','A');add('P1','B',20);add('P1','C',30);add('P2','A');add('PAUSE','A');add('MANUAL','A');
q("INSERT INTO h24_ready_dependency_v1 VALUES('P1','B',1,'A',1),('P1','C',1,'B',1)");
assert.equal((await ld.eligible(now)).length,0);
q('INSERT INTO h24_v6_runtime VALUES(1,1,1,?,?,2,10)',now-1,now+600);
const ready=()=>ld.eligible(now);
assert.deepEqual((await ready()).map(e=>[e.project_id,e.step_id]),[['P1','A'],['P2','A']]);
const p1=(await ready())[0],p2=(await ready())[1], d1=await digest(p1), d2=await digest(p2);
const [a,b]=await Promise.all([ld.reserve(p1,'claim-1',d1,now),ld.reserve(p1,'duplicate',d1,now)]);
assert.equal(Number(!!a)+Number(!!b),1);assert.ok(a&&!b);
assert.ok(await ld.reserve(p2,'claim-2',d2,now));
assert.equal((await ready()).length,0);
assert.ok(await ld.begin('claim-1','serial-1',now));
assert.equal(await ld.begin('claim-1','serial-2',now),false);
assert.ok(await ld.begin('claim-2','serial-3',now));
assert.equal((await ld.enterProvider('claim-1',d1,now,'serial-1')).step_id,'A');
assert.equal(await ld.enterProvider('claim-1',d1,now,'serial-1'),null);
assert.ok(await ld.enterProvider('claim-2',d2,now,'serial-3'));
const observed=(id,correlation)=>({id,repository:{id:repo},workflow_id:wf,head_sha:hash,head_branch:'h24-v6/candidato-esecutore',event:'workflow_dispatch',display_title:'H24-V6 '+correlation,run_attempt:1,status:'completed',conclusion:'success',run_started_at:new Date((now+3)*1000).toISOString(),updated_at:new Date((now+5)*1000).toISOString()});
assert.equal(verifiedCommit(p1,d1,observed(11,d1),null,now+6),null);
const record=(p,d,id)=>({run:observed(id,d),proof:{runId:id,commit:hash,digest:proof,correlation:d,authenticated:true}});
assert.equal(await ld.findRun('claim-1'),null);
assert.ok(await ld.noteRun('claim-1',11,now));assert.equal(await ld.noteRun('claim-2',11,now),false);assert.ok(await ld.noteRun('claim-2',12,now));
const finish=async(p,d,id,claim)=>{
 const z=record(p,d,id),verified=verifiedCommit(p,d,z.run,z.proof,now+6);
 assert.ok(verified);return ld.close(claim,verified,now+6);
};
await finish(p1,d1,11,'claim-1');
assert.equal((await ld.completed('claim-1')).next_step,'B');
const pB=(await ready()).find(e=>e.step_id==='B'),dB=await digest(pB);
assert.ok(await ld.reserve(pB,'claim-B',dB,now));assert.ok(await ld.begin('claim-B','serial-B',now));
assert.ok(await ld.enterProvider('claim-B',dB,now,'serial-B'));assert.ok(await ld.noteRun('claim-B',13,now));await finish(pB,dB,13,'claim-B');
assert.equal(x.prepare("SELECT cause_ref FROM h24_step_dispatch_v1 WHERE claim_ref='claim-B'").get().cause_ref,'completion:claim-1');
const pC=(await ready()).find(e=>e.step_id==='C');assert.ok(pC);assert.equal((await ld.completed('claim-B')).next_step,'C');
const dC=await digest(pC);assert.ok(await ld.reserve(pC,'claim-C',dC,now));assert.ok(await ld.begin('claim-C','serial-C',now));
assert.ok(await ld.enterProvider('claim-C',dC,now,'serial-C'));assert.ok(await ld.noteRun('claim-C',14,now));await finish(pC,dC,14,'claim-C');
assert.equal(x.prepare("SELECT count(*) n FROM h24_step_dispatch_v1 WHERE project_id='P1' AND state='completed'").get().n,3);
q("UPDATE h24_project_policy SET mode='paused' WHERE project_id='P2'");
assert.equal(await finish(p2,d2,12,'claim-2'),false);
const p2old=(await ld.open()).find(v=>v.claim_ref==='claim-2');
assert.equal(await ld.quarantine(p2old,observed(12,d2),now+6,record(p2,d2,12).proof),true);
assert.equal(await ld.quarantine(p2old,observed(12,d2),now+6,record(p2,d2,12).proof),false);
assert.equal(x.prepare("SELECT disposition FROM h24_v6_quarantine WHERE claim_ref='claim-2'").get().disposition,'authorization_changed');
assert.equal(x.prepare("SELECT state FROM h24_ready_step_v1 WHERE project_id='P2'").get().state,'candidate');
q("UPDATE h24_v6_runtime SET budget_checked_at=?,budget_valid_until=? WHERE id=1",now-601,now-1);assert.equal((await ready()).length,0);
assert.equal(verifiedCommit(p2,d2,{...observed(12,d2),head_sha:'c'.repeat(40)},record(p2,d2,12).proof,now+6),null);
let open=null;const fakeLedger={open:async()=>open?[open]:[],eligible:async()=>open?[]:[p1],reserve:async(a,c,k)=>{open={...a,claim_ref:c,correlation:k,state:'reserved'};return true},begin:async()=>{open.state='uncertain';open.provider_entered_at=now;return true},authorizable:async()=>true};
let sent=0;const api={preflight:async()=>true,dispatch:async()=>{sent++;return null},findExact:async()=>null};
await cycle({kind:'existing_core_tick',at:now,ledger:fakeLedger,provider:api,now:()=>now,uuid:()=>String(sent+1)});
await cycle({kind:'existing_core_tick',at:now,ledger:fakeLedger,provider:api,now:()=>now,uuid:()=>String(sent+1)});
assert.equal(sent,1);
let calls=0;
const github=makeGitHub({token:'fixture-no-real-token',origin:'https://api.github.com',fetch:async(url,opt)=>{calls++;assert.ok(url.startsWith('https://api.github.com/repos/repo-owner/repo-name/'));assert.equal(opt.redirect,'manual');return new Response('',{status:404})}});
assert.equal(await github.preflight({...p1,repo_full:'repo-owner/repo-name/../other'}),false);assert.equal(calls,0);
const missingPage=makeGitHub({token:'fixture-no-real-token',fetch:async()=>new Response(JSON.stringify({total_count:53,workflow_runs:[observed(11,d1)]}),{status:200})});
assert.equal(await missingPage.findExact(p1,d1),null);
const recoveredRun=makeGitHub({token:'fixture-no-real-token',fetch:async()=>new Response(JSON.stringify({total_count:1,workflow_runs:[observed(11,d1)]}),{status:200})});
assert.equal((await recoveredRun.findExact(p1,d1)).id,11);
const duplicateRun=makeGitHub({token:'fixture-no-real-token',fetch:async()=>new Response(JSON.stringify({total_count:2,workflow_runs:[observed(11,d1),observed(12,d1)]}),{status:200})});
assert.equal(await duplicateRun.findExact(p1,d1),null);

// An explicit pilot may allow two independent, read-only scopes on the same project.
addProject('EVOLUZIONE');
add('EVOLUZIONE','EVO2-104-SYNC-DIAG-OFFLINE',1,'sync-diagnosis','ev104-sync-fixtures');
add('EVOLUZIONE','EVO2-104-UPDATE-COMPONENT-OFFLINE',2,'update-offline','ev104-update-fixtures');
add('EVOLUZIONE','WRITE',3);
q("UPDATE h24_v6_runtime SET budget_checked_at=?,budget_valid_until=?,parallel_cap=5 WHERE id=1",now-1,now+600);
const par=()=>ready().then(v=>v.filter(a=>a.project_id==='EVOLUZIONE'));
const [sync,update,write]=await par();
assert.ok(await ld.reserve(sync,'par-sync',await digest(sync),now));
assert.equal(await ld.reserve(update,'par-default-denied',await digest(update),now),false);
q("INSERT INTO h24_v6_read_overlap VALUES('EVOLUZIONE',2)");
assert.ok(await ld.reserve(update,'par-update',await digest(update),now),'independent same-project read scopes must overlap');
assert.equal(await ld.reserve(sync,'par-duplicate',await digest(sync),now),false);
assert.equal(await ld.reserve(write,'par-writer',await digest(write),now),false);
assert.ok(await ld.begin('par-sync','par-1',now));
q("UPDATE h24_project_policy SET mode='paused' WHERE project_id='EVOLUZIONE'");
assert.equal(await ld.enterProvider('par-sync',await digest(sync),now,'par-1'),null);
q("UPDATE h24_project_policy SET mode='active' WHERE project_id='EVOLUZIONE'");
q("UPDATE h24_handoff_request SET task='SOME-OTHER-STEP' WHERE request_key=?",sync.request_key);
assert.equal(await ld.enterProvider('par-sync',await digest(sync),now,'par-1'),null);
assert.throws(()=>x.exec("UPDATE h24_step_dispatch_v1 SET v6_read_scope=NULL WHERE claim_ref='par-sync'"),/H24_SCOPE_IMMUTABLE/);

assert.equal(await ld.recoverBeforeProvider('par-sync',now+35),false);
assert.equal(await ld.recoverBeforeProvider('par-sync',now+36),true);
assert.equal(await ld.releaseUnentered('par-sync',now+36),true);
assert.equal(await ld.recoverBeforeProvider('claim-1',now+90),false);
addProject('FENCE'); add('FENCE','LEASE');
const fence=(await ready()).find(v=>v.project_id==='FENCE'), fp=await digest(fence);
assert.ok(await ld.reserve(fence,'fence',fp,now));
assert.ok(await ld.begin('fence','old',now));
assert.equal(await ld.recoverBeforeProvider('fence',now+36),true);
assert.ok(await ld.begin('fence','new',now+36));
assert.equal(await ld.enterProvider('fence',fp,now+36,'old'),null);
assert.ok(await ld.enterProvider('fence',fp,now+36,'new'));
assert.equal(await ld.recoverBeforeProvider('fence',now+999),false);
assert.ok(await ld.noteRun('fence',99,now+40));
const frow=(await ld.open()).find(v=>v.claim_ref==='fence');
const cancelled={...observed(99,fp),run_started_at:new Date((now+38)*1000).toISOString(),updated_at:new Date((now+39)*1000).toISOString(),conclusion:'cancelled'};
assert.ok(await ld.closeFailure(frow,cancelled,now+40));
assert.equal(await ld.closeFailure(frow,cancelled,now+40),false);
const idx=()=>!!x.prepare("SELECT name FROM sqlite_schema WHERE name='h24_step_dispatch_writer_v1'").get();
const undo=()=>{x.exec('BEGIN');try{x.exec(schema('rollback.sql'));x.exec('COMMIT')}catch(e){x.exec('ROLLBACK');throw e}};
assert.throws(undo,/CHECK/); assert.equal(idx(),false);
q("UPDATE h24_v6_runtime SET armed=0 WHERE id=1");assert.throws(undo,/CHECK/);assert.equal(idx(),false);
x.exec("UPDATE h24_step_dispatch_v1 SET state='blocked',reason='fixture_reconciled' WHERE state IN ('uncertain','reserved','running')");
undo();assert.ok(idx());
assert.equal(x.prepare("SELECT native_run FROM h24_v6_execution WHERE claim_ref='claim-1'").get().native_run,11);
console.log('PASS isolated: sequential handoffs, independent same-project reads when explicitly allowed, writer and duplicate denied, uncertain recovery, pause/manual, stale quota, foreign repo denial, rollback refused while armed/open and restored with history.');

}
