import assert from 'node:assert/strict';
import {test} from 'node:test';
import {DatabaseSync} from 'node:sqlite';
import {generateKeyPair,SignJWT} from 'jose';
import {makePersistentWindowsGateway,makePersistentCoreLinkOnly} from './persistent-core-router.mjs';
import {makeAccessAppVerifier} from './windows-access-verifier.mjs';
import {createWindowsAuthorization} from './windows-auth.mjs';
import {makePersistentPrivateLink} from './windows-pilot/persistent-private-link.mjs';

const origin='https://runner-gateway.fixture.invalid',issuer='https://team-fixture.cloudflareaccess.com',audience='5'.repeat(64),runner='pc-nicola';
const access=await generateKeyPair('RS256'),machine=await crypto.subtle.generateKey('Ed25519',true,['sign','verify']);
const pk=Buffer.from(await crypto.subtle.exportKey('raw',machine.publicKey)).toString('hex');
const now=()=>Math.floor(Date.now()/1000);
const buildToken=({aud=audience,until=now()+180,iss=issuer}={})=>new SignJWT({}).setProtectedHeader({alg:'RS256'}).setAudience(aud).setIssuer(iss).setExpirationTime(until).sign(access.privateKey);
const verifyAccess=makeAccessAppVerifier({issuer,audience,keyset:access.publicKey});
function fixture(){
 const sql=new DatabaseSync(':memory:');
 sql.exec("CREATE TABLE h24_v6_windows_identity(key_id TEXT PRIMARY KEY,runner TEXT,public_hex TEXT,active INT,not_before INT,expires_at INT);CREATE TABLE h24_v6_windows_nonce(key_id TEXT,nonce TEXT,consumed_at INT,PRIMARY KEY(key_id,nonce));");
 sql.prepare('INSERT INTO h24_v6_windows_identity VALUES(?,?,?,1,?,?)').run('machine1',runner,pk,now()-2,now()+120);
 const db={prepare:s=>({bind:(...p)=>({first:async()=>sql.prepare(s).get(...p)??null})})};
 const endpoint=makePersistentCoreLinkOnly({origin,db,runner,clock:now,enabled:true});
 let forwards=0;
 const core={fetch:async r=>{
  forwards++;
  assert.equal(r.headers.get('cf-access-jwt-assertion'),null);
  assert.equal(r.headers.get('cf-access-client-secret'),null);
  assert.equal(r.headers.get('cookie'),null);
  return endpoint(r);
 }};
 const gateway=makePersistentWindowsGateway({origin,verifyAccess,core,enabled:true});
 return {sql,gateway,endpoint,core,forwarded:()=>forwards};
}
const sign=createWindowsAuthorization({origin,keyId:'machine1',privateKey:machine.privateKey,clock:now});
async function post(authorization,token,path='/claim',body='{}'){
 return new Request(origin+path,{method:'POST',headers:{'content-type':'application/json',authorization,'cf-access-jwt-assertion':token},body});
}
test('real RSA Access assertion and Ed25519 service identity reach the private CORE',async()=>{
 const f=fixture(),jwt=await buildToken();
 try{
  const link=makePersistentPrivateLink({expectedOrigin:origin,privateKey:machine.privateKey,clock:now,settings:{origin,mode:'persistent-private',enabled:true,keyId:'machine1',clientId:'fixture-id',clientSecret:'fixture-secret'},fetcher:(uri,init)=>{
   const headers=new Headers(init.headers);headers.set('cf-access-jwt-assertion',jwt);headers.set('cookie','test-only-cookie');
   return f.gateway(new Request(uri,{...init,headers}));
  }});
  assert.equal((await link('/claim','{}')).status,204);
  assert.equal(f.forwarded(),1);
  assert.equal(f.sql.prepare('SELECT count(*) n FROM h24_v6_windows_nonce').get().n,1);
 }finally{f.sql.close();}
});
test('wrong audience, issuer and expiration are rejected before reaching CORE',async()=>{
 const f=fixture();try{
  const signed=await sign({method:'POST',audience:origin,path:'/claim',body:'{}'});
  for(const jwt of [await buildToken({aud:'x'}),await buildToken({iss:'https://other.invalid'}),await buildToken({until:now()-1}),'unverified']){
   assert.equal((await f.gateway(await post(signed,jwt))).status,403);
  }
  assert.equal(f.forwarded(),0);
 }finally{f.sql.close();}
});
test('private CORE rejects replay, revoked identity and submitting a result in link-only mode',async()=>{
 const f=fixture(),jwt=await buildToken();try{
  const request=()=>sign({method:'POST',audience:origin,path:'/claim',body:'{}'});
  const s=await request();
  assert.equal((await f.gateway(await post(s,jwt))).status,204);
  assert.equal((await f.gateway(await post(s,jwt))).status,403);
  assert.equal((await f.gateway(await post(s,jwt,'/result'))).status,404);
  f.sql.exec('UPDATE h24_v6_windows_identity SET active=0');
  assert.equal((await f.gateway(await post(await request(),jwt))).status,403);
 }finally{f.sql.close();}
});
test('gateway off, no binding, wrong path and oversize inputs fail closed',async()=>{
 const f=fixture(),jwt=await buildToken();try{
  const s=await sign({method:'POST',audience:origin,path:'/claim',body:'{}'});
  const gated=makePersistentWindowsGateway({origin,verifyAccess,core:f.core});
  assert.equal((await gated(await post(s,jwt))).status,404);
  const detached=makePersistentWindowsGateway({origin,verifyAccess,enabled:true});
  assert.equal((await detached(await post(s,jwt))).status,503);
  assert.equal((await f.gateway(await post(s,jwt,'/claim?extra=1'))).status,404);
  assert.equal((await f.gateway(await post(s,jwt,'/claim',' '.repeat(1025)))).status,400);
  assert.equal(f.forwarded(),0);
 }finally{f.sql.close();}
});
test('private service binding never follows or relays a redirect',async()=>{
 const jwt=await buildToken(), sig=await sign({method:'POST',audience:origin,path:'/claim',body:'{}'});
 let forwards=0;
 const g=makePersistentWindowsGateway({origin,verifyAccess,enabled:true,core:{fetch:async r=>{
  forwards++;assert.equal(r.redirect,'manual');
  return Response.redirect('https://other.invalid/',302);
 }}});
 const out=await g(await post(sig,jwt));
 assert.equal(out.status,503);assert.equal(out.headers.has('location'),false);assert.equal(forwards,1);
});
