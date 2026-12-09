import assert from 'node:assert/strict';
import test from 'node:test';
import {createHash} from 'node:crypto';
import {readFileSync} from 'node:fs';
import {normalizeWorkflowExecution} from './cf-workflow-normalize.mjs';
const a=JSON.parse(readFileSync(new URL('./cf-workflow-terminal-subscriber-receipt.json',import.meta.url),'utf8'));
const c={scope:'TEST',workflowId:a.workflow.id,instanceId:a.instanceId,versionId:a.workflow.version_id,step:a.native.steps[0].name,source:'api',nonce:a.native.output.nonce,receivedAtMs:Date.parse(a.native.queued)-1,returnUntilMs:Date.parse(a.native.end)+5000};
const e={workflowId:c.workflowId,instanceId:c.instanceId,result:a.native};
const run=(result,context=c,ids=e)=>normalizeWorkflowExecution(context,{...ids,result});
test('normalizes native step interval and matches archived digest',()=>{
 const r=run(a.native);
 assert.equal(r.state,'ready');
 assert.equal(r.startedMs,Date.parse(a.native.steps[0].attempts[0].start));
 assert.equal(r.finishedMs,Date.parse(a.native.steps[0].attempts[0].end));
 assert.equal(createHash('sha256').update(r.artifactJson,'utf8').digest('hex'),a.d1Proof.output_sha256);
});
test('rejects version and instance substitution',()=>{
 assert.equal(run(a.native,{...c,versionId:'different'}).state,'invalid');
 assert.equal(run(a.native,c,{...e,instanceId:'other'}).state,'invalid');
});
test('nonterminal and failure states cannot verify',()=>{
 assert.equal(run({...a.native,status:'running'}).state,'pending');
 assert.equal(run({...a.native,status:'errored',success:false}).state,'terminal_failure');
});
test('rejects multiple attempts, timestamps out of sequence and wrong nonce',()=>{
 const s=a.native.steps[0];
 for(const r of [{...a.native,steps:[{...s,attempts:[...s.attempts,...s.attempts]}]},{...a.native,steps:[{...s,start:a.native.queued}]},{...a.native,output:{...a.native.output,nonce:'other'}}])
  assert.equal(run(r).state,'invalid');
});
