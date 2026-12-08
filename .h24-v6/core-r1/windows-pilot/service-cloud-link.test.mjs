import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createServiceCloudLink,localRecoveryJournal,PILOT_ORIGIN} from './service-cloud-link.mjs';
const credentials={origin:PILOT_ORIGIN,mode:'private-fixture',expiresAt:Date.now()+10000,keyId:'fixture',clientId:'fixture-id',clientSecret:'fixture-secret'};
const claim={project:'WINDOWS-PILOT-FIXTURE',task:'A',revision:1,fence:1,operation:'sha256-fixture'};
const key=await crypto.subtle.generateKey('Ed25519',false,['sign','verify']);
const start=({journal,signal,fetcher,onState,config=credentials})=>createServiceCloudLink({journal,signal,fetcher,onState,config,privateKey:key.privateKey});
test('refuses other destinations and expired configuration before network',()=>{
 const ctl=new AbortController();const settings={signal:ctl.signal};
 assert.throws(()=>start({...settings,config:{...credentials,origin:'https://example.com'}}),/refused/);
 assert.throws(()=>start({...settings,config:{...credentials,expiresAt:0}}),/refused/);
});
test('signs the private request and processes two different linked claims',async()=>{
 const ctl=new AbortController(), journal=localRecoveryJournal(':memory:');
 const paths=[];let n=0;
 try {
 await start({journal,signal:ctl.signal,onState:s=>{if(s==='idle')ctl.abort();},fetcher:async(url,init)=>{
  assert.equal(new URL(url).origin,PILOT_ORIGIN);assert.equal(init.redirect,'error');
  assert.match(init.headers.authorization,/^H24-Pilot fixture /);
  assert.equal(init.headers['CF-Access-Client-Id'],'fixture-id');
  const path=new URL(url).pathname;paths.push(path);
  if(path==='/claim')return ++n<3?Response.json({...claim,task:n===1?'A':'B'}):new Response(null,{status:204});
  assert.equal(path,'/result');return new Response(null,{status:204});
 }}).run();
 assert.deepEqual(paths,['/claim','/result','/claim','/result','/claim']);
 assert.equal(journal.read(),null);
 } finally {journal.close();}
});
test('an uncertain result retains claim and restart only reconciles',async()=>{
 const journal=localRecoveryJournal(':memory:');const ctl=new AbortController();
 try {
  await start({journal,signal:ctl.signal,onState:()=>ctl.abort(),fetcher:async url=>{
   if(url.endsWith('/claim'))return Response.json(claim);
   throw Error('delivery uncertain');
  }}).run();
  assert.deepEqual(journal.read(),claim);
  const resumed=new AbortController();
  await start({journal,signal:resumed.signal,onState:s=>{assert.equal(s,'verified');resumed.abort();},fetcher:async url=>{
   assert.equal(new URL(url).pathname,'/status');return Response.json({state:'verified'});
  }}).run();
  assert.equal(journal.read(),null);
 }finally{journal.close();}
});
