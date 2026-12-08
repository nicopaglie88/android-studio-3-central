// Disabled until the caller supplies the approved isolated origin and identity provider.
// Never load a target URL or executable from CORE's responses.
const validId=s=>typeof s==='string'&&/^[A-Za-z0-9._:/-]{1,180}$/.test(s);
const validInt=n=>Number.isSafeInteger(n)&&n>0;
const ref=c=>{
 if(!c||!validId(c.project)||!validId(c.task)||!validInt(c.revision)||!validInt(c.fence))throw Error('Malformed claim');
 return {project:c.project,task:c.task,revision:c.revision,fence:c.fence};
};
async function json(response){
 const reader=response.body?.getReader();
 if(!reader)throw Error('Missing reply');
 let out='',length=0;
 const decoder=new TextDecoder('utf-8',{fatal:true});
 try {
  while(true){const {done,value}=await reader.read();if(done)break;
   length+=value.byteLength;if(length>2048){await reader.cancel();throw Error('Oversize reply');}
   out+=decoder.decode(value,{stream:true});
  }
  return JSON.parse(out+decoder.decode());
 }finally{reader.releaseLock();}
}
export function createPilotBroker({origin,authorize,fetcher,signal}){
 const url=new URL(origin);
 if(url.protocol!=='https:'||url.origin!==origin||typeof authorize!=='function'||typeof fetcher!=='function')throw Error('Private pilot binding required');
 async function send(path,payload={}){
  const body=JSON.stringify(payload);
  const authorization=await authorize({audience:origin,method:'POST',path,body});
  if(typeof authorization!=='string'||authorization.length<1||authorization.length>2048||/[\r\n]/.test(authorization))throw Error('Missing pilot identity');
  const timeout=AbortSignal.timeout(8000);
  return fetcher(origin+path,{method:'POST',headers:{'content-type':'application/json',authorization},body,redirect:'error',
   signal:signal?AbortSignal.any([signal,timeout]):timeout});
 }
 return {
  async claim(){
   const r=await send('/claim'); if(r.status===204)return null;
   if(r.status!==200)throw Error('Claim not available');
   const p=await json(r);
   if(!validId(p?.operation))throw Error('Malformed operation');
   return {...ref(p),operation:p.operation};
  },
  async reconcile(c){
   const r=await send('/status',ref(c));if(r.status!==200)return 'unknown';
   return (await json(r)).state==='verified'?'verified':'unknown';
  },
  async submit(c,p){
   if(typeof p?.digest!=='string'||!/^[a-f0-9]{64}$/.test(p.digest))throw Error('Malformed proof digest');
   const r=await send('/result',{...ref(c),digest:p.digest});return r.status===204?'verified':'unknown';
  }
 };
}
