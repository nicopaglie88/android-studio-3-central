import {test} from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {createHash} from 'node:crypto';
import {schema,claimNext,finish} from '../fixtures/discovery.mjs';
import {fromPrivateWindowsRunner} from '../windows-ingress.mjs';
import {createPilotBroker} from './pilot-bridge.mjs';
import {createRunnerSession} from '../fixtures/runner-session.mjs';

test('pilot runner speaks the actual isolated CORE ingress contract end to end',async()=>{
 const x=new DatabaseSync(':memory:');
 try{
  x.exec(schema);
  x.exec("INSERT INTO projects VALUES ('EV',1,'active'),('MG',1,'paused'); INSERT INTO capabilities VALUES ('nicola','EV','diagnose'),('nicola','MG','diagnose');");
  const add=(p,id)=>x.prepare("INSERT INTO jobs(project,task,revision,policy_revision,operation,decision,priority) VALUES (?,?,1,1,'diagnose','PROSEGUI',1)").run(p,id);
  const closed=new Set();let waiting=null,calls=0,sendLost=true,exec=0;
  const digest=id=>createHash('sha256').update(id).digest('hex');
  const env={H24_V6_WINDOWS_CANDIDATE:'1',WINDOWS_AUTH:{verify:async a=> a.authorization==='opaque-fixture'&&a.audience==='https://pilot.invalid'?{runner:'nicola',scope:'h24.windows.runner'}:null},WINDOWS_CORE:{
   claimNext:async id=>claimNext(x,id,111),
   acceptVerifiedResult:async (id,c,h)=>{
    if(h!==digest(c.task)||!finish(x,id,c))return 'unknown';
    closed.add(c.task);return 'verified';
   },
   reconcile:async (id,c)=>id==='nicola'&&closed.has(c.task)?'verified':'unknown'
  }};
  const broker=createPilotBroker({origin:'https://pilot.invalid',authorize:async()=> 'opaque-fixture',fetcher:async(url,opts)=>{
   calls++;assert.equal(opts.redirect,'error');
   const res=await fromPrivateWindowsRunner(new Request(url,opts),env);
   if(new URL(url).pathname==='/result'&&sendLost){sendLost=false;throw Error('response lost');}
   return res;
  }});
  const journal={read:async()=>waiting,write:async e=>{waiting=e},clear:async()=>{waiting=null}};
  const runner=createRunnerSession({broker,journal,operations:new Map([['diagnose',async c=>{exec++;return {digest:digest(c.task)}}]])});
  assert.equal(await runner.step(),'idle');
  add('MG','never');add('EV','first');add('EV','second');
  assert.equal(await runner.step(),'uncertain');
  assert.equal(await runner.step(),'verified');
  assert.equal(await runner.step(),'verified');
  assert.equal(await runner.step(),'idle');
  assert.equal(calls,7);assert.equal(exec,2);assert.deepEqual([...closed],['first','second']);
 }finally{x.close()}
});
