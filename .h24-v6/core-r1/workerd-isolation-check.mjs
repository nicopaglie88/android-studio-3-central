import assert from 'node:assert/strict';
import {readFileSync, mkdtempSync, rmSync} from 'node:fs';
import {execFileSync} from 'node:child_process';
import {createRequire} from 'node:module';
import {dirname, join} from 'node:path';
import {tmpdir} from 'node:os';
import {fileURLToPath} from 'node:url';
import {makeLedger} from './ledger.mjs';
import {manifestFingerprint} from './transport.mjs';

const require = createRequire(process.argv[2]);
const {Miniflare} = require('miniflare');
const root = dirname(fileURLToPath(import.meta.url));
const src = (name) => readFileSync(join(root, name), 'utf8');
const cc = JSON.parse(src('wrangler.core.isolated.json'));
const ec = JSON.parse(src('wrangler.executor.isolated.json'));
assert.equal(cc.workers_dev, false);
assert.equal(ec.workers_dev, false);
assert.equal(cc.triggers, undefined);
assert.equal(ec.triggers, undefined);
assert.deepEqual(cc.vars, {H24_V6_OBSERVE_ENABLED:'0', H24_V6_EXEC_ENABLED:'0', H24_V6_HINT_ENABLED:'0'});
const d1Id = cc.d1_databases[0].database_id;
assert.equal(d1Id, ec.d1_databases[0].database_id);
const binding = cc.services[0];
assert.equal(binding.service, ec.name);
const now = Math.floor(Date.now()/1000);
const head = 'a'.repeat(40);
const repo = 'v6-fixture/never-real';
const repoId = 42;
const workflowId = 10;
const branch = 'h24-v6/fixture';
const operation = 'commit-offline';
const fingerprint = await manifestFingerprint(head, workflowId, operation);
const workflowUrl = '/repos/'+repo+'/actions/workflows/'+workflowId;
const prefix = '/repos/'+repo;
let count=0, firstCorrelation, blocked=0, readCount=0, jobCount=0;
const fixtureProvider = async request=>{
 const u = new URL(request.url);
 if(u.origin!=='https://api.github.com' || request.headers.get('authorization')!=='Bearer fixture-not-a-credential'){
  blocked++; return new Response(null,{status:403});
 }
 const route = u.pathname+u.search;
 if(request.method==='GET'){
  if (route===prefix+'/') return Response.json({id:repoId,private:true});
  if (route===workflowUrl) return Response.json({id:workflowId,path:'.github/workflows/h24-v6-project-executor.yml',state:'active'});
  if (route===prefix+'/actions/runs/901'){
   readCount++;
   return Response.json({id:901,repository:{id:repoId},workflow_id:workflowId,head_sha:head,head_branch:branch,event:'workflow_dispatch',
    display_title:'H24-V6 '+firstCorrelation,run_attempt:1,status:'completed',conclusion:'success',run_started_at:new Date((now-1)*1000).toISOString(),updated_at:new Date(now*1000).toISOString()});
  }
  if (route===prefix+'/actions/runs/901/jobs?filter=latest&per_page=20'){
   jobCount++;
   return Response.json({total_count:1,jobs:[{id:9021,run_id:901,head_sha:head,name:'verify-source-checkpoint',conclusion:'success',
    steps:['Require exact authorization','Verify the offline update contract'].map(name=>({name,conclusion:'success'}))}]});
  }
 }
 if(request.method==='POST' && route===workflowUrl+'/dispatches'){
  const input = await request.json();
  assert.equal(input.ref,branch);
  assert.equal(input.inputs.project,'FIXTURE-ONLY');
  assert.equal(input.inputs.expected_head,head);
  assert.equal(input.inputs.step,count===0?'A':'B');
  if(count===0)firstCorrelation=input.inputs.correlation;
  return Response.json({workflow_run_id:901+(count++)});
 }
 blocked++; return new Response(null,{status:403});
};

const testMain = `import {fromExistingCoreCron,fromPrivateCompletionHint} from './core-entry.mjs';
export default {async fetch(r, env){
 const p = new URL(r.url).pathname;
 if(r.method!=='POST')return new Response(null,{status:404});
 const body = await r.json();
 if(p==='/test-armed-tick')return Response.json(await fromExistingCoreCron(body,{...env,H24_V6_OBSERVE_ENABLED:'1',H24_V6_EXEC_ENABLED:'1'}));
 if(p==='/test-off-tick')return Response.json(await fromExistingCoreCron(body,env));
 if(p==='/test-armed-hint')return Response.json(await fromPrivateCompletionHint(body,{...env,H24_V6_OBSERVE_ENABLED:'1',H24_V6_EXEC_ENABLED:'1',H24_V6_HINT_ENABLED:'1'}));
 return new Response(null,{status:404});
}};`;
const esms = ['core-entry.mjs','cycle.mjs','ledger.mjs','transport.mjs','product.mjs'];
const mods = (main,contents) => [{type:'ESModule',path:main,contents},
 ...esms.map(path=>({type:'ESModule',path,contents:src(path)}))];
