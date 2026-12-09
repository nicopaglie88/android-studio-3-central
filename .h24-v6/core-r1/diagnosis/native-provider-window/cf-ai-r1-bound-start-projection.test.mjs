import test from 'node:test';
import assert from 'node:assert/strict';
import {projectBoundBatchStart, verifyClockAudit} from './cf-ai-r1-bound-start-projection.mjs';
import {inspectBatchWrapperStart} from './cf-ai-batch-r1-wrapper-start.mjs';
const requestId='abcdef-123456789-abcdef',nonce='a'.repeat(32),recipeSha='b'.repeat(64),release='release',at=1780000000000;
const e={workflowId:'workflow',instanceId:'instance-r40',graphVersion:'pinned-graph',release,step:'one controlled batch-1'};
const c={scope:'TEST',expected:e,nonce,recipeSha,openedAt:at-1000,returnBefore:at+6000}; 
const receipt={requestId,workerRelease:release,status:'queued',recordedAtMs:at+250};
const output={requestId,workerReleaseId:release,nonce,recipeSha,oneBatch:true,cap:70};
const events=()=>[
 {instanceId:e.instanceId,eventId:1,type:'workflow_started',timestamp:at,params:{nonce,recipeSha}},
 {instanceId:e.instanceId,eventId:2,type:'attempt_started',timestamp:at+100,stepName:e.step,attempt:1},
 {instanceId:e.instanceId,eventId:3,type:'attempt_completed',timestamp:at+500,stepName:e.step,attempt:1,output},
 {instanceId:e.instanceId,eventId:4,type:'workflow_completed',timestamp:at+550,output},
];
test('private Workflow stream attests wrapper start without claiming queue or model start',()=>{
 const s=projectBoundBatchStart(c,receipt,events());
 assert.equal(s.state,'observed'); assert.equal(s.readback.run.queued,null);
 const p=inspectBatchWrapperStart({scope:'TEST',expected:e,receipt,readback:s.readback});
 assert.equal(p.state,'wrapper_started');assert.equal(p.executorStartMs,at+100);assert.equal(p.modelStartMs,null);
});
test('a pinned ledger refuses wrong nonce, release or divergent completed attempt',()=>{
 for(const fix of [x=>x[0].params.nonce='bad',x=>x[3].output={...output,workerReleaseId:'bad'},x=>x[2].output={...output,requestId:'another'}]){
  const list=events();fix(list);assert.equal(projectBoundBatchStart(c,receipt,list).state,'invalid');
 }
 assert.equal(projectBoundBatchStart(c,receipt,events().slice(0,3)).state,'pending');
});
test('clock-audit artifact rejects synthetic inference timestamps, extras, and bad state',()=>{
 const audit={wrapperStartUtc:'2026-12-09T03:08:32.037Z',modelStartUtc:null,providerState:'queued'};
 assert.equal(verifyClockAudit(JSON.stringify(audit)),true);
 for(const x of [{...audit,modelStartUtc:audit.wrapperStartUtc},{...audit,providerState:'running'},{...audit,next:'launch'}])
 assert.equal(verifyClockAudit(JSON.stringify(x)),false);
});