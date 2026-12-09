import test from 'node:test';
import assert from 'node:assert/strict';
import {webcrypto} from 'node:crypto';
import {receiveAiBatchReturn} from './cf-ai-batch-r1-return.mjs';
globalThis.crypto??=webcrypto;
const stamp=Date.parse('2026-12-09T01:00Z'), request='8fedc862-84a7-40fa-95b3-651a9a9d67e4';
const params={scope:'TEST',queue:'private-test',account:'account',subscription:'subscription',receipt:{model:'@cf/test/text',requestId:request,externalRef:'private-test-42',claimRef:'claim42',projectId:'pTest',stepId:'step1',fence:2,policyRevision:3,openedAt:stamp-2000,expiresAt:stamp+2000}};
const e={type:'cf.workersAi.model.batch.succeeded',metadata:{eventSchemaVersion:1,accountId:'account',eventSubscriptionId:'subscription',eventTimestamp:new Date(stamp).toISOString()},source:{type:'workersAi.model',modelName:'@cf/test/text'},payload:{requestId:'req-'+request}};
const result=(s='valid private result')=>({responses:[{id:0,success:true,external_reference:'private-test-42',result:{response:s}}]});
const args=(patch={})=>({...params,event:e,queueName:'private-test',now:stamp,...patch});
const ports=(patch={})=>({lookup:async()=>result(),verify:async()=>true,commit:async()=> 'recorded',...patch});
test('canonical verified bytes only after native lookup and acceptance',async()=>{
 const actions=[];const out=await receiveAiBatchReturn(args(),ports({
  lookup:async(q)=>{actions.push('read');assert.deepEqual(q,{model:params.receipt.model,request_id:request});return result();},
  verify:async(p)=>{actions.push('verify');assert.equal(p.artifact,'valid private result');return true;},
  commit:async(p)=>{actions.push('commit');assert.equal(p.receipt.fence,2);assert.equal(p.sha256,'427f48f15916a024cd21092bb51ed46d2333d260da9445b477744100a9c07cb3');return 'recorded';}
 }));assert.deepEqual(actions,['read','verify','commit']);assert.equal(out.state,'recorded_success');assert.equal('dispatch' in out,false);
});
test('foreign event, outside time or absent durable native ID causes no external lookup',async()=>{
 for(const a of [args({scope:'LIVE'}),args({queueName:'elsewhere'}),args({receipt:{...params.receipt,requestId:null}}),args({now:stamp+5000}),args({event:{...e,metadata:{...e.metadata,eventTimestamp:new Date(stamp-10000).toISOString()}}})]){
  const o=await receiveAiBatchReturn(a,ports({lookup:()=>assert.fail('read')}));assert.equal(o.state,'ignored');
 }
});
test('a provider still running can only ask for reconciled readback',async()=>{
 const o=await receiveAiBatchReturn(args(),ports({lookup:async()=>({status:'running'}),commit:()=>assert.fail('commit')}));
 assert.equal(o.state,'pending_readback');
});
test('mere event, foreign item, extra item and bad merited review create no proof',async()=>{
 for(const r of [{status:'completed'}, {responses:[{...result().responses[0],external_reference:'other'}]}, {responses:[...result().responses,...result().responses]}, {responses:[{...result().responses[0],result:{response:'valid',tool_calls:[{}]}}]}]){
  assert.equal((await receiveAiBatchReturn(args(),ports({lookup:async()=>r,commit:()=>assert.fail('commit')}))).state,'unverified');
 }
 assert.equal((await receiveAiBatchReturn(args(),ports({verify:async()=>false,commit:()=>assert.fail('commit')}))).state,'unverified');
});
test('terminal failure requires native failure; it cannot start a successor',async()=>{
 const a=args({event:{...e,type:'cf.workersAi.model.batch.failed'}});
 assert.equal((await receiveAiBatchReturn(a,ports({commit:()=>assert.fail('commit')}))).state,'unverified');
 const o=await receiveAiBatchReturn(a,ports({lookup:async()=>({status:'failed',request_id:request}),verify:()=>assert.fail('verify'),commit:async(p)=>{assert.equal(p.kind,'failure');assert.equal(p.sha256,null);return 'recorded';}}));
 assert.equal(o.state,'recorded_failure');assert.equal('dispatch' in o,false);
});
test('atomic CAS is final for duplicate, conflict and lost response',async()=>{
 for(const [w,state] of [['duplicate','duplicate'],['conflict','conflict'],['stale','reconcile']]){
  assert.equal((await receiveAiBatchReturn(args(),ports({commit:async()=>w}))).state,state);
 }
 assert.equal((await receiveAiBatchReturn(args(),ports({commit:async()=>{throw new Error('IO');}}))).state,'reconcile');
});

