import {test} from 'node:test';
import assert from 'node:assert/strict';
import {handleBatchMessage} from './cf-ai-lab.mjs';

const c={account:'a',subscription:'s',model:'m',request:'id-1',item:'ref-1',queue:'q',expiresAt:3000};
const e={type:'cf.workersAi.model.batch.succeeded',source:{type:'workersAi.model',modelName:'m'},payload:{requestId:'id-1'},metadata:{accountId:'a',eventSubscriptionId:'s',eventSchemaVersion:1,eventTimestamp:'1970-01-01T00:00:02.000Z'}};
const good={responses:[{id:0,success:true,external_reference:'ref-1',result:{response:'un esito reale'}}]};
test('reject foreign transport, receipt or expiry before touching the provider',async()=>{
 for(const [setting,event,now] of [[{...c,queue:'wrong'},e,2000],[c,{...e,payload:{requestId:'id-2'}},2000],[c,e,3001]]){
  assert.equal((await handleBatchMessage(setting,'q',event,{now,lookup:async()=>{throw Error('must not fetch')},has:async()=>false})).state,'ignored');
 }
});
test('need authoritative result and exact external reference before storing a proof',async()=>{
 let saved=0;
 const deps={now:2000,has:async()=>false,save:async()=>saved++};
 assert.equal((await handleBatchMessage(c,'q',e,{...deps,lookup:async()=>({status:'queued'})})).state,'retry');
 assert.equal((await handleBatchMessage(c,'q',e,{...deps,lookup:async()=>({responses:[{...good.responses[0],external_reference:'wrong'}]})})).state,'unverified');
 assert.equal(saved,0);
 assert.equal((await handleBatchMessage(c,'q',e,{...deps,lookup:async()=>good})).state,'recorded');
 assert.equal(saved,1);
});
test('duplicate known receipt does not read or store again',async()=>{
 assert.equal((await handleBatchMessage(c,'q',e,{now:2000,has:async()=>true,lookup:async()=>assert.fail('duplicate read')})).state,'duplicate');
});
