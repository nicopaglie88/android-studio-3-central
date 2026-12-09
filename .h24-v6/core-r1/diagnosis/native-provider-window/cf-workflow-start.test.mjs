import assert from 'node:assert/strict';
import test from 'node:test';
import {makeWorkflowStart} from './cf-workflow-start.mjs';
const eq=assert.equal,run=makeWorkflowStart({scope:'TEST'});
const admission={claimRef:'claim1',state:'reserved',project:'project-one',step:'step-one',planRevision:7,policyRevision:2,source:'private-a',decision:42,request:'request-a',recipient:'workflow-eu',workflowId:'workflow-a',version:'version-a',instanceId:'h24-c1',nonce:'f'.repeat(32),recipeSha:'a'.repeat(64),zeroCost:true,quotaVerified:true,expiresAt:200};
const native={instanceId:admission.instanceId,workflowId:admission.workflowId,version:admission.version,nonce:admission.nonce,recipeSha:admission.recipeSha,status:'queued'};
function fx(a=admission,over={}){
 const calls=[];
 const p={now:()=>100,read:async()=>a,fence:async()=>({...a,state:'entered'}),current:async()=>({...a,state:'entered'}),submit:async()=>native,lookup:async()=>native,receipt:async()=>({...native,claimRef:a.claimRef,watchPending:true}),...over};
 return {p:Object.fromEntries(Object.entries(p).map(([k,f])=>[k,(...x)=>(calls.push([k,...x]),f(...x))])),calls};
}
const tests=[
 ['new guarded claim submits once and persists receipt/outbox',async()=>{
   const x=fx();const r=await run('claim1',x.p); eq(r.state,'accepted');
   eq(x.calls.filter(([k])=>k==='submit'||k==='receipt').length,2);
   eq(x.calls.find(([k])=>k==='submit')[1].project,undefined);
 }],
 ['an already entered claim reconciles only and never resubmits',async()=>{
   const x=fx({...admission,state:'entered'});eq((await run('claim1',x.p)).state,'accepted');
   eq(x.calls.some(([k])=>k==='submit'||k==='fence'),false);
 }],
 ['unknown provider does not become a launch or schedule replay',async()=>{
   const x=fx(admission,{submit:async()=>{throw Error('timeout')}});
   eq((await run('claim1',x.p)).state,'reconcile');
   eq(x.calls.filter(([k])=>k==='submit').length,1);
   eq(x.calls.some(([k])=>k==='receipt'),false);
 }],
 ['quota stale, untrusted scope or policy changed at last barrier fail closed',async()=>{
   const cases=[fx({...admission,zeroCost:false}),fx({...admission,expiresAt:100}),fx(admission,{current:async()=>({...admission,state:'entered',decision:99})})];
   for(const x of cases){eq((await run('claim1',x.p)).state==='accepted',false);eq(x.calls.some(([k])=>k==='submit'),false);}
 }],
 ['version mismatch and missing atomic watch do not count as accepted',async()=>{
   for(const x of [fx(admission,{submit:async()=>({...native,version:'other'})}),fx(admission,{receipt:async()=>({...native,claimRef:'claim1',watchPending:false})})]){
    eq((await run('claim1',x.p)).state,'reconcile');
   }
 }],
 ['a receipt already persisted is historical, not a second start',async()=>{
  const x=fx({...admission,state:'submitted'});eq((await run('claim1',x.p)).state,'already_recorded');
  eq(x.calls.some(([k])=>k==='submit'||k==='receipt'),false);
 }],
 ['a loser at the fence gets no provider effect',async()=>{
  const x=fx(admission,{fence:async()=>null});eq((await run('claim1',x.p)).state,'reconcile');
  eq(x.calls.some(([k])=>k==='submit'),false);
 }]
];

for(const [name,fn] of tests)test(name,fn);
