import assert from 'node:assert/strict';
import test from 'node:test';
import {makeWorkflowFinish} from './cf-workflow-finish.mjs';
const eq=assert.equal,run=makeWorkflowFinish({scope:'TEST'});
const id={workflowId:'wf-logical',instanceId:'h24-c1',versionId:'release-a',step:'s',nonce:'f'.repeat(32),source:'binding',receivedAtMs:1000,returnUntilMs:5000};
const p0={claimRef:'claim1',state:'submitted',watch:'pending',recipeSha:'a'.repeat(64),expected:id};
const result={state:'ready',workflowId:id.workflowId,instanceId:id.instanceId,versionId:id.versionId,startedMs:1200,finishedMs:1300,terminalMs:1400,artifactJson:'{"nonce":"proof"}'};
const sha='c'.repeat(64);
function fx(over={}){
 const calls=[];
 const p={read:async()=>p0,readNative:async()=>({}),normalize:()=>result,digest:async()=>sha,
 verify:async()=>({ok:true,ref:'artifact:1',sha256:sha}),close:async()=>({state:'verified',claimRef:'claim1',instanceId:id.instanceId,sha256:sha,watch:'acknowledged'}),...over};
 return {p:Object.fromEntries(Object.entries(p).map(([k,f])=>[k,(...x)=>(calls.push([k,...x]),f(...x))])),calls};
}
const tests=[
 ['verified byte digest and exact attestation close and acknowledge once',async()=>{
   const x=fx();eq((await run('claim1',x.p)).state,'verified');eq(x.calls.filter(([k])=>k==='close').length,1);
   eq(x.calls.find(([k])=>k==='close')[1].startedMs,1200);
 }],
 ['an already acknowledged watch is historical and never rereads the provider',async()=>{
   const x=fx({read:async()=>({...p0,watch:'acknowledged'})});eq((await run('claim1',x.p)).state,'already_recorded');eq(x.calls.length,1);
 }],
 ['bad native proof or merited artefact digest mismatch cannot write',async()=>{
   const cases=[fx({normalize:()=>({...result,versionId:'foreign'})}),fx({verify:async()=>({ok:true,ref:'artifact:1',sha256:'f'.repeat(64)})})];
   for(const x of cases){eq((await run('claim1',x.p)).state,'unverified');eq(x.calls.some(([k])=>k==='close'),false);}
 }],
 ['pending is not a terminal result',async()=>{
   const x=fx({normalize:()=>({state:'pending'})});eq((await run('claim1',x.p)).state,'pending');eq(x.calls.some(([k])=>k==='close'),false);
 }],
 ['failure must not close the verified lane',async()=>{
   const x=fx({normalize:()=>({state:'terminal_failure'})});eq((await run('claim1',x.p)).state,'terminal_failure');eq(x.calls.some(([k])=>k==='close'),false);
 }],
 ['wrong receipt and unanswered write stay uncertain',async()=>{
   for(const x of [fx({close:async()=>({state:'verified',claimRef:'other',instanceId:id.instanceId,sha256:sha,watch:'acknowledged'})}),fx({close:async()=>{throw Error('timeout')}})])
    eq((await run('claim1',x.p)).state,'reconcile');
 }]
];
for(const [name,fn] of tests)test(name,fn);
