import assert from 'node:assert/strict';
import test from 'node:test';
import { makeTestConsumer } from './consume.mjs';
const approved={approved:true,causeClaim:'C1',project:'P',task:'T',revision:1,policyRevision:2,decisionId:11,deadline:9999999999};
function simulate({write='empty',read={next_claim:'C2'},catalog=approved}={}){
 let writes=0,reads=0;
 const db={prepare(sql){return {bind(){return {async first(){
  if(sql.startsWith('INSERT')){writes++;if(write==='error')throw Error('response lost');return null;}
  reads++; if(read instanceof Error)throw read;return read;
 }}}}}};
 return {take:makeTestConsumer({db,scope:'TEST',catalog:{preflight:async()=>catalog}}),counts:()=>[writes,reads]};
}
test('recover the same reserved claim after the insert response is lost', async()=>{
 const x=simulate({write:'error'});assert.deepEqual(await x.take('C1'),{state:'reserved',claimRef:'C2'});assert.deepEqual(x.counts(),[1,1]);
});
test('recover an existing reservation on redelivery without a second successful insert',async()=>{
 const x=simulate();assert.deepEqual(await x.take('C1'),{state:'reserved',claimRef:'C2'});assert.deepEqual(x.counts(),[1,1]);
});
test('propagate uncertainty if the original write failed and no eligible row is found',async()=>{
 const x=simulate({write:'error',read:null});await assert.rejects(x.take('C1'),/response lost/);
});
test('do not read or reserve after the current verified preflight refuses',async()=>{
 const x=simulate({catalog:{...approved,approved:false}});assert.deepEqual(await x.take('C1'),{state:'pending'});assert.deepEqual(x.counts(),[0,0]);
});
