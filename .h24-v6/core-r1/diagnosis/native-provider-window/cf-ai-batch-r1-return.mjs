const GOOD='cf.workersAi.model.batch.succeeded',BAD='cf.workersAi.model.batch.failed';
const safe=(s,max=128)=>typeof s==='string'&&s.length>0&&s.length<=max&&/^[a-zA-Z0-9_./:@-]+$/.test(s);
const positive=n=>Number.isSafeInteger(n)&&n>0;
const record=x=>x!==null&&typeof x==='object'&&!Array.isArray(x);
const noTools=x=>record(x)&&!Object.hasOwn(x,'tool_calls')&&!Object.hasOwn(x,'function_call')&&!Object.hasOwn(x,'tools');
const encode=new TextEncoder();
const hash=async b=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',b)),v=>v.toString(16).padStart(2,'0')).join('');
const state=state=>({state});

function getText(r){
 if(!noTools(r))return null;
 const fields=['response','choices'].filter(k=>Object.hasOwn(r,k));
 if(fields.length!==1)return null;
 if(fields[0]==='response')return typeof r.response==='string'?r.response:null;
 const choice=Array.isArray(r.choices)&&r.choices.length===1?r.choices[0]:null;
 if(!noTools(choice)||!noTools(choice.message)||choice.message.refusal!=null)return null;
 return typeof choice.message.content==='string'?choice.message.content:null;
}

const own=(x,k)=>Object.hasOwn(x,k);
const llamaScout='@cf/meta/llama-4-scout-17b-16e-instruct';
const emptyTools=x=>x==null||(Array.isArray(x)&&x.length===0);
// Strictly parse the small flat structured mirror observed on the pinned model.
// JSON.parse alone collapses duplicate keys, which could hide contradictory evidence.
function mirrorAgrees(obj,text){
 if(!record(obj)||typeof text!=='string'||text.length>4096)return false;
 const raw=text.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,'').trim();
 if(raw[0]!=='{'||raw.at(-1)!=='}')return false;
 const field=/\s*("(?:\\.|[^"\\])*")\s*:\s*("(?:\\.|[^"\\])*"|true|false|null|-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?)\s*/gy;
 const ls=new Map();let at=1;
 try{
  for(;;){
   field.lastIndex=at;const m=field.exec(raw);if(!m)return false;
   const k=JSON.parse(m[1]),v=JSON.parse(m[2]);
   if(typeof k!=='string'||!/^[A-Za-z][A-Za-z0-9_]{0,40}$/.test(k)||ls.has(k)||ls.size>=16||
      (typeof v==='number'&&!Number.isFinite(v)))return false;
   ls.set(k,v);
   at=field.lastIndex;
   if(at===raw.length-1)break;
   if(raw[at]!==',')return false;at++;
  }
 }catch{return false;}
 const keys=Object.keys(obj);
 return keys.length===ls.size&&keys.every(k=>ls.has(k)&&Object.is(ls.get(k),obj[k]));
}

function identifiedArtifact(r,receipt){
 if(own(r,'responses')===own(r,'results'))return null;
 const variant=own(r,'results'),rows=variant?r.results:r.responses;
 if(!Array.isArray(rows)||rows.length!==1)return null;
 const row=rows[0];
 if(row?.success!==true||row.external_reference!==receipt.externalRef)return null;
 if(!variant)return row.id===0?getText(row.result):null;
 if(receipt.model!==llamaScout||row.index!==0||own(row,'id'))return null;
 const result=row.result;
 if(!record(result)||result.model!==receipt.model||!emptyTools(result.tool_calls)||result.function_call!=null||
    !Array.isArray(result.choices)||result.choices.length!==1)return null;
 const c=result.choices[0],m=c?.message;
 if(c?.index!==0||!record(m)||m.role!=='assistant'||m.function_call!=null||!emptyTools(m.tool_calls)||
    m.refusal!=null||m.audio!=null||typeof m.content!=='string')return null;
 const reflected=result.response;
 if(typeof reflected==='string'?m.content!==reflected:!mirrorAgrees(reflected,m.content))return null;
 return m.content;
}

// This verification port deliberately owns neither submission, a provider token, nor scheduling.
// pass only a receipt loaded from the private durable registry, not one constructed from the event.
export async function receiveAiBatchReturn(a,{lookup,verify,commit}={}){
 const x=a?.receipt,e=a?.event,m=e?.metadata,t=Date.parse(m?.eventTimestamp);
 if(a?.scope!=='TEST'||!safe(a?.queue)||a.queue!==a.queueName||!safe(a.account)||!safe(a.subscription)||
 !safe(x?.model)||!x.model.startsWith('@cf/')||!safe(x.requestId)||!safe(x.externalRef)||
 !safe(x.claimRef)||!safe(x.projectId)||!safe(x.stepId)||!positive(x.fence)||!positive(x.policyRevision)||
 !positive(x.openedAt)||!positive(x.expiresAt)||!positive(a.now)||a.now<x.openedAt||a.now>x.expiresAt||
 !Number.isFinite(t)||t<x.openedAt||t>x.expiresAt||t>a.now+5000||
 m.eventSchemaVersion!==1||m.accountId!==a.account||m.eventSubscriptionId!==a.subscription||
 e.source?.type!=='workersAi.model'||e.source?.modelName!==x.model||
 ![x.requestId,'req-'+x.requestId].includes(e.payload?.requestId)||![GOOD,BAD].includes(e.type))return state('ignored');
 if(![lookup,verify,commit].every(q=>typeof q==='function'))return state('reconcile');
 const receipt=Object.freeze(Object.fromEntries(['projectId','stepId','policyRevision','fence','claimRef','model','requestId','externalRef','openedAt','expiresAt'].map(k=>[k,x[k]])));
 const view=Object.freeze({type:e.type,eventAt:m.eventTimestamp});
 let raw;
 try{raw=await lookup({model:receipt.model,request_id:receipt.requestId});}catch{return state('reconcile');}
 // A REST envelope may have result; the binding often returns the object directly.
 const r=record(raw?.result)&&!['responses','results'].some(k=>own(raw,k))?raw.result:raw;
 if(!record(r)||(r.request_id!==undefined&&r.request_id!==receipt.requestId)||(r.model!==undefined&&r.model!==receipt.model))return state('unverified');
 if(['queued','running'].includes(r.status))return state('pending_readback');
 if(view.type===BAD){
  if(r.status!=='failed'||[r.responses,r.results].some(rs=>Array.isArray(rs)&&rs.some(row=>row?.success===true)))return state('unverified');
 }else{
  if(r.status==='failed')return state('unverified');
 }
 let proof;
 if(view.type===BAD){ proof={receipt,...view,kind:'failure',artifact:null,sha256:null}; }
 else {
  const artifact=identifiedArtifact(r,receipt);
  if(!artifact||artifact.length>12000||!artifact.trim())return state('unverified');
  const bytes=encode.encode(artifact);
  if(bytes.byteLength>12000)return state('unverified');
  try {
   proof={receipt,...view,kind:'success',artifact,sha256:await hash(bytes)};
   if(await verify(Object.freeze(proof))!==true)return state('unverified');
  }catch{return state('unverified');}
 }
 try {
  const r=await commit(Object.freeze(proof));
  if(r==='recorded')return state('recorded_'+proof.kind);
  return ['duplicate','conflict'].includes(r)?state(r):state('reconcile');
 }catch{return state('reconcile');}
}
