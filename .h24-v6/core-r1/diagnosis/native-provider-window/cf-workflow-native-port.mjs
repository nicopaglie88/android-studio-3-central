const validName=x=>typeof x==='string'&&/^[a-z0-9][a-z0-9-]{0,62}$/.test(x);
const validId=x=>typeof x==='string'&&/^[A-Za-z0-9_][A-Za-z0-9_-]{0,99}$/.test(x)&&!/^cf_[a-f0-9]{64}$/.test(x);
const digest=(x,n)=>typeof x==='string'&&x.length===n&&/^[a-f0-9]+$/.test(x);
const statuses=new Set(['queued','running','waiting','waitingForPause','paused','complete','errored','terminated']);
// The binding is the only write capability. READ uses an independently bound read-only provider credential.
// PIN verifies the currently served script/version outside the Workflow result.
export function makeBoundWorkflowProvider(c,p) {
 if(c?.scope!=='TEST'||!digest(c.accountId,32)||!validName(c.workflowName)||c.workerScript!==c.workflowName||
  !validId(c.workflowId)||!validId(c.version)||typeof p?.read!=='function'||typeof p?.pin!=='function'||typeof p?.lastGate!=='function'||
  typeof p?.bind?.create!=='function')throw Error('test_provider_configuration_missing');
 const base='/accounts/'+c.accountId+'/workflows/'+c.workflowName+'/instances/';
 const admitted=x=>x?.workflowId===c.workflowId&&x.version===c.version&&validId(x.instanceId)&&digest(x.nonce,32)&&digest(x.recipeSha,64);
 const identity=x=>Object.freeze({instanceId:x.instanceId,workflowId:x.workflowId,version:x.version,nonce:x.nonce,recipeSha:x.recipeSha});
 const lookup=async x=>{
  if(!admitted(x))return null;
  try{
   const a=identity(x), raw=await p.read(base+encodeURIComponent(a.instanceId)), result=raw?.result;
   if(raw?.success!==true||result?.versionId!==a.version||result.trigger?.source!=='binding'||!statuses.has(result.status))return null;
   let params=result.params;
   if(typeof params==='string'&&params.length<500)params=JSON.parse(params);
   if(!params||typeof params!=='object'||Array.isArray(params)||Object.keys(params).length!==2||
     params.nonce!==a.nonce||params.recipeSha!==a.recipeSha)return null;
   return Object.freeze({...a,status:result.status});
  }catch{return null;}
 };
 return Object.freeze({
  lookup,
  async submit(x){
   if(!admitted(x))return null;
   const a=identity(x);
   try{
    if(await p.pin(Object.freeze({workflowName:c.workflowName,workerScript:c.workerScript,workflowId:a.workflowId,version:a.version}))!==true)return null;
    if(await p.lastGate(a)!==true)return null;
    const r=await p.bind.create({id:a.instanceId,params:{nonce:a.nonce,recipeSha:a.recipeSha}});
    if(r?.id!==a.instanceId)return null;
   }catch{return null;} // Any ambiguity leaves the prior fence in reconcile; this never calls create again.
   return lookup(a);
  }
 });
}
