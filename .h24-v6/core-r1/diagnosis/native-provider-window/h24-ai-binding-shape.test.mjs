import test from 'node:test';
import assert from 'node:assert/strict';
import { classify } from './h24-ai-binding-shape.mjs';
test('standard envelope verifies only expected result without copying content',async()=>{
 const v=await classify({response:'RECONCILE',usage:{total_tokens:38}});
 assert.deepEqual(v,{kind:'response_string',checked:true,characters:9,tokens:38}); 
});
test('unknown contents retained only as boolean and lengths',async()=>{
 const v=await classify({response:'sensitive',usage:{}});
 assert.equal(v.checked,false); assert.doesNotMatch(JSON.stringify(v),/sensitive/);
});
test('choices shape and refusal on tools',async()=>{
 assert.equal((await classify({choices:[{message:{content:'RECONCILE'}}]})).kind,'choices_string');
 assert.equal((await classify({choices:[{message:{content:'RECONCILE',tool_calls:[{}]}}]})).checked,false);
});
test('JSON Response only; no streaming content exposed',async()=>{
 assert.equal((await classify(Response.json({response:'RECONCILE'}))).kind,'body/response_string');
 assert.equal((await classify(new Response('data: RECONCILE',{headers:{'content-type':'text/event-stream'}}))).kind,'body_mime_rejected');
 assert.equal((await classify(Response.json({response:'s'.repeat(2500)}))).kind,'body_exceeds_limit');
});
test('shape failure never accepts text, tools or empty unknown',async()=>{
 for(const a of [null,undefined,'RECONCILE',{response:{unexpected:'RECONCILE'}},{response:'RECONCILE',tool_calls:[{}]},{response:'s'.repeat(100)}, {response:'RECONCILE',result:{}}]){
  assert.equal((await classify(a)).checked,false);
 }
});