const tmp = mkdtempSync(join(tmpdir(),'h24-workerd-fixture-'));
const mf = new Miniflare({host:'127.0.0.1',port:0,log:undefined,d1Persist:tmp,workers:[
 {name:cc.name,compatibilityDate:cc.compatibility_date,outboundService:()=>new Response(null,{status:403}),modules:mods('test-main.mjs',testMain),
 bindings:cc.vars,d1Databases:{DB:d1Id},serviceBindings:{[binding.binding]:{name:binding.service,entrypoint:binding.entrypoint}}},
 {name:ec.name,compatibilityDate:ec.compatibility_date,outboundService:fixtureProvider,modules:mods('worker-executor.mjs',src('worker-executor.mjs')),
 bindings:{H24_V6_EXEC_APPROVED_REPOS:repoId+':'+repo,H24_V6_GITHUB_EXEC_TOKEN:'fixture-not-a-credential'},d1Databases:{DB:d1Id}}
]});
try {
 const db=await mf.getD1Database('DB',cc.name);
 const input = `CREATE TABLE project_registry(id TEXT PRIMARY KEY);
 CREATE TABLE h24_executor_events(event_id TEXT PRIMARY KEY);
 CREATE TABLE h24_handoff_request(request_key TEXT PRIMARY KEY, source_ref TEXT,project_id TEXT,task TEXT,revision INTEGER,decision_id INTEGER,status TEXT,outcome TEXT, conflict INTEGER);
 CREATE TABLE h24_supervision_routes(project_id TEXT PRIMARY KEY, enabled INTEGER,mode TEXT,policy_revision INTEGER,exec_modes TEXT,onboarding_revision INTEGER,source_ref TEXT,mandate_ref TEXT,spec_ref TEXT,read_handoff INTEGER);
 `+['schema-extract.sql','reference-r1.sql','additive.sql'].map(src).join('\n');
 const stmts = JSON.parse(execFileSync('python3',['-c',`import sys,sqlite3,json
xs=[]; s=''
for ch in sys.stdin.read():
 s+=ch
 if ch==';' and sqlite3.complete_statement(s):
  xs.append(s.strip()); s=''
print(json.dumps(xs))`],{input,encoding:'utf8'}));
 for (const statement of stmts) if(!/^\s*PRAGMA\b/i.test(statement)) await db.prepare(statement).run();
 const q=async(sql,...p)=>db.prepare(sql).bind(...p).run();
 await q("INSERT INTO project_registry VALUES('FIXTURE-ONLY')");
 await q("INSERT INTO h24_project_policy VALUES('FIXTURE-ONLY','active',1,0)");
 await q("INSERT INTO h24_v6_project_gate VALUES('FIXTURE-ONLY','isolated')");
 await q("INSERT INTO h24_supervision_routes VALUES('FIXTURE-ONLY',1,'active',1,'isolated_cloud',1,'fixture/source','owner','spec',1)");
 await q("INSERT INTO h24_v6_capability VALUES('FIXTURE-ONLY',?,'github-private-v1','available','fixture','none','read','actions','none')",operation);
 for (const [step,decision] of [['A',101],['B',102]]){
  const key='FIXTURE-ONLY/'+step;
  await q("INSERT INTO h24_handoff_request VALUES(?,'fixture/source','FIXTURE-ONLY',?,1,?,'decided','PROSEGUI',0)",key,step,decision);
  await q("INSERT INTO h24_ready_step_v1 VALUES('FIXTURE-ONLY',?,1,1,1,'fixture/source','owner','spec','commit',?,'expected','gate',?,'candidate',NULL,NULL,0)",step,head,decision-100);
  await q("INSERT INTO h24_v6_allow VALUES('FIXTURE-ONLY',?,1,1,1,?,?,?,?,?,?,?,?,?,NULL)",step,key,decision,repoId,workflowId,repo,branch,head,fingerprint,operation);
 }
 await q("INSERT INTO h24_ready_dependency_v1 VALUES('FIXTURE-ONLY','B',1,'A',1)");
 await q("INSERT INTO h24_v6_runtime VALUES(1,1,1,?,?,1,3)",now-1,now+600);
 const post=async(path,body)=>{
  const response=await mf.dispatchFetch('http://127.0.0.1/'+path,{method:'POST',body:JSON.stringify(body)});
  assert.equal(response.status,200,await response.clone().text());
  return response.json();
 };
 const tick={cron:'*/5 * * * *',scheduledTime:now*1000};
 assert.deepEqual(await post('test-off-tick',tick),[]);
 assert.equal(count,0);
 const start=await post('test-armed-tick',tick);
 assert.deepEqual(start.map(x=>[x.state,x.step,x.run]),[['accepted','A',901]]);
 const open=await makeLedger(db).open();
 const claim=open[0].claim_ref;
 assert.deepEqual(await post('test-armed-hint',{claim,run:999}),[]);
 const next=await post('test-armed-hint',{claim,run:901});
 assert.deepEqual(next.map(x=>[x.state,x.step,x.run]),[['verified','A',901],['accepted','B',902]]);
 assert.deepEqual(await post('test-armed-hint',{claim,run:901}),[]);
 assert.equal(count,2);
 const successor=await db.prepare("SELECT cause_ref,exec_ref FROM h24_step_dispatch_v1 WHERE step_id='B'").first();
 assert.equal(successor.cause_ref,'completion:'+claim);
 assert.equal(successor.exec_ref,null); // provider acceptance alone is not a native start
 assert.equal((await makeLedger(db).open())[0].native_run,902);
 assert.equal((await mf.dispatchFetch('http://127.0.0.1/')).status,404);
 assert.equal(blocked,0); assert.equal(readCount,2); assert.equal(jobCount,1);
 console.log('PASS workerd named RPC + shared local D1; switches off by default; exact completion hint and successor dedup; 2 fixture POSTs, 0 external requests.');
 console.log(JSON.stringify({fixtureOnly:true,workerdRPC:true,realGitHubRuns:0,first:start[0].run,successor:next[1].run,latencySeconds:next[0].verifiedAt-next[0].providerFinishedAt}));
} finally {
 await mf.dispose();
 rmSync(tmp,{recursive:true,force:true});
}
