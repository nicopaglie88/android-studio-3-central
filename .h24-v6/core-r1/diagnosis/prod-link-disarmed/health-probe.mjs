const protocol='H24-V6-PROD-LINK-1';
const queue='h24-v6-cloud-final-test';
export function valid(m,nonce){
 return m&&Object.keys(m).sort().join(',')==='nonce,type'&&m.type==='h24-v6-disarmed-health'&&m.nonce===nonce&&/^[A-Za-z0-9_-]{16,80}$/.test(nonce||'');
}
export async function health(batch,env){
 if(batch.queue!==queue||!env.TEST_DB||!env.H24_PROD_CORE){for(const m of batch.messages)m.retry({delaySeconds:120});return;}
 for(const m of batch.messages){
  if(!valid(m.body,env.H24_PROD_PROBE_NONCE)){m.ack();continue;}
  const nonce=m.body.nonce;
  const claim=await env.TEST_DB.prepare("UPDATE h24_prod_link_probe_v1 SET state='checking', native_id=? WHERE nonce=? AND state='ready' AND expires_at>unixepoch() RETURNING nonce").bind(m.id,nonce).first();
  if(!claim){m.ack();continue;}
  let passed=false;
  try{
   const r=await env.H24_PROD_CORE.probe({protocol,nonce});
   passed=r?.ok===true&&r.code==='linked-disarmed'&&r.protocol===protocol&&r.nonce===nonce&&r.executor==='H24_V6_PRODUCTION_EXECUTOR'&&r.dispatch==='disabled'&&r.pausedProjects===3&&r.openClaims===0&&r.writes===0;
  }catch{}
  const final=await env.TEST_DB.prepare("UPDATE h24_prod_link_probe_v1 SET state=?, finished_at=unixepoch() WHERE nonce=? AND state='checking' AND native_id=? RETURNING state").bind(passed?'verified':'failed',nonce,m.id).first();
  if(!final){m.retry({delaySeconds:15});continue;}
  m.ack();
 }
}
export default {fetch:()=>new Response(null,{status:404}),queue:health};
