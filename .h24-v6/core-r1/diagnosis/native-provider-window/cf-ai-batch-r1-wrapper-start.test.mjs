import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {inspectBatchWrapperStart} from './cf-ai-batch-r1-wrapper-start.mjs';
const a=JSON.parse(readFileSync(new URL('./cf-ai-batch-r35-native-proof.json',import.meta.url)));
const b=a.submitRun,r=JSON.parse(a.terminal[0].value);
const expected={workflowId:a.isolation.submitWorkflowId,instanceId:'h24-r35-batch-20261209-01',graphVersion:b.versionId,release:a.isolation.release,step:b.steps[0].name};
const receipt={...r,recordedAtMs:a.terminal[0].at_ms};
const fresh=()=>({scope:'TEST',expected,receipt,readback:{...expected,run:structuredClone(b)}});
test('archived native workflow and accepted receipt attest only wrapper start, never AI token start',()=>{
 const x=inspectBatchWrapperStart(fresh());assert.equal(x.state,'wrapper_started');
 assert.equal(x.nativeRef,'workers-ai-batch:'+r.requestId);assert.equal(x.executorStartMs,Date.parse(b.steps[0].start));
 assert.equal(x.providerQueueStatus,'queued');assert.equal(x.modelStartMs,null);
});
test('queued provider receipt alone and workflows initiated outside the pinned graph are not evidence',()=>{
 for(const fix of [i=>i.readback.run=null,i=>i.readback.workflowId='other',i=>i.readback.instanceId='other',i=>i.readback.run.versionId='other',i=>i.scope='LIVE',i=>i.receipt={...i.receipt,status:'complete'}]){
  const i=fresh();fix(i);assert.equal(inspectBatchWrapperStart(i).state,'unverified');
 }
});
test('no fabricated or ambiguous start from time, attempt or evidence divergence',()=>{
 for(const fix of [
  i=>i.receipt={...i.receipt,recordedAtMs:Date.parse(b.end)+6000},
  i=>i.readback.run.steps[0].attempts.push(b.steps[0].attempts[0]),
  i=>i.readback.run.steps[0].output=JSON.stringify({...b.output,requestId:'another'}),
  i=>i.readback.run.steps[0].attempts[0].start=b.queued
 ]){const i=fresh();fix(i);assert.equal(inspectBatchWrapperStart(i).state,'unverified');}
});
