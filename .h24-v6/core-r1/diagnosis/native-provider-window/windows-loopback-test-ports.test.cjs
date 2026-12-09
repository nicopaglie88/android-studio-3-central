const {makeLoopbackTestPorts}=require('./windows-loopback-test-ports.cjs');
const {servicePass}=require('./windows-supervisor.cjs');
const test=require('node:test');
const assert=require('node:assert/strict');
const http=require('node:http');
const {randomBytes,createHmac}=require('node:crypto');
const {once}=require('node:events');
const signed=(key,v)=>createHmac('sha256',key).update(v).digest('hex');
const lease={project:'p',step:'s',revision:1,policyRevision:1,recipe:'SPOT_VERIFY',base:'a'.repeat(64),fence:3,id:'local-lease',expiresAt:200,sourceRef:'registered-local-source',requestKey:'scope/task/1',decisionId:12};
const artifact={artifactSha256:'c'.repeat(64),artifactRef:'local-only-artifact'};
async function fixture(t,expect){
 const key=randomBytes(32),calls=[];
 const server=http.createServer(async(req,res)=>{
  let bytes='';for await(const s of req)bytes+=s.toString('utf8');
  assert.equal(req.method,'POST');assert.equal(req.url,'/r1-test-broker');
  assert.equal(req.headers['x-h24-auth'],signed(key,bytes));
  const packet=JSON.parse(bytes);calls.push(packet.op);
  const p=expect(packet);if(p==='no-response')return;
  const raw=JSON.stringify({nonce:packet.nonce,op:packet.op,result:p.result});
  res.setHeader('content-type','application/json');res.setHeader('x-h24-auth',p.invalid?'0'.repeat(64):signed(key,raw));res.end(raw);
 });
 server.listen(0,'127.0.0.1');await once(server,'listening');
 t.after(()=>new Promise(resolve=>server.close(resolve)));
 return {key,url:'http://127.0.0.1:'+server.address().port,calls};
}
test('real Windows loopback sockets attest six operations and one local allowlisted effect',async(t)=>{
 const f=await fixture(t,({op,args})=>{
  if(op==='reconcile')return {result:{state:'idle',authoritative:true}};
  if(op==='receive')return {result:{state:'leased',authoritative:true,lease}};
  if(op==='authorize')return {result:{...lease,active:true,zeroExtraSpend:true,leaseWindowEnd:199}};
  if(op==='enter')return {result:{id:lease.id,fence:3,state:'entered'}};
  assert.equal(op,'close');assert.equal(args.lease.id,lease.id);assert.equal(args.proof.artifactRef,artifact.artifactRef);
  return {result:{id:lease.id,fence:3,state:'verified',...artifact}};
 });
 let effects=0;
 const p=makeLoopbackTestPorts({...f,scope:'TEST',signal:new AbortController().signal,now:()=>100,recipes:{SPOT_VERIFY:async()=>{effects++;return artifact;}}});
 assert.equal((await servicePass(p)).state,'verified');assert.equal(effects,1);
 assert.deepEqual(f.calls,['reconcile','receive','authorize','enter','authorize','close']);
});
test('wrong HMAC and scope do not allow any lease or local effect',async(t)=>{
 const f=await fixture(t,()=>({result:{state:'idle',authoritative:true},invalid:true}));
 const a={...f,scope:'TEST',signal:new AbortController().signal,now:()=>100,recipes:{}};
 assert.throws(()=>makeLoopbackTestPorts({...a,scope:'LIVE'}));
 for(const url of ['http://localhost:80','https://127.0.0.1:80','http://127.0.0.1:80/escape','http://127.0.0.2:1'])
  assert.throws(()=>makeLoopbackTestPorts({...a,url}));
 const p=makeLoopbackTestPorts(a);assert.equal((await servicePass(p)).state,'reconcile');assert.deepEqual(f.calls,['reconcile']);
});
test('lost reply is bounded and not retried; caller may later reconcile',async(t)=>{
 const f=await fixture(t,()=>'no-response');
 const p=makeLoopbackTestPorts({...f,scope:'TEST',signal:new AbortController().signal,now:()=>100,recipes:{},timeoutMs:200});
 assert.equal((await servicePass(p)).state,'reconcile');assert.deepEqual(f.calls,['reconcile']);
});
test('validly signed but uncorrelated reply cannot be applied to a different operation',async(t)=>{
 const key=randomBytes(32);let attempted=0;
 const server=http.createServer(async(req,res)=>{
  attempted++;let bytes='';for await(const s of req)bytes+=s.toString('utf8');
  const packet=JSON.parse(bytes);
  const raw=JSON.stringify({nonce:packet.nonce,op:'receive',result:{state:'idle',authoritative:true}});
  res.setHeader('content-type','application/json');res.setHeader('x-h24-auth',signed(key,raw));res.end(raw);
 });
 server.listen(0,'127.0.0.1');await once(server,'listening');t.after(()=>new Promise(r=>server.close(r)));
 const p=makeLoopbackTestPorts({scope:'TEST',url:'http://127.0.0.1:'+server.address().port,key,signal:new AbortController().signal,now:()=>100,recipes:{}});
 assert.equal((await servicePass(p)).state,'reconcile');assert.equal(attempted,1);
});

test('lost terminal response records a real transport uncertainty; a fresh supervisor does not duplicate the effect',async(t)=>{
 let closed=false,effects=0;
 const f=await fixture(t,({op,args})=>{
  if(op==='reconcile')return {result:{state:'idle',authoritative:true}};
  if(op==='receive')return {result:closed?{state:'empty',authoritative:true}:{state:'leased',authoritative:true,lease}};
  if(op==='authorize')return {result:{...lease,active:true,zeroExtraSpend:true,leaseWindowEnd:199}};
  if(op==='enter')return {result:{id:lease.id,fence:3,state:'entered'}};
  assert.equal(op,'close');assert.equal(args.proof.artifactSha256,artifact.artifactSha256);
  closed=true;return 'no-response';
 });
 const options={...f,scope:'TEST',signal:new AbortController().signal,now:()=>100,recipes:{SPOT_VERIFY:async()=>{effects++;return artifact;}},timeoutMs:220};
 const first=makeLoopbackTestPorts(options);
 assert.equal((await servicePass(first)).state,'reconcile');first.dispose();
 const restarted=makeLoopbackTestPorts(options);
 assert.equal((await servicePass(restarted)).state,'idle');restarted.dispose();
 assert.deepEqual(f.calls,['reconcile','receive','authorize','enter','authorize','close','reconcile','receive']);
 assert.equal(effects,1);assert.equal(closed,true);
});

