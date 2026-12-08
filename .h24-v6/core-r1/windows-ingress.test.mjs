import {test} from 'node:test';
import assert from 'node:assert/strict';
import {fromPrivateWindowsRunner} from './windows-ingress.mjs';
test('disabled by default; exact identity, strict payload and independent proof verification',async()=>{
 const calls=[];
 const env={H24_V6_WINDOWS_CANDIDATE:'1',
  WINDOWS_AUTH:{verify:async({authorization})=>authorization==='fixture-only'?{scope:'h24.windows.runner',runner:'nicola'}:null},
  WINDOWS_CORE:{
    claimNext:async r=>{calls.push(['claim',r]);return {project:'EV',task:'EV-1',revision:1,fence:1,operation:'diagnose'};},
    acceptVerifiedResult:async (r,c,d)=>{calls.push(['proof',r,c.task,d]);return d==='a'.repeat(64)?'verified':'unknown';},
    reconcile:async (r,c)=>{calls.push(['status',r,c.task]);return 'verified';}
  }
 };
 const send=(path,json,auth='fixture-only',e=env)=>fromPrivateWindowsRunner(new Request('https://isolated.invalid'+path,{method:'POST',headers:{authorization:auth,'content-type':'application/json'},body:JSON.stringify(json)}),e);
 const ref={project:'EV',task:'EV-1',revision:1,fence:1};
 assert.equal((await send('/claim',{},'fixture-only',{})).status,404);
 assert.equal((await send('/claim',{},'no')).status,403);
 assert.equal((await send('/claim',{runner:'injected'})).status,400);
 assert.deepEqual(calls,[]);
 const c=await send('/claim',{});
 assert.deepEqual(await c.json(),{...ref,operation:'diagnose'});
 assert.deepEqual(calls,[['claim','nicola']]);
 assert.equal((await send('/result',{...ref,digest:'b'.repeat(64)})).status,409);
 assert.equal((await send('/result',{...ref,digest:'a'.repeat(64)})).status,204);
 assert.deepEqual(await (await send('/status',ref)).json(),{state:'verified'});
});
