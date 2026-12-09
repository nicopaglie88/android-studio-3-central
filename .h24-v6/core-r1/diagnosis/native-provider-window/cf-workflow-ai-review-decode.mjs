// Parse documented JSON envelopes only. A decoded review is a proposal, never a dispatch decision.
const keys=['check','decision','priority'];
const shape=(x,type)=>({
 type,
 fields:x&&typeof x==='object'&&!Array.isArray(x)?Object.keys(x).filter(k=>['response','result','choices','usage','errors','success','tool_calls'].includes(k)):[],
});
const reject=(state,value,type)=>({state,diagnostic:shape(value,type)});
async function bodyJson(r,limit){
 if(!r.ok||!/^application\/(?:[a-z0-9.+-]+\+)?json\b/i.test(r.headers.get('content-type')??''))return null;
 const n=Number(r.headers.get('content-length'));if(Number.isFinite(n)&&n>limit)return null;
 const reader=r.body?.getReader();if(!reader)return null;
 const utf=new TextDecoder('utf-8',{fatal:true});
 let size=0,s='';
 try{
  while(true){
   const b=await reader.read();if(b.done)break;
   size+=b.value?.byteLength??0;if(size>limit){await reader.cancel();return null;}
   s+=utf.decode(b.value,{stream:true});
  }
  s+=utf.decode();return JSON.parse(s);
 }catch{return null;}finally{reader.releaseLock();}
}
export async function decodeBoundedAiReview(input){
 let raw=input;
 if(typeof Response==='function'&&raw instanceof Response){
  raw=await bodyJson(raw,8192);
  if(!raw)return reject('unsupported_http_shape',null,'http');
 }
 if(!raw||typeof raw!=='object'||Array.isArray(raw)||raw.success===false||
   (Array.isArray(raw.errors)&&raw.errors.length!==0))return reject('provider_error',raw,typeof raw);
 const x=raw.result??raw;
 if(!x||typeof x!=='object'||Array.isArray(x)||x.success===false||(Array.isArray(x.errors)&&x.errors.length!==0))
  return reject('provider_error',x,typeof x);
 const c=Array.isArray(x.choices)&&x.choices.length===1?x.choices[0]?.message:null;
 if((Array.isArray(x.choices)&&x.choices.length!==1)||(x.tool_calls?.length??0)>0||(c?.tool_calls?.length??0)>0)
  return reject('unsupported_tools_or_choices',x,'json');
 let data=x.response??c?.content;
 if(typeof data==='string'){
  if(new TextEncoder().encode(data).length>4096)return reject('response_too_large',x,'json');
  const clean=data.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,'');
  try{data=JSON.parse(clean);}catch{return reject('invalid_review_json',x,'json');}
 }
 if(!data||typeof data!=='object'||Array.isArray(data)||Object.keys(data).sort().join(',')!==keys.join(',')||
  !['KEEP_DISARMED','PROMOTE'].includes(data.decision)||
  !['RECONCILE_CURRENT_REVISION','REPLAY_OLD_WORK'].includes(data.priority)||
  typeof data.check!=='string'||data.check.length<20||data.check.length>400||/[\u0000-\u001f]/.test(data.check))
  return reject('invalid_review_schema',x,'json');
 const usage=(x.usage&&Object.fromEntries(['prompt_tokens','completion_tokens','total_tokens'].filter(k=>Number.isSafeInteger(x.usage[k])&&x.usage[k]>=0).map(k=>[k,x.usage[k]])))??null;
 return {state:'decoded',review:{decision:data.decision,priority:data.priority,check:data.check},usage};
}
