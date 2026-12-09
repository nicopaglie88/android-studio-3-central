// Normalize a Workflow execution read by its authenticated endpoint. No dispatch or write side effects.
const bounded=(s,n)=>typeof s==='string'&&s.length>0&&s.length<=n&&s.trim()===s;
const stamp=s=>typeof s==='string'&&/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d{1,3})?Z$/.test(s)?Date.parse(s):NaN;
const integer=x=>Number.isSafeInteger(x)&&x>0;
const state=s=>({state:s});
export function normalizeWorkflowExecution(c,e){
 if(c?.scope!=='TEST'||!['api','binding'].includes(c.source)||!bounded(c.workflowId,100)||
   ![c.instanceId,c.versionId,c.step,c.nonce].every(x=>bounded(x,150))||
   !integer(c.receivedAtMs)||!integer(c.returnUntilMs)||c.receivedAtMs>=c.returnUntilMs||
   e?.workflowId!==c.workflowId||e?.instanceId!==c.instanceId)return state('invalid');
 const r=e.result;
 if(r?.versionId!==c.versionId||r?.trigger?.source!==c.source)return state('invalid');
 if(['queued','running','waiting','waitingForPause','paused'].includes(r.status))return state('pending');
 if(['errored','terminated'].includes(r.status))return state('terminal_failure');
 if(r.status!=='complete'||r.success!==true||r.error!=null)return state('invalid');
 const queued=stamp(r.queued),start=stamp(r.start),end=stamp(r.end);
 if(!(c.receivedAtMs<=queued&&queued<=start&&start<=end&&end<=c.returnUntilMs))return state('invalid');
 const steps=Array.isArray(r.steps)?r.steps.filter(x=>x?.name===c.step):[];
 if(steps.length!==1)return state('invalid');
 const step=steps[0], a=step.attempts?.[0], s=stamp(step.start), f=stamp(step.end), as=stamp(a?.start), af=stamp(a?.end);
 if(step.success!==true||step.attempts?.length!==1||a?.success!==true||a.error!=null||
    !(start<=s&&s<=as&&as<=af&&af<=f&&f<=end))return state('invalid');
 const o=r.output;if(o==null||typeof o!=='object'||Array.isArray(o)||o.nonce!==c.nonce)return state('invalid');
 let json;try{json=JSON.stringify(o);}catch{return state('invalid');}
 if(!json||json.length>12000||new TextEncoder().encode(json).length>12000)return state('invalid');
 return Object.freeze({state:'ready',workflowId:e.workflowId,instanceId:e.instanceId,versionId:r.versionId,
   startedMs:as,finishedMs:af,terminalMs:end,artifactJson:json});
}
