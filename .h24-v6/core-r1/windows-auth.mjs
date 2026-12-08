const enc=new TextEncoder();
const paths=new Set(['/claim','/result','/status']);
const fromHex=h=>Uint8Array.from(h.match(/../g),x=>parseInt(x,16));
const hex=b=>[...new Uint8Array(b)].map(x=>x.toString(16).padStart(2,'0')).join('');
const keyOk=x=>typeof x==='string'&&/^[a-zA-Z0-9_-]{1,60}$/.test(x);
function checkOrigin(o){
 const u=new URL(o);if(u.origin!==o||u.protocol!=='https:')throw Error('An exact HTTPS origin is required');
}
function packet({method,audience,path},key,t,nonce,digest){return enc.encode(['h24-windows-pilot-v1',method,audience,path,key,t,nonce,digest].join('\n'));}
async function sha(b){return hex(await crypto.subtle.digest('SHA-256',b));}
export function createWindowsAuthorization({origin,keyId,privateKey,clock=()=>Math.floor(Date.now()/1000)}){
 checkOrigin(origin);if(!keyOk(keyId))throw Error('Invalid key ID');
 return async input=>{
  if(input.method!=='POST'||input.audience!==origin||!paths.has(input.path)||typeof input.body!=='string')throw Error('Outside pilot scope');
  const bytes=enc.encode(input.body),t=clock(),nonce=hex(crypto.getRandomValues(new Uint8Array(16)));
  if(bytes.length>1024||!Number.isSafeInteger(t)||t<1)throw Error('Invalid pilot message');
  const sig=await crypto.subtle.sign('Ed25519',privateKey,packet(input,keyId,t,nonce,await sha(bytes)));
  return ['H24-Pilot',keyId,t,nonce,hex(sig)].join(' ');
 };
}
export function makeWindowsAuth({db,origin,clock=()=>Math.floor(Date.now()/1000)}){
 checkOrigin(origin);if(!db?.prepare)throw Error('Missing private key registry');
 return {async verify(i){
  if(i.method!=='POST'||i.audience!==origin||!paths.has(i.path)||!(i.body instanceof Uint8Array)||i.body.length>1024)return null;
  const m=typeof i.authorization==='string'&&i.authorization.match(/^H24-Pilot ([a-zA-Z0-9_-]{1,60}) (\d{1,12}) ([a-f0-9]{32}) ([a-f0-9]{128})$/);
  if(!m)return null;
  const [,key,ts,nonce,sig]=m,now=clock(),t=Number(ts);
  if(!Number.isSafeInteger(now)||Math.abs(t-now)>60)return null;
  try {
   const k=await db.prepare('SELECT runner,public_hex FROM h24_v6_windows_identity WHERE key_id=? AND active=1 AND not_before<=? AND expires_at>?').bind(key,now,now).first();
   if(!k||!keyOk(k.runner)||!/^[a-f0-9]{64}$/.test(k.public_hex))return null;
   const pub=await crypto.subtle.importKey('raw',fromHex(k.public_hex),'Ed25519',false,['verify']);
   if(!await crypto.subtle.verify('Ed25519',pub,fromHex(sig),packet(i,key,ts,nonce,await sha(i.body))))return null;
   const saved=await db.prepare(`INSERT INTO h24_v6_windows_nonce(key_id,nonce,consumed_at) SELECT key_id,?,?
    FROM h24_v6_windows_identity WHERE key_id=? AND active=1 AND not_before<=? AND expires_at>? AND public_hex=? AND runner=?
    ON CONFLICT DO NOTHING RETURNING nonce`).bind(nonce,now,key,now,now,k.public_hex,k.runner).first();
   return saved?{runner:k.runner,scope:'h24.windows.runner'}:null;
  }catch{return null;}
 }};
}
