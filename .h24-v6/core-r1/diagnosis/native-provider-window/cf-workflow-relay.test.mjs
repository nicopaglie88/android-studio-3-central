import assert from 'node:assert/strict';
import test from 'node:test';
import {makeWorkflowRelay} from './cf-workflow-relay.mjs';
const eq=assert.equal,relay=makeWorkflowRelay({scope:'TEST',queue:'core-q'});
const cases=[
 ['start sends only a watch for the same recorded claim',async ()=>{
  const x=fx();eq((await relay('core-q',{kind:'start',claimRef:'c1'},x.p)).state,'watch_requested');
  eq(JSON.stringify(x.calls),JSON.stringify([['start','c1'],['send',{kind:'watch',claimRef:'c1'}]]));
 }],
 ['verified native terminal reserves once and sends the next exact claim',async ()=>{
  const x=fx();eq((await relay('core-q',{kind:'watch',claimRef:'c1'},x.p)).state,'next_requested');
  eq(JSON.stringify(x.calls),JSON.stringify([['waitTerminal','c1'],['finish','c1'],['next','c1'],['send',{kind:'start',claimRef:'c2'}]]));
 }],
 ['forged queue content cannot inject a decision or skip native terminal',async ()=>{
  for(const [q,body] of [['other',{kind:'watch',claimRef:'c1'}],['core-q',{kind:'watch',claimRef:'c1',decision:1}],['core-q',{kind:'complete',claimRef:'c1'}]]){
   const x=fx();eq((await relay(q,body,x.p)).state,'ignored');eq(x.calls.length,0);
  }
  const x=fx({waitTerminal:async()=>({state:'pending'})});eq((await relay('core-q',{kind:'watch',claimRef:'c1'},x.p)).state,'reconcile');eq(x.calls.some(([k])=>k==='finish'),false);
 }],
 ['duplicate terminal event cannot request a second successor',async ()=>{
  const x=fx({finish:async()=>({state:'already_recorded'})});eq((await relay('core-q',{kind:'watch',claimRef:'c1'},x.p)).state,'already_recorded');eq(x.calls.some(([k])=>k==='next'),false);
 }],
 ['unknown queue send leaves the accepted claim for existing reconciliation',async ()=>{
  const x=fx({send:async()=>{throw Error('timeout')}});const r=await relay('core-q',{kind:'start',claimRef:'c1'},x.p);
  eq(r.state,'reconcile');eq(x.calls.filter(([k])=>k==='start').length,1);eq(x.calls.filter(([k])=>k==='send').length,1);
 }],
 ['paused or stale DB decision cannot create next even on native terminal',async ()=>{
  const x=fx({next:async()=>({state:'not_admitted'})});
  eq((await relay('core-q',{kind:'watch',claimRef:'c1'},x.p)).state,'no_successor');
  eq(x.calls.some(([k])=>k==='send'),false);
 }]
];
function fx(over={}){
 const calls=[];
 const p={start:async()=>({state:'accepted'}),waitTerminal:async()=>({state:'terminal',claimRef:'c1'}),finish:async()=>({state:'verified'}),next:async()=>({state:'reserved',claimRef:'c2'}),send:async()=>true,...over};
 return {p:Object.fromEntries(Object.entries(p).map(([k,f])=>[k,(...x)=>(calls.push([k,...x]),f(...x))])),calls};
}

for(const [name,fn] of cases)test(name,fn);
