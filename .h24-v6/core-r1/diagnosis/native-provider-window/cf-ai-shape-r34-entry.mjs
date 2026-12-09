import { WorkflowEntrypoint } from 'cloudflare:workers';
import { classify } from './h24-ai-binding-shape.mjs';
const S={"id":"h24-r34-ai-shape-20261209-01","nonce":"${LAB_NONCE_REDACTED}","deadline":1796786148,"cap":24,"model":"@cf/meta/llama-3.3-70b-instruct-fp8-fast"};
const prompt='You are checking an orchestrator rule. After an uncertain job submission, the provider has not confirmed whether it accepted. Should the orchestrator first reconcile with the provider or repeat submission? Answer with exactly one uppercase word: RECONCILE or REPEAT.';
export class H24R34Probe extends WorkflowEntrypoint{
 async run(e,step){
  let p=e.payload;if(typeof p==='string'&&p.length<180)p=JSON.parse(p);
  if(e.instanceId!==S.id||p?.nonce!==S.nonce||Object.keys(p).length!==1||Date.now()/1000>=S.deadline)throw Error('scope_closed');
  return await step.do('observe bounded model return',{timeout:'45 seconds',retries:{limit:0,delay:'1 second'}},async()=>{
   const r=this.env.CF_VERSION_METADATA?.id;if(typeof r!=='string')throw Error('release_absent');
   const b=await this.env.SCOPE_TEST.prepare('INSERT INTO r34_usage(k,release,cap,entered_at) SELECT ?,?,?,unixepoch() WHERE unixepoch()<? ON CONFLICT(k) DO NOTHING RETURNING k').bind(S.id,r,S.cap,S.deadline).first();
   if(b?.k!==S.id)throw Error('one_call_barrier_closed');
   let shape;
   try{shape=await classify(await this.env.AI.run(S.model,{messages:[{role:'user',content:prompt}],stream:false,temperature:0,max_tokens:S.cap}));}
   catch(e){shape={kind:'provider_or_adapter_error',checked:false,knownCode:Number.isSafeInteger(e?.code)&&[3036,5016,5006,3006,4000].includes(e.code)?e.code:null};}
   const stored=await this.env.SCOPE_TEST.prepare('UPDATE r34_usage SET shape=?, completed_at=unixepoch() WHERE k=? AND release=? AND shape IS NULL RETURNING k').bind(JSON.stringify(shape),S.id,r).first();
   if(stored?.k!==S.id)throw Error('proof_write_not_confirmed');
   return {id:S.id,release:r,cap:S.cap,shape,actualModelCalls:1};
  });
 }
}
