const {createStopChannel}=require('./windows-host-control.cjs');
const {servicePass}=require('./windows-supervisor.cjs');
const test=require('node:test');
const assert=require('node:assert/strict');
const {PassThrough}=require('node:stream');
test('cooperative stop only accepts exact bounded line even across chunks',()=>{
 const i=new PassThrough(),c=createStopChannel(i);i.write('h24_stop\n');i.write('H24_STOP extra\n');assert.equal(c.signal.aborted,false);
 i.write('H24_');i.write('STOP\r\n');assert.equal(c.signal.aborted,true);assert.equal(c.signal.reason,'service_stop');c.dispose();
});
test('EOF stops process after lost service pipe and oversize is not interpreted',async()=>{
 const i=new PassThrough(),c=createStopChannel(i);i.write('x'.repeat(100)+'H24_STOP\n');assert.equal(c.signal.aborted,false);
 await new Promise(resolve=>{i.once('end',resolve);i.resume();i.end();});assert.equal(c.signal.aborted,true);assert.equal(c.signal.reason,'service_pipe_closed');c.dispose();
});
test('a SERVICE_STOP arriving after lease receipt prevents crossing the Work boundary',async()=>{
 const i=new PassThrough(),c=createStopChannel(i);let entered=0,executed=0;
 const lease={project:'test',step:'s1',revision:1,policyRevision:1,recipe:'fixed',base:'a'.repeat(64),fence:2,id:'lease',expiresAt:200};
 const result=await servicePass({abort:()=>c.signal.aborted,reconcile:async()=>({state:'idle',authoritative:true}),
  receive:async()=>{i.write('H24_STOP\n');return {state:'leased',lease};},
  currentAuthorization:async()=>{throw new Error('must not recheck after stopping');},
  enter:async()=>{entered++;},execute:async()=>{executed++;}
 });
 assert.equal(c.signal.reason,'service_stop');assert.equal(result.state,'reconcile');assert.equal(entered,0);assert.equal(executed,0);c.dispose();
});
