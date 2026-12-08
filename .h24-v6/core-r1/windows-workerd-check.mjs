import assert from 'node:assert/strict';
import {readFileSync as file,mkdtempSync,rmSync} from 'node:fs';
import {createRequire} from 'node:module';
import {execFileSync} from 'node:child_process';
import {join} from 'node:path';
import {tmpdir} from 'node:os';
import {createWindowsAuthorization} from './windows-auth.mjs';
import {createPilotBroker} from './windows-pilot/pilot-bridge.mjs';
const {Miniflare}=createRequire(process.argv[2])('miniflare'); // Pass private untracked dependency package.json.
const src=n=>file(new URL(n,import.meta.url),'utf8');
const testMain=`import {bindIsolatedWindowsPilot} from './windows-core-binding.mjs';
export default { fetch(request,env){
 const readable=new Set(['A','B']);
 return bindIsolatedWindowsPilot({db:env.DB,privateOrigin:'https://pilot.invalid',clock:()=>100,proofReader:{
 async read(c){
  if(!readable.has(c.task)) return null;
  return {...c,bytes:new TextEncoder().encode('test:'+c.task),ref:'proof:fixture-'+c.task,execRef:'native-test:'+c.task,startedAt:100,finishedAt:100};
 }
 }})(request);
}};`;
const modules=['windows-core-binding.mjs','windows-auth.mjs','windows-ledger.mjs','windows-ingress.mjs'].map(path=>({path,type:'ESModule',contents:src(path)}));
modules.unshift({path:'test-main.mjs',type:'ESModule',contents:testMain});
const area=mkdtempSync(join(tmpdir(),'windows-workerd-'));
const mf=new Miniflare({host:'127.0.0.1',port:0,d1Persist:area,d1Databases:{DB:'never-a-remote-windows-d1'},compatibilityDate:'2026-03-10',modules,
 outboundService:()=>new Response(null,{status:403})});
try{
 const db=await mf.getD1Database('DB');
 const input=`CREATE TABLE project_registry(id TEXT PRIMARY KEY);
 CREATE TABLE h24_executor_events(event_id TEXT PRIMARY KEY);
 CREATE TABLE h24_handoff_request(request_key TEXT PRIMARY KEY, source_ref TEXT,project_id TEXT,task TEXT,revision INTEGER,decision_id INTEGER,status TEXT,outcome TEXT, conflict INTEGER);
 CREATE TABLE h24_supervision_routes(project_id TEXT PRIMARY KEY, enabled INTEGER,mode TEXT,policy_revision INTEGER,exec_modes TEXT,onboarding_revision INTEGER,source_ref TEXT,mandate_ref TEXT,spec_ref TEXT,read_handoff INTEGER);
 `+['schema-extract.sql','reference-r1.sql','additive.sql','windows-ledger.sql'].map(src).join('\n');
 const stmts=JSON.parse(execFileSync('python3',['-c',`import sys,sqlite3,json
xs=[]; s=''
for ch in sys.stdin.read():
 s+=ch
 if ch==';' and sqlite3.complete_statement(s):
  xs.append(s.strip()); s=''
print(json.dumps(xs))`],{input,encoding:'utf8'}));
 for(const statement of stmts)if(!/^\s*PRAGMA\b/i.test(statement))await db.prepare(statement).run();
 const q=async(s,...p)=>db.prepare(s).bind(...p).run();
 const origin='https://pilot.invalid',keyId='fixture-key';
 const kp=await crypto.subtle.generateKey('Ed25519',true,['sign','verify']);
 const hex=b=>Buffer.from(b).toString('hex');
 const pub=hex(await crypto.subtle.exportKey('raw',kp.publicKey));
 const auth=createWindowsAuthorization({origin,keyId,privateKey:kp.privateKey,clock:()=>100});
 const client=createPilotBroker({origin,authorize:auth,fetcher:(u,o)=>mf.dispatchFetch(u,o)});
 await q("INSERT INTO h24_v6_windows_identity VALUES(?, 'nicola',?,1,90,120)",keyId,pub);
 assert.equal(await client.claim(),null);
 await q("INSERT INTO h24_v6_windows_pilot_gate VALUES(1,1,90,110,'nicola')");
 await q("INSERT INTO project_registry VALUES('FIXTURE')");
 await q("INSERT INTO h24_project_policy VALUES('FIXTURE','active',1,0)");
 await q("INSERT INTO h24_supervision_routes VALUES('FIXTURE',1,'active',1,'isolated_cloud',1,'fixture/source','owner','spec',1)");
 const dig=async t=>hex(await crypto.subtle.digest('SHA-256',new TextEncoder().encode('test:'+t)));
 for(const [t,i] of [['A',1],['B',2]]){
  await q("INSERT INTO h24_handoff_request VALUES(?,'fixture/source','FIXTURE',?,1,?,'decided','PROSEGUI',0)",'FIXTURE/'+t,t,i);
  await q("INSERT INTO h24_ready_step_v1 VALUES('FIXTURE',?,1,1,1,'fixture/source','owner','spec','commit',?,'expected','gate',?,'candidate',NULL,NULL,0)",t,'a'.repeat(40),i);
  await q("INSERT INTO h24_v6_windows_pilot_allow VALUES('FIXTURE',?,1,1,1,?,?,'sha256-fixture',?)",t,'FIXTURE/'+t,i,await dig(t));
 }
 await q("INSERT INTO h24_ready_dependency_v1 VALUES('FIXTURE','B',1,'A',1)");
 const a=await client.claim();assert.equal(a.task,'A');
 assert.equal(await client.claim(),null);
 assert.equal(await client.submit(a,{digest:await dig('not-the-product')}),'unknown');
 assert.equal(await client.submit(a,{digest:await dig('A')}),'verified');
 assert.equal(await client.reconcile(a),'verified');
 const b=await client.claim();assert.equal(b.task,'B');
 assert.equal(await client.submit(b,{digest:await dig('B')}),'verified');
 assert.equal(await client.claim(),null);
 const count=await db.prepare("SELECT count(*) n FROM h24_step_dispatch_v1 WHERE state='completed'").first();
 assert.equal(count.n,2);
 console.log('PASS workerd + D1 local: signed runner requests, independent bytes readback, two ordered results, no duplicate; outbound network disabled.');
}finally{await mf.dispose();rmSync(area,{recursive:true,force:true});}
