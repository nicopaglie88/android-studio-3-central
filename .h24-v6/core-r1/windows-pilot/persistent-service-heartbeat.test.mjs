import assert from 'node:assert/strict';
import {test} from 'node:test';
import {maintainLinkOnly} from './persistent-service-heartbeat.mjs';

test('loss and recovery reuse one session with bounded backoff',async()=>{
 const ctl=new AbortController(),states=[],sleeps=[],answers=[503,503,503,503,503,204,204];
 await maintainLinkOnly({signal:ctl.signal,transport:async(p,b)=>{
  assert.equal(p,'/claim');assert.equal(b,'{}');
  return new Response(null,{status:answers.shift()});
 },onState:s=>states.push(s),sleep:async n=>{sleeps.push(n);if(!answers.length)ctl.abort();}});
 assert.deepEqual(states,['unreachable','unreachable','unreachable','unreachable','unreachable','connected','connected']);
 assert.deepEqual(sleeps,[60000,120000,240000,300000,300000,60000,60000]);
});
test('wrong server mode quarantines unexpected work without submitting or retrying',async()=>{
 const ctl=new AbortController();let calls=0;
 const states=[];
 await maintainLinkOnly({signal:ctl.signal,transport:async()=>{calls++;return Response.json({task:'unexpected'});},onState:s=>states.push(s),sleep:async()=>assert.fail('unexpected retry')});
 assert.equal(calls,1);assert.deepEqual(states,['wrong_core_mode']);
});
