const id=(x,n=150)=>typeof x==='string'&&x.length>0&&x.length<=n&&x.trim()===x;
const num=x=>Number.isSafeInteger(x)&&x>0;
const pinned=['claimRef','project','step','planRevision','policyRevision','source','decision','request','recipient','workflowId','version','instanceId','nonce','recipeSha','expiresAt'];
const claimed=a=>a&&['claimRef','project','step','source','request','recipient','workflowId','version','instanceId'].every(k=>id(a[k]))&&
 ['planRevision','policyRevision','decision','expiresAt'].every(k=>num(a[k]))&&
 typeof a.nonce==='string'&&/^[a-f0-9]{32}$/.test(a.nonce)&&typeof a.recipeSha==='string'&&/^[a-f0-9]{64}$/.test(a.recipeSha);
const same=(a,b)=>a&&b&&pinned.every(k=>a[k]===b[k]);
const within=(a,n)=>a?.quotaVerified===true&&a.zeroCost===true&&num(n)&&n<a.expiresAt;
const identity=['instanceId','workflowId','version','nonce','recipeSha'];
const matches=(native,claim)=>native&&identity.every(k=>native[k]===claim[k]);
const provider=n=>['queued','running','waiting','paused','complete','errored','terminated'].includes(n?.status);
const outcome=s=>({state:s});

// Ports must use the single authoritative R1 transaction. No arbitrary tasks come from the signal or provider.
export function makeWorkflowStart({scope}){
 if(scope!=='TEST')throw Error('workflow_start_test_only');
 return async (claimRef,p)=>{
  if(!id(claimRef))return outcome('not_admitted');
  try{
   const a=await p.read(claimRef);
   if(!claimed(a)||a.claimRef!==claimRef)return outcome('not_admitted');
   if(a.state==='submitted')return outcome('already_recorded');
   // A previous fence may have reached provider even when no response survived.
   let n;
   if(a.state==='entered'){
    n=await p.lookup(Object.freeze(Object.fromEntries(identity.map(k=>[k,a[k]]))));
   }else if(a.state==='reserved'){
    if(!within(a,p.now()))return outcome('not_admitted');
    const f=await p.fence(a);
    if(f?.state!=='entered'||!same(f,a))return outcome('reconcile');
    const live=await p.current(claimRef);
    if(live?.state!=='entered'||!same(live,a)||!within(live,p.now()))return outcome('reconcile');
    // Never retry submit on a lost response. The provider adapter reads back the fixed instance and matching params.
    n=await p.submit(Object.freeze(Object.fromEntries(identity.map(k=>[k,a[k]]))));
   }else return outcome('not_admitted');
   if(!matches(n,a)||!provider(n))return outcome('reconcile');
   const receipt=await p.receipt(a,Object.freeze({...Object.fromEntries(identity.map(k=>[k,n[k]])),status:n.status}));
   if(receipt?.claimRef!==a.claimRef||receipt.watchPending!==true||!matches(receipt,a))return outcome('reconcile');
   return outcome('accepted');
  }catch{return outcome('reconcile');}
 };
}
