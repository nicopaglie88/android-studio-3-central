import {bindIsolatedWindowsPilot} from './windows-core-binding.mjs';
export default {async fetch(request,env){
 const url=new URL(request.url);
 if(env.PILOT_MODE!=='WINDOWS_PRIVATE_FIXTURE'||url.origin!==env.PRIVATE_ORIGIN||!env.PILOT_DB||Date.now()/1000>Number(env.END_AT))return new Response(null,{status:404});
 return bindIsolatedWindowsPilot({db:env.PILOT_DB,privateOrigin:env.PRIVATE_ORIGIN,proofReader:{
 async read(c){
  if(c.project!=='WINDOWS-PILOT-FIXTURE'||c.runner!=='pc-nicola-pilot'||!['A','B'].includes(c.task)||c.revision!==1||c.fence!==1)return null;
  const row=await env.PILOT_DB.prepare('SELECT reserved_at FROM h24_step_dispatch_v1 WHERE claim_ref=? AND project_id=? AND step_id=? AND plan_revision=1').bind(c.claim,c.project,c.task).first();
  if(!row)return null;
  return {...c,bytes:new TextEncoder().encode('h24-remote-fixture-v1:'+c.task),ref:'fixture-proof:'+c.claim,execRef:'fixture-remote:'+c.claim,startedAt:row.reserved_at,finishedAt:Math.floor(Date.now()/1000)};
 }
 }})(request);
}}; 
