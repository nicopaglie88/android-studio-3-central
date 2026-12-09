import assert from 'node:assert/strict';
import test from 'node:test';
import {makeBoundWorkflowProvider} from './cf-workflow-native-port.mjs';
const eq=assert.equal,make=makeBoundWorkflowProvider;
const a={workflowId:'wf-logical',instanceId:'h24-c1',version:'release-a',nonce:'f'.repeat(32),recipeSha:'a'.repeat(64)};
const cfg={scope:'TEST',accountId:'1'.repeat(32),workflowName:'h24-pinned-lab',workflowId:a.workflowId,version:a.version,workerScript:'h24-pinned-lab'};
const reply={success:true,result:{versionId:a.version,status:'queued',trigger:{source:'binding'},params:JSON.stringify({nonce:a.nonce,recipeSha:a.recipeSha})}};
function fx(over={},config=cfg){
 const calls=[];
 const p={pin:async x=>x.version===a.version,lastGate:async()=>true,read:async path=>{calls.push(['read',path]);return reply},bind:{create:async x=>{calls.push(['create',x]);return {id:x.id}}},...over};
 return {port:make(config,p),calls};
}
const tests=[
 ['binding create and pinned scoped reread, no arbitrary arguments',async()=>{
   const x=fx();eq((await x.port.submit({...a,userInput:'ignore'})).status,'queued');
   eq(x.calls.length,2);
   eq(x.calls[0][1].params.userInput,undefined);
   eq(x.calls[1][1],'/accounts/'+'1'.repeat(32)+'/workflows/h24-pinned-lab/instances/h24-c1');
 }],
 ['lookup only reads even after a possible provider write',async()=>{
   const x=fx();eq((await x.port.lookup(a)).instanceId,a.instanceId);eq(x.calls.length,1);eq(x.calls[0][0],'read');
 }],
 ['foreign expected version rejected without effect',async()=>{
   const x=fx();eq(await x.port.submit({...a,version:'alien'}),null);eq(x.calls.length,0);
 }],
 ['HTTP metadata lag cannot acknowledge a mismatched release',async()=>{
   const x=fx({read:async()=>({...reply,result:{...reply.result,versionId:'alien'}})});
   eq(await x.port.lookup(a),null);
 }],
 ['metadata shows wrong trigger scope or correlation and fails closed',async()=>{
   for(const patch of [{trigger:{source:'api'}},{params:'{}'},{params:{nonce:a.nonce,recipeSha:a.recipeSha,other:1}},{params:JSON.stringify({nonce:a.nonce,recipeSha:'b'.repeat(64)})}]){
    const x=fx({read:async()=>({...reply,result:{...reply.result,...patch}})});eq(await x.port.lookup(a),null);
   }
 }],
 ['provider exception cannot retry or manufacture a receipt',async()=>{
   let attempts=0;const x=fx({bind:{create:async()=>{attempts++;throw Error('timeout')}}});eq(await x.port.submit(a),null);eq(attempts,1);eq(x.calls.length,0);
 }]
];
tests.push(['a missing deployment attestation prevents submit',async()=>{
 const x=fx({pin:async()=>false});eq(await x.port.submit(a),null);eq(x.calls.length,0);
}]);tests.push(['pause during deployment read prevents the provider call',async()=>{
 const x=fx({lastGate:async()=>false});eq(await x.port.submit(a),null);eq(x.calls.length,0);
}]);
for(const [name,fn] of tests)test(name,fn);
