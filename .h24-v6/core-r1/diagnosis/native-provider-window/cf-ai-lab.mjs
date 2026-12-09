const success='cf.workersAi.model.batch.succeeded', failure='cf.workersAi.model.batch.failed';
const hex=b=>Array.from(new Uint8Array(b),v=>v.toString(16).padStart(2,'0')).join('');

// Isolated verifier, no fetch handler, no dispatch, and no authority to open real projects.
export async function handleBatchMessage(c,queue,e,{now,lookup,has,save}){
 const stamp=Date.parse(e?.metadata?.eventTimestamp);
 if(!c||!Number.isSafeInteger(c.expiresAt)||now>c.expiresAt||queue!==c.queue||
  !Number.isFinite(stamp)||stamp>now+30000||stamp>c.expiresAt||
  e.metadata.accountId!==c.account||e.metadata.eventSubscriptionId!==c.subscription||
  e.metadata.eventSchemaVersion!==1||e.source?.type!=='workersAi.model'||e.source?.modelName!==c.model||
  ![c.request,'req-'+c.request].includes(e.payload?.requestId)||![success,failure].includes(e.type))
  return {state:'ignored'};
 if(await has(c.request))return {state:'duplicate'};
 let raw;try{raw=await lookup(c.model,c.request);}catch{return {state:'retry'};}
 const response=raw?.result??raw;
 if(['queued','running'].includes(response?.status))return {state:'retry'};
 if(e.type===failure){
  if(response?.status!=='failed')return {state:'unverified'};
  await save({status:'failed',sha:null,body:null,eventAt:e.metadata.eventTimestamp});
  return {state:'recorded_failure'};
 }
 const rows=response?.responses;
 if(!Array.isArray(rows)||rows.length!==1||rows[0].id!==0||rows[0].external_reference!==c.item||rows[0].success!==true)
  return {state:'unverified'};
 const res=rows[0].result;
 const body=typeof res?.response==='string'?res.response:res?.choices?.[0]?.message?.content;
 if(typeof body!=='string'||!body.trim()||body.length>12000)return {state:'unverified'};
 const sha=hex(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(body)));
 await save({status:'recorded',sha,body,eventAt:e.metadata.eventTimestamp});
 return {state:'recorded'};
}

export default {
 async queue(batch,env){
  const c=typeof env.CONFIG==='string'?JSON.parse(env.CONFIG):env.CONFIG;
  for(const msg of batch.messages){
   try{
    const r=await handleBatchMessage(c,batch.queue,msg.body,{
     now:Date.now(),
     lookup:(model,request_id)=>env.AI.run(model,{request_id},{queueRequest:true}),
     has:async id=>!!await env.TEST_DB.prepare('SELECT request_id FROM h24_ai_return_lab_20261209 WHERE request_id=?').bind(id).first(),
     save:async x=>env.TEST_DB.prepare('INSERT INTO h24_ai_return_lab_20261209(request_id,queue_msg,event_at,observed_at,status,sha256,artifact) VALUES(?,?,?,unixepoch(),?,?,?) ON CONFLICT(request_id) DO NOTHING')
      .bind(c.request,msg.id,x.eventAt,x.status,x.sha,x.body).run()
    });
    if(r.state==='retry')msg.retry({delaySeconds:30});else msg.ack();
   }catch{msg.retry({delaySeconds:30});}
  }
 }
};
