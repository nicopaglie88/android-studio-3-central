const {servicePass,runServiceSupervisor}=require('./windows-supervisor.cjs');
const assert = require('node:assert/strict');
const { test } = require('node:test');
const scope=Object.freeze({project:'p',step:'s',revision:4,policyRevision:5,recipe:'verify-immutable-asset',sourceRef:'private-source-a',requestKey:'trusted-request-a',decisionId:19,base:'a'.repeat(64),fence:9,id:'t'});
const blocked=Object.freeze({...scope,sourceChanged:true});
const lease=Object.freeze({...scope,expiresAt:200});
const auth=Object.freeze({...scope,active:true,zeroExtraSpend:true,leaseWindowEnd:200});
function context(overrides={}) {
 const calls=[];
 const fn={
  now:()=>100, abort:()=>false, reconcile:async()=>({state:'idle',authoritative:true}),
  receive:async()=>({state:'leased',authoritative:true,lease}), currentAuthorization:async()=>auth,
  enter:async()=>({state:'entered',fence:lease.fence,id:lease.id}),
  execute:async()=>({artifactSha256:'c'.repeat(64),artifactRef:'native:test-only'}),
  close:async()=>({state:'verified',id:lease.id,fence:lease.fence,artifactSha256:'c'.repeat(64),artifactRef:'native:test-only'}),
  ...overrides
 };
 return {
  port:Object.fromEntries(Object.entries(fn).map(([k,f])=>[k,(...x)=>{calls.push(k);return f(...x)}])),
  calls
 };
}
test('distinct turns rediscover idle and process a new lease without recycling the supervisor',async()=>{
 const x=context();
 assert.equal((await servicePass(x.port)).state,'verified');
 assert.deepEqual(x.calls.filter(k=>['receive','enter','execute','close'].includes(k)),['receive','enter','execute','close']);
});
test('unknown after crash is reconciliation only, never takes the next job',async()=>{
 const x=context({reconcile:async()=>({state:'entered',authoritative:true})});
 assert.equal((await servicePass(x.port)).state,'reconcile');
 assert.ok(!x.calls.includes('receive')&&!x.calls.includes('execute'));
});
test('lost lease reply is uncertain; a non-authoritative idle never permits a new receive',async()=>{
 const a=context({receive:async()=>{throw Error('timeout')}});
 assert.equal((await servicePass(a.port)).state,'reconcile');
 const x=context({reconcile:async()=>({state:'idle'})});
 assert.equal((await servicePass(x.port)).state,'reconcile');
 assert.ok(!x.calls.includes('receive'));
});
test('paused, stale or mismatched authorization never crosses the effect boundary',async()=>{
 for(const patch of [{active:false},{policyRevision:6},{step:'another'},{base:'b'.repeat(64)},{leaseWindowEnd:99},{zeroExtraSpend:false}]){
  const x=context({currentAuthorization:async()=>({...auth,...patch})});
  assert.equal((await servicePass(x.port)).state,'blocked');
  assert.ok(!x.calls.includes('enter')&&!x.calls.includes('execute'));
 }
});
test('pause during barrier and lost enter reply never invoke the recipe',async()=>{
 const x=context({enter:async()=>{throw Error('timeout')}});
 assert.equal((await servicePass(x.port)).state,'reconcile');assert.ok(!x.calls.includes('execute'));
 let n=0;
 const y=context({currentAuthorization:async()=>++n===1?auth:{...auth,active:false}});
 assert.equal((await servicePass(y.port)).state,'reconcile');assert.ok(!y.calls.includes('execute'));
});
test('only an exact verified close returns verified',async()=>{
 for(const response of [{state:'sent'},{state:'verified',id:'other',fence:9,artifactSha256:'c'.repeat(64)},{state:'verified',id:'t',fence:8,artifactSha256:'c'.repeat(64)}]){
  const x=context({close:async()=>response});
  assert.equal((await servicePass(x.port)).state,'reconcile');
 }
});
test('supervisor survives an empty queue, processes a later job, then stops without a new receive',async()=>{
 let n=0;const states=[];
 const x=context({receive:async()=>++n===1?{state:'empty',authoritative:true}:{state:'leased',authoritative:true,lease},
 wait:async state=>{states.push(state);return states.length<2}});
 assert.equal((await runServiceSupervisor(x.port)).state,'stopped');
 assert.deepEqual(states,['idle','verified']);
 assert.equal(x.calls.filter(k=>k==='execute').length,1);
});
test('stopped broker or cancellation never acquires work',async()=>{
 const x=context({reconcile:async()=>({state:'disabled',authoritative:true})});
 assert.equal((await servicePass(x.port)).state,'stopped');assert.equal(x.calls.includes('receive'),false);
 const y=context({abort:()=>true});
 assert.equal((await servicePass(y.port)).state,'stopped');assert.equal(y.calls.includes('reconcile'),false);
});
test('broker control data cannot pass arbitrary fields into local recipes',async()=>{
 const x=context({receive:async()=>({state:'leased',authoritative:true,lease:{...lease,command:'not-a-recipe'}}),execute:async l=>{
 assert.equal(l.command,undefined);return {artifactSha256:'c'.repeat(64),artifactRef:'native:test-only'};
 }});
 assert.equal((await servicePass(x.port)).state,'verified');
});
test('a different artifact locator cannot acknowledge a result',async()=>{
 const x=context({close:async()=>({state:'verified',id:lease.id,fence:lease.fence,artifactSha256:'c'.repeat(64),artifactRef:'native:different'})});
 assert.equal((await servicePass(x.port)).state,'reconcile');
});

test('the executor must not cross enter on an unauthenticated lease', async()=>{
 const x=context({receive:async()=>({state:'leased',lease})});
 assert.equal((await servicePass(x.port)).state,'reconcile');
 assert.equal(x.calls.includes('enter'),false);
});
test('a foreign decision cannot authorize the same project/step/lease',async()=>{
 const x=context({currentAuthorization:async()=>({...auth,decisionId:94})});
 assert.equal((await servicePass(x.port)).state,'blocked');
 assert.equal(x.calls.includes('enter'),false);
});
test('after entry, cancellation must prevent another broker call',async()=>{
 let stop=false;
 const x=context({abort:()=>stop,enter:async()=>{stop=true;return {state:'entered',id:lease.id,fence:lease.fence};}});
 assert.equal((await servicePass(x.port)).state,'reconcile');
 assert.equal(x.calls.filter(k=>k==='currentAuthorization').length,1);
});
test('raw provider fields never cross into close',async()=>{
 const x=context({execute:async()=>({artifactSha256:'c'.repeat(64),artifactRef:'native:test-only',raw:'not-for-broker'}),close:async(l,r)=>{
   assert.deepEqual(Object.keys(r).sort(),['artifactRef','artifactSha256']);
   return {state:'verified',id:l.id,fence:l.fence,...r};
 }});
 assert.equal((await servicePass(x.port)).state,'verified');
});
