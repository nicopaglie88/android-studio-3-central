import {receiveAiTerminal} from './cf-ai-terminal.mjs';
import test from 'node:test';
import assert from 'node:assert/strict';
const now=1800000000000, id='d4f7b02a-9b26-48b2-bca9-4adad395bb03';
const model='@cf/meta/llama-3.3-70b-instruct-fp8-fast', item='h24-abcdef0123456789abcdef0123456789';
const cfg={scope:'TEST',queue:'ai-return',account:'account',subscription:'sub',model};
const event={type:'cf.workersAi.model.batch.succeeded',source:{type:'workersAi.model',modelName:model},metadata:{eventTimestamp:new Date(now-50).toISOString(),accountId:'account',eventSubscriptionId:'sub',eventSchemaVersion:1},payload:{requestId:'req-'+id}};
const report={responses:[{id:0,success:true,external_reference:item,result:{response:'verified finding'}}]};
const record={state:'entered',claim:'claim',item,model,requestId:null,enteredAt:now-1000,returnUntil:now+1000,proofGate:'contract'};
function context(over={}){
 const calls=[];
 const p={now:()=>now,lookup:async()=>report,get:async()=>record,verify:async()=>({ok:true,ref:'artifact:1'}),finish:async()=>({state:'verified',claim:'claim',requestId:id}),...over};
 return {calls,p:Object.fromEntries(Object.entries(p).map(([k,f])=>[k,(...x)=>{calls.push([k,...x]);return f(...x)}]))};
}
test('checks queue and subscription before performing an authenticated read',async()=>{
 const x=context();
 assert.equal((await receiveAiTerminal(cfg,'other',event,x.p)).state,'ignored');
 assert.equal((await receiveAiTerminal(cfg,'ai-return',{...event,metadata:{...event.metadata,eventSubscriptionId:'other'}},x.p)).state,'ignored');
 assert.equal(x.calls.some(([op])=>op==='lookup'),false);
});
test('recovers a lost receipt only from an authenticated terminal response and exact unambiguous entered claim',async()=>{
 const x=context();
 assert.equal((await receiveAiTerminal(cfg,'ai-return',event,x.p)).state,'verified');
 const v=x.calls.find(([k])=>k==='finish')[1];
 assert.equal(v.requestId,id);assert.equal(v.item,item);assert.match(v.digest,/^[a-f0-9]{64}$/);assert.equal(v.ref,'artifact:1');
});
test('different provider receipt, stale event or ambiguous ledger never commits',async()=>{
 for(const r of [{...record,requestId:'foreign'},{...record,enteredAt:now},[record,record],{...record,proofGate:''}]){
  const x=context({get:async()=>r});
  assert.equal((await receiveAiTerminal(cfg,'ai-return',event,x.p)).state,'unverified');
  assert.equal(x.calls.some(([op])=>op==='finish'),false);
 }
});
test('terminal output cannot authorize a successor if its merits fail',async()=>{
 const x=context({verify:async()=>({ok:false})});
 assert.equal((await receiveAiTerminal(cfg,'ai-return',event,x.p)).state,'unverified');
 assert.equal(x.calls.some(([op])=>op==='finish'),false);
});
test('replays are checked atomically and uncertainty does not appear verified',async()=>{
 for(const state of ['duplicate','conflict','reconcile']){
  const x=context({finish:async()=>({state,claim:'claim',requestId:id})});
  assert.equal((await receiveAiTerminal(cfg,'ai-return',event,x.p)).state,state);
 }
 const x=context({finish:async()=>({state:'verified',claim:'other',requestId:id})});
 assert.equal((await receiveAiTerminal(cfg,'ai-return',event,x.p)).state,'reconcile');
});
test('nonterminal and failure notifications cannot verify an artifact or dispatch next',async()=>{
 const x=context({lookup:async()=>({status:'running'})});
 assert.equal((await receiveAiTerminal(cfg,'ai-return',event,x.p)).state,'retry');
 assert.equal((await receiveAiTerminal(cfg,'ai-return',{...event,type:'cf.workersAi.model.batch.failed'},x.p)).state,'failure_reconcile');
 assert.equal(x.calls.some(([op])=>op==='finish'||op==='verify'),false);
});
test('contradictory status and an expired return horizon cannot close a result',async()=>{
 for(const x of [context({lookup:async()=>({...report,status:'failed'})}),context({get:async()=>({...record,returnUntil:now-51})})]){
  assert.equal((await receiveAiTerminal(cfg,'ai-return',event,x.p)).state,'unverified');
  assert.equal(x.calls.some(([op])=>op==='finish'),false);
 }
});
