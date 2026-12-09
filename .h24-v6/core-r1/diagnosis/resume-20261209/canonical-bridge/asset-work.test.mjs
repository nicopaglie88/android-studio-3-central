import test from 'node:test';
import assert from 'node:assert/strict';
import {compile,verify} from './asset-work.mjs';
const a={v:1,recipe:'asset-inventory',sourceSha:'c'.repeat(64),claimRef:'secret-claim-not-provider',facts:{stableFiles:19,kitItems:8,commonFiles:3,identicalFiles:0}};
test('request contains only bounded facts and fixed instruction',()=>{
 const x=compile(a,'m'.repeat(32)); assert.ok(x.requests[0].messages[0].content.includes('19'));
 assert.equal(x.requests[0].max_tokens,100); assert.equal(x.requests[0].stream,false);
 assert.ok(!JSON.stringify(x).includes(a.claimRef)); assert.ok(!JSON.stringify(x).includes(a.sourceSha));
});
test('correct compact result is checkable',()=>{
 assert.deepEqual(verify(a,'{"stableOnly":16,"kitOnly":5,"changedCommon":3,"originGate":"manual_review"}'),
 {stableOnly:16,kitOnly:5,changedCommon:3,originGate:'manual_review'});
});
for(const invalid of [
 '{"stableOnly":16,"kitOnly":5,"changedCommon":0,"originGate":"manual_review"}',
 '{"stableOnly":16,"kitOnly":5,"changedCommon":3,"originGate":"ready"}',
 '{"stableOnly":16,"kitOnly":5,"changedCommon":3,"originGate":"manual_review","command":"deploy"}',
 '{"stableOnly":0,"stableOnly":16,"kitOnly":5,"changedCommon":3,"originGate":"manual_review"}',
 '{"stableOnly":16,"kitOnly":5,"changedCommon":3,"originGate":"manual_review"} extra',
]) test('invalid or ambiguous output '+invalid.length,()=>assert.equal(verify(a,invalid),null));
test('no raw source or generic job support',()=>{
 assert.throws(()=>compile({...a,recipe:'android-build'},'m'.repeat(32)));
 assert.throws(()=>compile({...a,facts:{...a.facts,text:'some raw doc'}},'m'.repeat(32)));
});
test('requests JSON schema with exact fields and keeps provider drift rejected',()=>{
 const x=compile(a,'m'.repeat(32)).requests[0];
 assert.equal(x.response_format.type,'json_schema');
 assert.equal(x.response_format.json_schema.additionalProperties,false);
 assert.equal(verify(a,'Here is JSON: {"stableOnly":16,"kitOnly":5,"changedCommon":3,"originGate":"manual_review"}'),null);
});
