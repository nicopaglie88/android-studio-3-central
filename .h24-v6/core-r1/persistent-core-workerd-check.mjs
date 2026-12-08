import assert from 'node:assert/strict';
import {readFileSync as file} from 'node:fs';
import {Miniflare} from 'miniflare';
import {createWindowsAuthorization} from './windows-auth.mjs';
const a='https://persistent.fixture.invalid', keyId='machine-fixture', runner='nicola-fixture';
const read=n=>file(new URL(n,import.meta.url),'utf8');
const mod=(path,contents=read(path))=>({type:'ESModule',path,contents});
const mf=new Miniflare({host:'127.0.0.1',port:0,workers:[
 {name:'gateway',compatibilityDate:'2026-03-10',modules:[
  mod('gateway-test.mjs',`import {makePersistentWindowsGateway} from './persistent-core-router.mjs';
   export default {fetch(r,e){return makePersistentWindowsGateway({origin:'${a}',verifyAccess:async t=>t==='test-assertion',core:e.CORE,enabled:true})(r)}};`),
  mod('persistent-core-router.mjs'),mod('windows-auth.mjs')
 ],serviceBindings:{CORE:{name:'core',entrypoint:'H24WindowsPrivateLink'}}},
 {name:'core',compatibilityDate:'2026-03-10',modules:[
  mod('core-test.mjs',`export {H24WindowsPrivateLink} from './windows-core-entrypoint.mjs';export default {fetch(){return new Response(null,{status:404})}};`),
  mod('windows-core-entrypoint.mjs'),mod('persistent-core-router.mjs'),mod('windows-auth.mjs')
 ],bindings:{H24_WINDOWS_LINK_MODE:'link-only',H24_WINDOWS_ORIGIN:a,H24_WINDOWS_RUNNER:runner},d1Databases:{DB:'temporary-link-fixture'}}
],outboundService:()=>new Response(null,{status:403})});
try{
 const db=await mf.getD1Database('DB','core');
 await db.prepare('CREATE TABLE h24_v6_windows_identity(key_id TEXT PRIMARY KEY,runner TEXT,public_hex TEXT,active INT,not_before INT,expires_at INT)').run();
 await db.prepare('CREATE TABLE h24_v6_windows_nonce(key_id TEXT,nonce TEXT,consumed_at INT,PRIMARY KEY(key_id,nonce))').run();
 const kp=await crypto.subtle.generateKey('Ed25519',true,['sign','verify']);
 const pub=Buffer.from(await crypto.subtle.exportKey('raw',kp.publicKey)).toString('hex');
 const at=Math.floor(Date.now()/1000);
 await db.prepare('INSERT INTO h24_v6_windows_identity VALUES(?,?,?,1,?,?)').bind(keyId,runner,pub,at-2,at+120).run();
 const sign=createWindowsAuthorization({origin:a,keyId,privateKey:kp.privateKey});
 const sig=await sign({method:'POST',audience:a,path:'/claim',body:'{}'});
 const submit=(assertion)=>mf.dispatchFetch(a+'/claim',{method:'POST',headers:{'content-type':'application/json',authorization:sig,'cf-access-jwt-assertion':assertion},body:'{}'});
 assert.equal((await submit('invalid')).status,403);
 assert.equal((await submit('test-assertion')).status,204);
 assert.equal((await submit('test-assertion')).status,403);
 assert.equal((await (await mf.getWorker('core')).fetch(a+'/claim',{method:'POST'})).status,404);
 assert.equal((await db.prepare('SELECT count(*) n FROM h24_v6_windows_nonce').first()).n,1);
 console.log('PASS workerd named private CORE binding + D1; handshake verified, replay refused, public CORE closed, no project queue.');
}finally{await mf.dispose();}
