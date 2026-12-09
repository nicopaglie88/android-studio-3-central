const allowed=(x,keys)=>x!==null&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).every(k=>keys.includes(k));
const own=(x,k)=>Object.hasOwn(x,k);
const bad=kind=>({kind,checked:false});
const CAP=2048;
async function boundedJSON(response){
 if (!response.ok || !/^application\/(?:[a-z0-9.+-]+\+)?json(?:\s*;|$)/i.test(response.headers.get('content-type')??'')) return {blocked:'body_mime_rejected'};
 const r=response.body?.getReader();
 if(!r)return {blocked:'body_empty'};
 let at=0; const bytes=new Uint8Array(CAP);
 try {
  for(;;){
   const {done,value}=await r.read();
   if(done)break;
   if(at+value.byteLength>CAP){await r.cancel();return {blocked:'body_exceeds_limit'};}
   bytes.set(value,at); at+=value.byteLength;
  }
  return {value:JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes.subarray(0,at)))};
 }catch{return {blocked:'body_not_json'};}finally{r.releaseLock();}
}
export async function classify(value){
 let prefix='';
 if(value instanceof Response){const x=await boundedJSON(value);if(x.blocked)return bad(x.blocked);value=x.value;prefix='body/';}
 const not=(kind)=>bad(prefix+kind);
 if(!allowed(value,['response','result','choices','usage','id','object','model','created','finish_reason']))return not('outer_unknown');
 const fields=['response','result','choices'].filter(k=>own(value,k));
 if(fields.length!==1)return not('outer_ambiguous_or_empty');
 const key=fields[0];
 let v=value[key],kind=key+'_string';
 if(key==='result'&&allowed(v,['response'])&&own(v,'response')){kind='result_response_string';v=v.response;}
 if(key==='choices'){
  if(!Array.isArray(v)||v.length!==1||!allowed(v[0],['index','message','finish_reason','logprobs'])||!allowed(v[0].message,['role','content']))return not('choices_unknown');
  v=v[0].message.content;
 }
 if(typeof v!=='string')return not(key+'_not_string');
 if(v.length>64)return not(key+'_exceeds_limit');
 const t=value.usage?.total_tokens;
 return {kind:prefix+kind,checked:v.trim()==='RECONCILE',characters:v.length,tokens:Number.isSafeInteger(t)&&t>=0&&t<=4096?t:null};
}