const llama='@cf/meta/llama-4-scout-17b-16e-instruct';
const combined=(selected='valid private result')=>({results:[{index:0,success:true,external_reference:'private-test-42',result:{
 model:llama,response:selected,choices:[{index:0,message:{role:'assistant',content:selected,function_call:null,refusal:null}}],
 tool_calls:[],prompt_text:'not persisted',prompt_token_ids:[99],usage:{total_tokens:5}
}}],usage:{neurons:1}});
const llamaArgs=()=>args({receipt:{...params.receipt,model:llama},event:{...e,source:{type:'workersAi.model',modelName:llama}}});
test('native Llama Batch results/index variant correlates both equal body representations',async()=>{
 const x=await receiveAiBatchReturn(llamaArgs(),ports({lookup:async()=>({result:combined()}),commit:async p=>{
   assert.equal(p.artifact,'valid private result');assert.doesNotMatch(JSON.stringify(p),/not persisted|prompt_token_ids|tool_calls/);return 'recorded';}}));
 assert.equal(x.state,'recorded_success');
});
test('a provider-specific envelope does not bypass mismatch, tools, foreign model or merit',async()=>{
 for(const fix of [
  b=>b.responses=[],
  b=>b.results[0].index=1,
  b=>b.results[0].result.model='@cf/other/model',
  b=>b.results[0].result.choices[0].message.content='different',
  b=>b.results[0].result.choices[0].message.function_call={name:'not_allowed'},
  b=>b.results[0].result.tool_calls=[{name:'not_allowed'}]
 ]) {
  const b=combined();fix(b);
  assert.equal((await receiveAiBatchReturn(llamaArgs(),ports({lookup:async()=>b,commit:()=>assert.fail('write')}))).state,'unverified');
 }
 assert.equal((await receiveAiBatchReturn(llamaArgs(),ports({lookup:async()=>combined(),verify:async()=>false,commit:()=>assert.fail('write')}))).state,'unverified');
});
const observedAudit={"object":{"modelStartUtc":null,"providerState":"queued","wrapperStartUtc":"2026-12-09T03:08:32.037Z"},"choice":"{\"wrapperStartUtc\": \"2026-12-09T03:08:32.037Z\", \"modelStartUtc\": null, \"providerState\": \"queued\"}","sha256":"6e41e6ad9c5e98a54fdeacc6bcf6faedf54c7c205f6b2524f814be621862d69e"};
test('real R40 flat structured mirror qualifies only when both representations and independent merit agree',async()=>{
 const b=combined(observedAudit.choice);b.results[0].result.response=observedAudit.object;
 let verified=0;
 const x=await receiveAiBatchReturn(llamaArgs(),ports({lookup:async()=>b,verify:async p=>{verified++;assert.equal(p.sha256,observedAudit.sha256);assert.deepEqual(JSON.parse(p.artifact),observedAudit.object);return true;},commit:async()=> 'recorded'}));
 assert.equal(x.state,'recorded_success');assert.equal(verified,1);
});
test('structured mirrors with mismatches, duplicated keys, nested payloads, or tools fail closed',async()=>{
 for(const fix of [
  b=>b.results[0].result.choices[0].message.content='{"providerState":"running","wrapperStartUtc":"2026-12-09T03:08:32.037Z","modelStartUtc":null}',
  b=>b.results[0].result.choices[0].message.content='{"providerState":"running","wrapperStartUtc":"2026-12-09T03:08:32.037Z","modelStartUtc":null,"providerState":"queued"}',
  b=>b.results[0].result.response={wrapperStartUtc:{},providerState:'queued',modelStartUtc:null},
  b=>b.results[0].result.tool_calls=[{name:'not_allowed'}]
 ]) {
  const b=combined(observedAudit.choice);b.results[0].result.response=observedAudit.object;fix(b);
  assert.equal((await receiveAiBatchReturn(llamaArgs(),ports({lookup:async()=>b,commit:()=>assert.fail('write')}))).state,'unverified');
 }
});