import {makeWorkflowStart} from './cf-workflow-start.mjs';
import {makeWorkflowD1Ports} from './cf-workflow-start-d1.mjs';
import {makeWorkflowFinish} from './cf-workflow-finish.mjs';
import {makeWorkflowFinishD1Ports} from './cf-workflow-finish-d1.mjs';
import {makeWorkflowNext} from './cf-workflow-next.mjs';
import {makeWorkflowRelay} from './cf-workflow-relay.mjs';
import {normalizeBoundWorkflowEvents} from './cf-workflow-binding-events.mjs';
const types=['workflow_started','attempt_started','attempt_completed','attempt_errored','workflow_completed','workflow_errored','workflow_terminated'];
const final=new Set(['workflow_completed','workflow_errored','workflow_terminated']);
const statuses=new Set(['queued','running','waiting','waitingForPause','paused','complete','errored','terminated']);
const state=state=>({state});
export function makePrivateWorkflowRelay({cfg,env,catalog,verify,freshClaim=()=>crypto.randomUUID().replace(/-/g,'')}){
 if(cfg?.scope!=='TEST'||cfg.enabled!==true||!env?.TEST_DB||!env?.WORKFLOW||!env?.RELAY_QUEUE||!env?.EXEC_ATTEST||typeof catalog!=='function'||typeof verify!=='function')
  throw new Error('test_rpc_unarmed');
 const att=async()=>{const r=await env.EXEC_ATTEST.info();return r?.id===cfg.workerReleaseId&&r.scope==='h24-r32-closed-test';};
 const cache=new Map();
 const trace=async (event,data)=>env.TEST_DB.prepare("INSERT INTO h24_e2e_r32_relay_trace(event,detail) VALUES(?,?) ON CONFLICT(event) DO NOTHING")
  .bind(event,JSON.stringify(data)).run();
 async function readEvents(instanceId,stop){
  const events=[];
  const inst=await env.WORKFLOW.get(instanceId);
  using listener=await inst.subscribe({filter:types});
  const deadline=Date.now()+8000;
  let timer;
  try{
   while(events.length<32){
    let result;
    try{result=await Promise.race([listener.next(),new Promise(resolve=>{timer=setTimeout(()=>resolve(null),Math.max(1,deadline-Date.now()));})]);}
    finally{if(timer)clearTimeout(timer);}
    if(!result||result.done||!result.value)break;
    const event=result.value;
    if(event.instanceId!==instanceId||!types.includes(event.type))return [];
    events.push(event);
    if(stop(event))break;
   }
  }finally{if(timer)clearTimeout(timer);}
  return events;
 }
 const verifyCatalog=x=>x?.workflowId===cfg.workflowId&&x.version===cfg.version&&/^[a-zA-Z0-9_-]{1,100}$/.test(x.instanceId)
 const admitted=async a=>{
  const x=await env.TEST_DB.prepare("SELECT claim_ref FROM h24_v6_workflow_current_test WHERE stage='entered' AND workflow_id=? AND workflow_version=? AND instance_id=? AND nonce=? AND recipe_sha=?")
   .bind(a.workflowId,a.version,a.instanceId,a.nonce,a.recipeSha).first();
  return !!x?.claim_ref;
 };
 const provider={
  async submit(a){
   try{
    if(!verifyCatalog(a)||!await att()||!await admitted(a)){await trace('start-denied:'+a.instanceId,{scope:'rpc-or-policy'});return null;}
    const r=await env.WORKFLOW.create({id:a.instanceId,params:{nonce:a.nonce,recipeSha:a.recipeSha}});
    if(r?.id!==a.instanceId)return null;
    const v=await r.status();
    if(!statuses.has(v?.status))return null;
    await trace('native-accepted:'+a.instanceId,{status:v.status,release:cfg.workerReleaseId,graphPin:cfg.version});
    return {...a,status:v.status};
   }catch(e){await trace('start-error:'+a.instanceId,{class:e?.name??'Error',message:String(e?.message??'').slice(0,160)});return null;}
  },
  async lookup(a){
   if(!verifyCatalog(a)||!await att())return null;
   const events=await readEvents(a.instanceId,x=>x.type==='workflow_started'||final.has(x.type));
   let p=events.find(x=>x.type==='workflow_started')?.params;
   if(typeof p==='string'&&p.length<500)p=JSON.parse(p);
   if(p?.nonce!==a.nonce||p.recipeSha!==a.recipeSha)return null;
   const inst=await env.WORKFLOW.get(a.instanceId);
   const v=await inst.status();
   return statuses.has(v?.status)?{...a,status:v.status}:null;
  }
 };
 const d1=makeWorkflowD1Ports({scope:'TEST',db:env.TEST_DB,provider});
 const finishD1=makeWorkflowFinishD1Ports({scope:'TEST',db:env.TEST_DB,catalog,verify,
  readNative:async()=>null});
 // The graph is fixed by static deployment and audited outside the RPC; binding events attest the Worker release.
 // Read the immutable recipe digest via the pinned intent for the normalizer.
 finishD1.readNative=async e=>{
  const x=await env.TEST_DB.prepare("SELECT recipe_sha FROM h24_v6_workflow_intent_test WHERE instance_id=? AND stage='submitted'").bind(e.instanceId).first();
  return {events:cache.get(e.instanceId)??await readEvents(e.instanceId,y=>final.has(y.type)),recipeSha:x?.recipe_sha};
 };
 finishD1.normalize=(e,r)=>{
  if(e.workflowId!==cfg.workflowId||e.versionId!==cfg.version)return state('invalid');
  const v=normalizeBoundWorkflowEvents({scope:'TEST',instanceId:e.instanceId,releaseId:cfg.workerReleaseId,step:e.step,nonce:e.nonce,
      recipeSha:r?.recipeSha,openedAt:e.receivedAtMs,returnBefore:e.returnUntilMs},r?.events);
  return v.state==='ready'?{...v,workflowId:e.workflowId,versionId:e.versionId}:v;
 };
 const start=makeWorkflowStart({scope:'TEST'});
 const finish=makeWorkflowFinish({scope:'TEST'});
 const next=makeWorkflowNext({scope:'TEST',db:env.TEST_DB,freshClaim});
 const relay=makeWorkflowRelay({scope:'TEST',queue:cfg.queue});
 const ports={
   start:id=>start(id,d1),finish:id=>finish(id,finishD1),next,
   async send(body){await env.RELAY_QUEUE.send(body);return true;},
   async waitTerminal(id){
    const row=await finishD1.read(id);
    if(row?.state!=='submitted'||row.expected?.workflowId!==cfg.workflowId||row.expected.versionId!==cfg.version)return state('unverified');
    if(row.watch==='acknowledged')return {state:'terminal',claimRef:id};
    const selected=row.expected.instanceId;
    if(!await att())return state('unverified');
    try{
     const events=await readEvents(selected,x=>final.has(x.type));
     cache.set(selected,events);
     await trace('events:'+selected,events.map(x=>({type:x.type,id:x.eventId,ts:x.timestamp,name:x.stepName??null,
       attempt:x.attempt??null,hasParams:!!x.params,error:x.error?.message??null})));
     return events.some(x=>final.has(x.type))?{state:'terminal',claimRef:id}:state('pending');
    }catch(e){await trace('subscribe-error:'+selected,{class:e?.name??'Error',message:String(e?.message??'').slice(0,160)});return state('reconcile');}
   }
 };
 return Object.freeze({async queue(batch){
  const marker=await env.TEST_DB.prepare("SELECT marker FROM h24_v6_test_workflow_safe_marker WHERE marker=?").bind(cfg.safetyMarker).first();
  if(marker?.marker!==cfg.safetyMarker)throw new Error('wrong_test_database');
  for(const msg of batch.messages){
   const out=await relay(batch.queue,msg.body,ports);
   if(batch.queue===cfg.queue&&/^[a-zA-Z0-9_-]{1,150}$/.test(msg.body?.claimRef??''))
     await trace('relay:'+msg.body.kind+':'+msg.body.claimRef,{state:out.state});
   msg.ack();
  }
 }});
}
