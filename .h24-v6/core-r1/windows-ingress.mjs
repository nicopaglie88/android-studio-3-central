// Named entrypoint only. Do not mount on a public fetch or enable without the approved private bindings.
// WINDOWS_AUTH must validate the bound transport credential and replay controls, not trust runner headers.
// WINDOWS_CORE is the single canonical writer: it rechecks mandate, mode, budget, identity and claim.
const id=x=>typeof x==='string'&&/^[A-Za-z0-9._:/-]{1,180}$/.test(x);
const seq=x=>Number.isSafeInteger(x)&&x>0;
const digest=x=>typeof x==='string'&&/^[0-9a-f]{64}$/.test(x);
const fields=(x,keys)=>x!==null&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).length===keys.length&&keys.every(k=>Object.hasOwn(x,k));
const refKeys=['project','task','revision','fence'];
const ref=x=>id(x.project)&&id(x.task)&&seq(x.revision)&&seq(x.fence);
const response=(n,data)=>data===undefined?new Response(null,{status:n,headers:{'cache-control':'no-store'}}):
  Response.json(data,{status:n,headers:{'cache-control':'no-store'}});
async function smallBody(request){
 const reader=request.body?.getReader();
 if(!reader)throw Error('Missing body');
 let length=0;const chunks=[];
 try{
  while(true){const {done,value}=await reader.read();if(done)break;length+=value.length;
    if(length>1024){await reader.cancel();throw Error('Oversize');}chunks.push(value);}
 }finally{reader.releaseLock();}
 const joined=new Uint8Array(length);let off=0;
 for(const chunk of chunks){joined.set(chunk,off);off+=chunk.length;}
 return {bytes:joined,text:new TextDecoder('utf-8',{fatal:true}).decode(joined)};
}
export async function fromPrivateWindowsRunner(request,env){
 if(env?.H24_V6_WINDOWS_CANDIDATE!=='1'||!env.WINDOWS_AUTH||!env.WINDOWS_CORE)return response(404);
 const url=new URL(request.url);
 if(request.method!=='POST'||url.search||!['/claim','/result','/status'].includes(url.pathname))return response(404);
 if(request.headers.get('content-type')!=='application/json')return response(415);
 let body;
 try{body=await smallBody(request);}catch{return response(400);}
 try{
  const principal=await env.WINDOWS_AUTH.verify({method:'POST',audience:url.origin,path:url.pathname,authorization:request.headers.get('authorization'),body:body.bytes});
  if(principal?.scope!=='h24.windows.runner'||!id(principal.runner))return response(403);
  let p;try{p=JSON.parse(body.text);}catch{return response(400);}
  const runner=principal.runner;
  if(url.pathname==='/claim'){
   if(!fields(p,[]))return response(400);
   const item=await env.WINDOWS_CORE.claimNext(runner);
   if(item===null)return response(204);
   if(!fields(item,[...refKeys,'operation'])||!ref(item)||!id(item.operation))return response(503);
   return response(200,item);
  }
  if(url.pathname==='/result'){
   if(!fields(p,[...refKeys,'digest'])||!ref(p)||!digest(p.digest))return response(400);
   const {digest:hash,...claim}=p;
   // The hash is a hint, not proof; this call requires independent proof readback by CORE.
   return response(await env.WINDOWS_CORE.acceptVerifiedResult(runner,claim,hash)==='verified'?204:409);
  }
  if(!fields(p,refKeys)||!ref(p))return response(400);
  const state=await env.WINDOWS_CORE.reconcile(runner,p);
  return response(200,{state:state==='verified'?'verified':'unknown'});
 }catch{return response(503);}
}
