const protocol='H24-V6-PROD-LINK-1';
const acceptable=r=>r&&typeof r==='object'&&Object.keys(r).sort().join(',')==='nonce,protocol'&&
 r.protocol===protocol&&typeof r.nonce==='string'&&/^[A-Za-z0-9_-]{16,80}$/.test(r.nonce);
const unavailable=()=>({ok:false,code:'unavailable',dispatch:'disabled'});
export function dispatchStatus(){return {accepted:false,code:'disabled'};}
export function executorStatus(request){
 if(!acceptable(request))return unavailable();
 return {protocol,nonce:request.nonce,executor:'H24_V6_PRODUCTION_EXECUTOR',dispatch:'disabled',capability:'source-only',writes:0};
}
export async function coreStatus(env,request){
 if(!acceptable(request)||env.V6_PROD_START_MODE!=='disabled'||!env.DB||!env.V6_PROD_EXECUTOR)return unavailable();
 try{
  const [pol,cl]=await env.DB.batch([
   env.DB.prepare('SELECT project_id,mode,policy_revision FROM h24_project_policy ORDER BY project_id'),
   env.DB.prepare("SELECT (SELECT count(*) FROM h24_dispatch_claims WHERE state IN ('reserved','confirmed','uncertain'))+(SELECT count(*) FROM h24_handoff_dispatch WHERE state IN ('reserved','running','uncertain')) AS n")
  ]);
  let rows=pol?.results,open=cl?.results?.[0]?.n;
  if(!Array.isArray(rows)||rows.map(r=>r.project_id).join(',')!=='CONTROLLO_H24,EVOLUZIONE,MG3_DASHBOARD'||
   rows.some(r=>r.mode!=='paused'||!Number.isSafeInteger(r.policy_revision)||r.policy_revision<1)||open!==0)return unavailable();
  const executor=await env.V6_PROD_EXECUTOR.probe(request);
  if(!executor||executor.protocol!==protocol||executor.nonce!==request.nonce||executor.executor!=='H24_V6_PRODUCTION_EXECUTOR'||
     executor.dispatch!=='disabled'||executor.capability!=='source-only'||executor.writes!==0)return unavailable();
  const denied=await env.V6_PROD_EXECUTOR.dispatch(request);
  if(denied?.accepted!==false||denied?.code!=='disabled')return unavailable();
  return {ok:true,code:'linked-disarmed',protocol,nonce:request.nonce,executor:executor.executor,dispatch:'disabled',pausedProjects:rows.length,openClaims:open,writes:0};
 }catch{return unavailable();}
}
