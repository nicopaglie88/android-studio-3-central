import assert from 'node:assert/strict';
import test from 'node:test';
import {decodeBoundedAiReview as parse} from './cf-workflow-ai-review-decode.mjs';
const sample='{"decision":"KEEP_DISARMED","priority":"RECONCILE_CURRENT_REVISION","check":"Confirm current policy on each candidate."}';
const cases=[
 ['known text API result accepted',async()=>assert.equal((await parse({response:sample})).state,'decoded')],
 ['documented enveloped chat or JSON-mode result accepted',async()=>{
   assert.equal((await parse({success:true,result:{choices:[{message:{content:sample}}]}})).state,'decoded');
   assert.equal((await parse({response:JSON.parse(sample)})).state,'decoded');
 }],
 ['bounded JSON Response accepted without misreading streams',async()=>{
   assert.equal((await parse(new Response(JSON.stringify({result:{response:sample}}),{headers:{'Content-Type':'application/json'}}))).state,'decoded');
 }],
 ['oversize, provider error and wrong content type rejected',async()=>{
   assert.notEqual((await parse({response:'x'.repeat(12000)})).state,'decoded');
   assert.notEqual((await parse({success:false,response:sample})).state,'decoded');
   assert.notEqual((await parse(new Response(sample,{headers:{'Content-Type':'text/event-stream'}}))).state,'decoded');
 }],
 ['tool call and extra fields rejected rather than adopted as instructions',async()=>{
   assert.notEqual((await parse({choices:[{message:{content:sample,tool_calls:[{name:'bad'}]}}]})).state,'decoded');
   assert.notEqual((await parse({response:{...JSON.parse(sample),execute:'command'}})).state,'decoded');
 }]
];
for(const [n,f] of cases)test(n,f);
