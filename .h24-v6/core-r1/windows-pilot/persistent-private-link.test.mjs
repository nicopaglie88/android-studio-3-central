import {test} from 'node:test';
import assert from 'node:assert/strict';
import {makePersistentPrivateLink} from './persistent-private-link.mjs';
const expectedOrigin='https://core.fixture.invalid';
const settings={origin:expectedOrigin,mode:'persistent-private',enabled:true,clientId:'test-id',clientSecret:'test-only',keyId:'pc-test'};
const clock=()=>Math.floor(Date.now()/1000);
const {privateKey}=await crypto.subtle.generateKey('Ed25519',false,['sign','verify']);
const make=(fetcher,s=settings)=>makePersistentPrivateLink({expectedOrigin,settings:s,privateKey,fetcher,clock});
test('refuses disabled configuration and a different origin',()=>{
 assert.throws(()=>make(()=>{}, {...settings,enabled:false}),/not configured/);
 assert.throws(()=>make(()=>{}, {...settings,origin:'https://other.invalid'}),/not configured/);
});
test('uses fixed HTTPS scope, signs each request and has no hardcoded pilot expiration',async()=>{
 const saved=[];const link=make(async(url,init)=>{saved.push({url,init});return new Response(null,{status:204});});
 await link('/claim','{}');await link('/claim','{}');
 assert.equal(saved[0].url,expectedOrigin+'/claim');
 assert.equal(saved[0].init.redirect,'error');
 assert.equal(saved[0].init.headers['CF-Access-Client-Id'],'test-id');
 assert.match(saved[0].init.headers.authorization,/^H24-Pilot pc-test /);
 assert.notEqual(saved[0].init.headers.authorization,saved[1].init.headers.authorization);
 await assert.rejects(link('/admin','{}'),/outside CORE scope/);
 assert.equal(saved.length,2);
});
test('refusal and uncertain result produce no automatic retry',async()=>{
 const answers=[403,503];let calls=0;
 const link=make(async()=>new Response(null,{status:answers[calls++]}));
 await assert.rejects(link('/claim','{}'),/identity refused/);
 assert.equal((await link('/result','{}')).status,503);
 assert.equal(calls,2);
});
