import assert from 'node:assert/strict';
import test from 'node:test';
import {normalizeBoundWorkflowEvents as normalize} from './cf-workflow-binding-events.mjs';
const eq=assert.equal;
const c={scope:'TEST',instanceId:'run-1',releaseId:'11111111-2222-4333-8444-555555555555',step:'verify-1',nonce:'f'.repeat(32),recipeSha:'a'.repeat(64),openedAt:1796000000000,returnBefore:1796000005000};
const base=[
 {type:'workflow_started',eventId:1,timestamp:1796000000100,params:{nonce:c.nonce,recipeSha:c.recipeSha}},
 {type:'attempt_started',eventId:2,timestamp:1796000000120,stepName:c.step,attempt:1},
 {type:'attempt_completed',eventId:3,timestamp:1796000000180,stepName:c.step,attempt:1},
 {type:'workflow_completed',eventId:4,timestamp:1796000000200,output:{nonce:c.nonce,recipeSha:c.recipeSha,workerReleaseId:c.releaseId,result:{fixture:1}}}
].map(x=>({...x,instanceId:'run-1'}));
const t=[
 ['exact authenticated envelope produces worker-release attestation, not graph version',()=>{const r=normalize(c,base);eq(r.state,'ready');eq(r.startedMs,1796000000120);eq(r.workflowVersionId,undefined);}],
 ['native duplicate retained events are idempotent',()=>eq(normalize(c,[...base,base[3]]).state,'ready')],
 ['conflicting event id and nonce fail closed',()=>{
   eq(normalize(c,[...base,{...base[3],timestamp:1796000000201}]).state,'invalid');
   eq(normalize(c,[{...base[0],params:{nonce:'foreign',recipeSha:c.recipeSha}},...base.slice(1)]).state,'invalid');
 }],
 ['wrong Worker release cannot verify',()=>eq(normalize(c,[...base.slice(0,3),{...base[3],output:{...base[3].output,workerReleaseId:'other'}}]).state,'invalid')],
 ['missing attempt, second attempt or ended after cutoff fail closed',()=>{
   eq(normalize(c,[base[0],base[2],base[3]]).state,'invalid');
   eq(normalize(c,[...base,{...base[1],eventId:5,attempt:2}]).state,'invalid');
   eq(normalize(c,[...base.slice(0,3),{...base[3],timestamp:c.returnBefore+1}]).state,'invalid');
 }],
 ['nonterminal status and reported failure do not fill evidence',()=>{
   eq(normalize(c,base.slice(0,2)).state,'pending');
   eq(normalize(c,[...base.slice(0,3),{...base[3],type:'workflow_errored'}]).state,'terminal_failure');
 }]
];

for(const [name,fn] of t)test(name,fn);
