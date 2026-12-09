const scalar=(x,n=150)=>typeof x==='string'&&x.length>0&&x.length<=n&&x.trim()===x;
const num=x=>Number.isSafeInteger(x)&&x>0;
const digest=x=>typeof x==='string'&&/^[a-f0-9]{64}$/.test(x);
const state=s=>({state:s});

// Signal may identify a claim only. Ports resolve the exact native receipt and proof gate
// from the one R1 ledger. Initial attestations use a pinned provider read, not callback JSON.
export function makeWorkflowFinish({scope}){
 if(scope!=='TEST')throw Error('workflow_finish_test_only');
 return async (claimRef,p)=>{
  if(!scalar(claimRef))return state('unverified');
  try{
   const a=await p.read(claimRef), e=a?.expected;
   if(a?.claimRef!==claimRef||a.state!=='submitted'||!digest(a.recipeSha)||!e||
     ![e.workflowId,e.instanceId,e.versionId,e.step,e.nonce].every(x=>scalar(x)))return state('unverified');
   if(a.watch==='acknowledged')return state('already_recorded');
   if(a.watch!=='pending')return state('unverified');
   const expected=Object.freeze({...e,scope:'TEST'});
   const view=p.normalize(expected,await p.readNative(expected));
   if(['pending','terminal_failure'].includes(view?.state))return state(view.state);
   if(view?.state!=='ready'||view.workflowId!==e.workflowId||view.instanceId!==e.instanceId||view.versionId!==e.versionId||
      ![view.startedMs,view.finishedMs,view.terminalMs].every(num)||
      !(e.receivedAtMs<=view.startedMs&&view.startedMs<=view.finishedMs&&view.finishedMs<=view.terminalMs&&view.terminalMs<=e.returnUntilMs)||
      !scalar(view.artifactJson,12000))return state('unverified');
   const sha=await p.digest(view.artifactJson);
   if(!digest(sha))return state('unverified');
   const call=Object.freeze({claimRef,instanceId:e.instanceId,workflowId:e.workflowId,versionId:e.versionId,nonce:e.nonce,
      recipeSha:a.recipeSha,startedMs:view.startedMs,finishedMs:view.finishedMs,terminalMs:view.terminalMs,sha256:sha});
   const ok=await p.verify(Object.freeze({...call,artifactJson:view.artifactJson}));
   if(ok?.ok!==true||ok.sha256!==sha||!scalar(ok.ref,2048))return state('unverified');
   const closed=await p.close(Object.freeze({...call,proofRef:ok.ref}));
   if(closed?.state==='conflict')return state('conflict');
   if(closed?.claimRef!==claimRef||closed.instanceId!==e.instanceId||closed.sha256!==sha||closed.watch!=='acknowledged'||
      !['verified','duplicate'].includes(closed.state))return state('reconcile');
   return state(closed.state);
  }catch{return state('reconcile');}
 };
}
