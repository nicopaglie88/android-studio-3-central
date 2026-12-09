const {makeLoopbackTestPorts}=require('./windows-loopback-test-ports.cjs');
const {servicePass}=require('./windows-supervisor.cjs');
const fixtureFS=require('node:fs');const fixturePath=require('node:path');
if(process.platform!=='win32'||!process.env.TEMP)throw Error('Windows TEMP scope required');
const SCHEMA=['r37-r1-fixture.sql','r1-projection-fixture.sql','windows-r1-broker-lifecycle-test.sql'].map(f=>fixtureFS.readFileSync(fixturePath.join(__dirname,f),'utf8')).join('\n');

const assert=require('node:assert/strict'),http=require('node:http'),path=require('node:path');
const fs=require('node:fs'),{once}=require('node:events'),{spawn}=require('node:child_process');
const {randomBytes,createHmac,createHash,timingSafeEqual}=require('node:crypto'),{DatabaseSync}=require('node:sqlite');
const bytes='H24 Windows R46 native process verified\n', sha=createHash('sha256').update(bytes).digest('hex');
const lease={project:'local-test',step:'s1',revision:1,policyRevision:1,recipe:'fixed-read',base:'d'.repeat(64),fence:3,id:'c1',sourceRef:'registered-test-fixture',requestKey:'scope/task/1',decisionId:12};
const key=randomBytes(32), sign=b=>createHmac('sha256',key).update(b).digest();
let runnerCount=0,brokenAckCount=0,spawnedId,db=null,broker=null;
function setup(d){
 d.exec(SCHEMA);
 d.exec("INSERT INTO h24_project_policy VALUES ('local-test','active',1); INSERT INTO h24_v6_project_gate VALUES ('local-test','isolated'); INSERT INTO h24_ready_step_v1 VALUES ('local-test','s1',1,1,NULL,'candidate',NULL); INSERT INTO h24_handoff_request VALUES ('local-test','scope/task/1','task',1,12,'decided','PROSEGUI',0);");
 d.prepare("INSERT INTO r45_grant_test VALUES ('g1','local-test','s1',1,1,'scope/task/1',12,'runner-A',3,'fixed-read',?,unixepoch()+170)").run(sha);
 d.exec('PRAGMA journal_mode=WAL; PRAGMA synchronous=FULL;');
}
const now=()=>Math.floor(Date.now()/1000);
async function newBroker(d) {
 const calls=[];
 const server=http.createServer(async(req,res)=>{
  try{
   if(req.method!=='POST'||req.url!=='/r1-test-broker')throw Error('wrong_test_route');
   const chunks=[];let total=0;for await(const s of req){total+=s.length;if(total>10000)throw Error('oversize');chunks.push(s);}
   const raw=Buffer.concat(chunks),tag=req.headers['x-h24-auth'];
   if(typeof tag!=='string'||!/^[a-f0-9]{64}$/.test(tag)||!timingSafeEqual(Buffer.from(tag,'hex'),sign(raw)))throw Error('bad_request_auth');
   const pkt=JSON.parse(raw.toString('utf8')),a=pkt.args;calls.push(pkt.op);
   let result;
   if(pkt.op==='reconcile'){
    const open=d.prepare("SELECT count(*) n FROM h24_step_dispatch_v1 WHERE state IN ('uncertain','running')").get().n;
    result={state:open?'uncertain':'idle',authoritative:true};
   }else if(pkt.op==='receive'){
    const q=d.prepare("SELECT state FROM h24_step_dispatch_v1 WHERE claim_ref='c1'").get();
    if(q)result={state:'empty',authoritative:true};
    else {
     const issue=now(),until=issue+100;
     d.prepare("INSERT INTO r45_lease_test VALUES ('c1','g1','runner-A',3,?,?)").run(issue,until);
     result={state:'leased',authoritative:true,lease:{...lease,expiresAt:until}};
    }
   }else {
    assert.equal(a.lease.id,'c1');assert.equal(a.lease.requestKey,lease.requestKey);assert.equal(a.lease.decisionId,lease.decisionId);
    if(pkt.op==='authorize'){
     const p=d.prepare("SELECT l.until_at FROM r45_lease_test l JOIN r45_current_grant_test g USING(grant_ref) WHERE claim_ref='c1'").get();
     result={...a.lease,active:!!p,zeroExtraSpend:true,leaseWindowEnd:p?.until_at??0};
    }else if(pkt.op==='enter'){
     d.prepare("INSERT INTO r45_enter_test VALUES ('c1','runner-A',3,unixepoch())").run();
     result={state:'entered',id:'c1',fence:3};
    }else if(pkt.op==='close'){
     assert.equal(a.proof.artifactSha256,sha);
     assert.equal(a.proof.artifactRef,'test-d1://windows/r45/'+sha);
     d.prepare("INSERT INTO r45_proof_test VALUES ('c1','runner-A',3,?,?,?,unixepoch())").run(spawnedId,sha,a.proof.artifactRef);
     brokenAckCount++;res.destroy();return;
    }else throw Error('operation_not_allowed');
   }
   const answer=JSON.stringify({nonce:pkt.nonce,op:pkt.op,result});res.setHeader('content-type','application/json');res.setHeader('x-h24-auth',sign(answer).toString('hex'));res.end(answer);
  }catch{res.statusCode=409;res.end();}
 });
 server.listen(0,'127.0.0.1');await once(server,'listening');
 return {server,calls,url:'http://127.0.0.1:'+server.address().port};
}
const closeBroker=b=>new Promise((resolve,reject)=>b.server.close(e=>e?reject(e):resolve()));
async function actualChild(l){
 assert.equal(l.id,'c1');assert.equal(l.recipe,'fixed-read');runnerCount++;
 const text=[];
 const proc=spawn(process.execPath,['-e','process.stdout.write('+JSON.stringify(bytes)+')'],{windowsHide:true,stdio:['ignore','pipe','ignore']});
 proc.stdout.on('data',v=>text.push(v)); await once(proc,'spawn');
 assert.ok(Number.isInteger(proc.pid)&&proc.pid>0);
 spawnedId='windows-process:r46-'+String(proc.pid);
 db.prepare("INSERT INTO r45_native_start_test VALUES ('c1','runner-A',3,?,unixepoch())").run(spawnedId);
 const [code]=await once(proc,'close');assert.equal(code,0);
 const actual=createHash('sha256').update(Buffer.concat(text)).digest('hex');assert.equal(actual,sha);
 return {artifactSha256:actual,artifactRef:'test-d1://windows/r45/'+actual};
}
async function run(){
 const root=fs.realpathSync(process.env.TEMP);
 const dir=fs.mkdtempSync(path.join(root,'H24R46Probe-'));
 assert.equal(path.dirname(fs.realpathSync(dir)).toLowerCase(),root.toLowerCase());
 const file=path.join(dir,'ledger.sqlite');
 try{
  db=new DatabaseSync(file);setup(db);
  broker=await newBroker(db);
  const a=makeLoopbackTestPorts({scope:'TEST',url:broker.url,key,signal:new AbortController().signal,now,recipes:{'fixed-read':actualChild},timeoutMs:800});
  assert.equal((await servicePass(a)).state,'reconcile');a.dispose();
  const firstCalls=broker.calls.slice();await closeBroker(broker);broker=null;
  db.close();db=null;
  db=new DatabaseSync(file);const durable=db.prepare("SELECT state,exec_ref FROM h24_step_dispatch_v1 WHERE claim_ref='c1'").get();
  assert.equal(durable.state,'completed');assert.equal(durable.exec_ref,spawnedId);
  assert.equal(db.prepare('SELECT digest FROM r45_proof_test').get().digest,sha);
  broker=await newBroker(db);
  const b=makeLoopbackTestPorts({scope:'TEST',url:broker.url,key,signal:new AbortController().signal,now,recipes:{'fixed-read':actualChild},timeoutMs:800});
  assert.equal((await servicePass(b)).state,'idle');b.dispose();
  assert.equal(brokenAckCount,1);assert.equal(runnerCount,1);assert.deepEqual(broker.calls,['reconcile','receive']);
  assert.deepEqual(firstCalls,['reconcile','receive','authorize','enter','authorize','close']);
  console.log(JSON.stringify({processesWorked:runnerCount,lostAcknowledgements:brokenAckCount,digest:sha,durableState:durable.state,
         firstCalls,readbackCalls:broker.calls,publishableService:false,windowsOSReboot:false}));
 }finally{
  if(broker)await closeBroker(broker);
  if(db)db.close();
  key.fill(0);
  for(const name of ['ledger.sqlite','ledger.sqlite-wal','ledger.sqlite-shm','ledger.sqlite-journal']){
   const p=path.join(dir,name);if(fs.existsSync(p))fs.unlinkSync(p);
  }
  fs.rmdirSync(dir);assert.equal(fs.existsSync(dir),false);console.log('own loopback and temp files cleaned');
 }
}
run().catch(e=>{console.error(e.message);process.exitCode=1;});
