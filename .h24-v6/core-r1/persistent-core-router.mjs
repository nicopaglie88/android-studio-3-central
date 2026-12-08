import {makeWindowsAuth} from './windows-auth.mjs';
const methods=new Set(['/claim','/status','/result']);
const no=n=>new Response(null,{status:n,headers:{'cache-control':'no-store'}});
function exactOrigin(s){
 try{const u=new URL(s);return u.protocol==='https:'&&u.origin===s;}catch{return false;}
}
function address(req,origin){
 const u=new URL(req.url);
 return req.method==='POST'&&u.origin===origin&&!u.search&&!u.hash&&methods.has(u.pathname)?u:null;
}
async function boundedBody(req){
 const reader=req.body?.getReader();
 if(!reader)throw Error('Missing body');
 const bytes=new Uint8Array(1024);
 let off=0;
 try{
  for(;;){
   const {done,value}=await reader.read();
   if(done)break;
   if(off+value.byteLength>bytes.length){await reader.cancel();throw Error('Body too large');}
   bytes.set(value,off);off+=value.byteLength;
  }
 }finally{reader.releaseLock();}
 if(off===0)throw Error('Missing body');
 return bytes.slice(0,off);
}
function requestHeaders(req){
 const raw=req.headers.get('authorization');
 if(req.headers.get('content-type')!=='application/json'||!raw||raw.length>384)return null;
 return {'content-type':'application/json',authorization:raw};
}

// Gateway only. The CORE binding is a Cloudflare service binding, never a URL from a request.
export function makePersistentWindowsGateway({origin,verifyAccess,core,enabled=false}){
 if(!exactOrigin(origin))throw Error('Expected fixed HTTPS origin');
 return async req=>{
  if(!enabled)return no(404);
  const u=address(req,origin);if(!u)return no(404);
  const jwt=req.headers.get('cf-access-jwt-assertion');
  const headers=requestHeaders(req);
  if(!headers||!jwt||jwt.length>8192||typeof verifyAccess!=='function')return no(403);
  try{if(!await verifyAccess(jwt))return no(403);}catch{return no(403);}
  if(typeof core?.fetch!=='function')return no(503);
  let body;try{body=await boundedBody(req);}catch{return no(400);}
  try{
   const reply=await core.fetch(new Request(u.href,{method:'POST',headers,body,redirect:'manual'}));
   return reply.status>=300&&reply.status<400?no(503):reply;
  }catch{return no(503);}
 };
}

// Mount only as a named service-binding entrypoint; never as CORE's public fetch.
export function makePersistentCoreLinkOnly({origin,db,runner,clock,enabled=false}){
 if(!exactOrigin(origin)||typeof runner!=='string'||!/^[A-Za-z0-9_-]{1,60}$/.test(runner))throw Error('Invalid H24 link configuration');
 const auth=makeWindowsAuth({db,origin,clock});
 return async req=>{
  if(!enabled)return no(404);
  const u=address(req,origin);if(!u||u.pathname!=='/claim')return no(404);
  const h=requestHeaders(req);if(!h)return no(403);
  let body;try{body=await boundedBody(req);}catch{return no(400);}
  const principal=await auth.verify({method:'POST',audience:origin,path:u.pathname,authorization:h.authorization,body});
  if(principal?.runner!==runner||principal.scope!=='h24.windows.runner')return no(403);
  try{const v=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(body));if(!v||Array.isArray(v)||typeof v!=='object'||Object.keys(v).length)return no(400);}
  catch{return no(400);}
  // This link-only stage intentionally does NOT inspect or write the project queue.
  return no(204);
 };
}
