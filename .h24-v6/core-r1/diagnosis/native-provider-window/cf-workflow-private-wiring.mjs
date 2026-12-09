import {makeWorkflowStart} from './cf-workflow-start.mjs';
import {makeWorkflowD1Ports} from './cf-workflow-start-d1.mjs';
import {makeBoundWorkflowProvider} from './cf-workflow-native-port.mjs';
import {makeWorkflowFinish} from './cf-workflow-finish.mjs';
import {makeWorkflowFinishD1Ports} from './cf-workflow-finish-d1.mjs';
import {makeWorkflowNext} from './cf-workflow-next.mjs';
import {makeWorkflowRelay} from './cf-workflow-relay.mjs';

const origin='https://api.cloudflare.com/client/v4';
const valid=x=>typeof x==='string'&&/^[A-Za-z0-9_-]{1,100}$/.test(x);
const terminalTypes=['workflow_completed','workflow_errored','workflow_terminated'];
const outcome=state=>({state});
export function createWorkflowMetadataReader(cfg,secret,http=fetch){
 if(cfg?.scope!=='TEST'||!/^[a-f0-9]{32}$/.test(cfg.accountId)||
  !valid(cfg.workflowName)||cfg.workerScript!==cfg.workflowName||!valid(cfg.workerReleaseId)||typeof secret!=='string'||!secret)
  throw Error('workflow_metadata_reader_missing');
 const base='/accounts/'+cfg.accountId;
 const workflow=base+'/workflows/'+cfg.workflowName;
 const instances=workflow+'/instances/';
 const deploys=base+'/workers/scripts/'+cfg.workerScript+'/deployments';
 async function get(path){
  const res=await http(origin+path,{method:'GET',headers:{Authorization:'Bearer '+secret},redirect:'error'});
  if(!res?.ok)return null;
  const json=await res.json();
  return json?.success===true?json:null;
 }
 return Object.freeze({
  async read(path){return typeof path==='string'&&path.startsWith(instances)&&valid(path.slice(instances.length))?get(path):null;},
  async pin(expected){
   if(expected.workflowId!==cfg.workflowId||expected.workflowName!==cfg.workflowName||expected.workerScript!==cfg.workerScript||expected.version!==cfg.version)return false;
   const [w,g,d]=await Promise.all([get(workflow),get(workflow+'/versions'),get(deploys)]);
   const release=d?.result?.deployments?.[0]??d?.result?.[0];
   const sole=release?.versions?.length===1?release.versions[0]:null;
   return w?.result?.id===cfg.workflowId&&w.result.script_name===cfg.workerScript&&w.result.jurisdiction==='eu'&&
    g?.result?.[0]?.id===cfg.version&&sole?.version_id===cfg.workerReleaseId&&sole.percentage===100;
  }
 });
}
export function makePrivateWorkflowRelay({cfg,env,catalog,verify,http=fetch,freshClaim=()=>crypto.randomUUID().replace(/-/g,'')}){
 if(cfg?.scope!=='TEST'||cfg.enabled!==true||!valid(cfg.safetyMarker)||!env?.TEST_DB||!env?.WORKFLOW||!env?.RELAY_QUEUE||typeof catalog!=='function'||typeof verify!=='function')
  throw Error('workflow_test_relay_unarmed');
 // Keep this secret on the relay Worker, never on the immutable executor script/version.
 const access=createWorkflowMetadataReader(cfg,env.WORKFLOW_METADATA_READ,http);
 const provider=makeBoundWorkflowProvider(cfg,{...access,bind:env.WORKFLOW,
  async lastGate(a){
   const row=await env.TEST_DB.prepare(`SELECT claim_ref FROM h24_v6_workflow_current_test WHERE stage='entered'
    AND workflow_id=? AND workflow_version=? AND instance_id=? AND nonce=? AND recipe_sha=?`)
    .bind(a.workflowId,a.version,a.instanceId,a.nonce,a.recipeSha).first();
   return !!row?.claim_ref;
  }});
 const d1=makeWorkflowD1Ports({scope:'TEST',db:env.TEST_DB,provider});
 const finishD1=makeWorkflowFinishD1Ports({scope:'TEST',db:env.TEST_DB,catalog,verify,
  readNative:async e=>{
   if(e.workflowId!==cfg.workflowId||e.versionId!==cfg.version||!valid(e.instanceId))return null;
   const path='/accounts/'+cfg.accountId+'/workflows/'+cfg.workflowName+'/instances/'+e.instanceId;
   const r=await access.read(path);
   return r?{workflowId:e.workflowId,instanceId:e.instanceId,result:r.result}:null;
  }});
 const start=makeWorkflowStart({scope:'TEST'});
 const finish=makeWorkflowFinish({scope:'TEST'});
 const next=makeWorkflowNext({scope:'TEST',db:env.TEST_DB,freshClaim});
 const relay=makeWorkflowRelay({scope:'TEST',queue:cfg.queue});
 const ports={
   start:id=>start(id,d1),finish:id=>finish(id,finishD1),next,
   async send(body){await env.RELAY_QUEUE.send(body);return true;},
   async waitTerminal(id){
    const row=await finishD1.read(id);
    if(row?.state!=='submitted'||row.expected?.workflowId!==cfg.workflowId||row.expected.versionId!==cfg.version)return outcome('unverified');
    if(row.watch==='acknowledged')return {state:'terminal',claimRef:id};
    const selected=row.expected.instanceId;
    if(!valid(selected))return outcome('unverified');
    const inst=await env.WORKFLOW.get(selected);
    using events=await inst.subscribe({filter:terminalTypes});
    let timer;
    try{
     const x=await Promise.race([events.next(),new Promise(resolve=>{timer=setTimeout(()=>resolve(null),8000);})]);
     return !x?.done&&x?.value?.instanceId===selected&&terminalTypes.includes(x.value.type)?{state:'terminal',claimRef:id}:outcome('pending');
    }finally{if(timer)clearTimeout(timer);}
   }
 };
 return Object.freeze({async queue(batch){
  const marker=await env.TEST_DB.prepare("SELECT marker FROM h24_v6_test_workflow_safe_marker WHERE marker=?").bind(cfg.safetyMarker).first();
  if(marker?.marker!==cfg.safetyMarker)throw Error('wrong_test_database');
  for(const msg of batch.messages){
   // Nonterminal/uncertain cases rest in the existing R1 recovery read, not repeated cloud invocations.
   await relay(batch.queue,msg.body,ports);
   msg.ack();
  }
 }});
}
