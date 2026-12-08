import {inspectProduct} from './product.mjs';
const int=n=>Number.isSafeInteger(n)&&n>0;
const hex=(s,n)=>typeof s==='string'&&s.length===n&&/^[0-9a-f]+$/.test(s);
const allowed=a=>a&&/^[A-Za-z0-9][A-Za-z0-9-]{0,38}\/[A-Za-z0-9][A-Za-z0-9_.-]{0,99}$/.test(a.repo_full)&&int(a.repo_id)&&int(a.workflow_id)&&
 /^h24-v6\/[A-Za-z0-9][A-Za-z0-9._-]{0,70}$/.test(a.branch)&&hex(a.head,40)&&hex(a.proof_digest,64);
const sha=async x=>[...new Uint8Array(await crypto.subtle.digest('SHA-256',new TextEncoder().encode(x)))].map(a=>a.toString(16).padStart(2,'0')).join('');
export const digest=a=>sha(JSON.stringify(['H24-V6-R1',a.project_id,a.step_id,a.plan_revision,a.policy_revision,a.request_key,a.decision_id,a.repo_id,a.workflow_id,a.branch,a.head,a.proof_digest,a.operation,a.read_scope??null]));
const mime='application/vnd.github+json';
const epoch=x=>Number.isFinite(Date.parse(x))?Math.floor(Date.parse(x)/1000):null;
const proofStep=op=>op==='sync-diagnosis'?'Diagnose Zepp and Fitbit build 104':'Verify the offline update contract',guardStep='Require exact authorization';
const operations=new Set(['commit-offline','sync-diagnosis','update-offline']);
export const manifestFingerprint=(head,workflow,op='commit-offline')=>sha(JSON.stringify(['github-workflow-verified-commit-v2',head,workflow,op,guardStep,proofStep(op)]));
export function matches(a,c,run){
 return allowed(a)&&hex(c,64)&&int(run?.id)&&run.repository?.id===a.repo_id&&run.workflow_id===a.workflow_id&&run.head_sha===a.head&&run.head_branch===a.branch&&
 run.event==='workflow_dispatch'&&run.display_title==='H24-V6 '+c&&run.run_attempt===1;
}
export function verifiedCommit(a,c,run,proof,now){
 if(!matches(a,c,run)||run.status!=='completed'||run.conclusion!=='success')return null;
 const startedAt=epoch(run.run_started_at),finishedAt=epoch(run.updated_at);
 if(!int(startedAt)||!int(finishedAt)||finishedAt<startedAt||finishedAt>now||!proof?.authenticated||
  (a.operation!=='commit-offline'&&(!hex(proof.productHash,64)||typeof proof.productBytes!=='string'))||
  proof.runId!==run.id||proof.commit!==a.head||proof.digest!==a.proof_digest||proof.correlation!==c)return null;
 return {kind:'commit',id:run.id,repoId:a.repo_id,repoFull:a.repo_full,workflowId:a.workflow_id,head:a.head,digest:a.proof_digest,correlation:c,startedAt,finishedAt,productHash:proof.productHash,productBytes:proof.productBytes};
}
export function makeGitHub({token,origin='https://api.github.com',fetch=globalThis.fetch}){
 if(origin!=='https://api.github.com'||typeof token!=='string'||!token.trim()||/[\x00-\x1f\x7f]/.test(token.trim()))throw Error('provider_config');
 const api=async(a,path,m='GET',body)=>{
  if(!allowed(a))return null;
  const controller=new AbortController(),timer=setTimeout(()=>controller.abort(),7500);
  try{
   const r=await fetch(origin+'/repos/'+a.repo_full+path,{method:m,redirect:'manual',signal:controller.signal,
    headers:{Authorization:'Bearer '+token.trim(),Accept:mime,'User-Agent':'H24-V6','X-GitHub-Api-Version':'2026-03-10','Content-Type':'application/json'},
    body:body?JSON.stringify(body):undefined});
   if(r.status!==200)return {status:r.status};
   const v=await r.json();return {status:200,data:v};
  }catch{return null;}finally{clearTimeout(timer);}
 };
 const log=async(a,job)=>{
  if(!allowed(a)||!int(job))return null;
  const abort=AbortSignal.timeout(7500), path='/actions/jobs/'+job+'/logs';
  try {
   let res=await fetch(origin+'/repos/'+a.repo_full+path,{redirect:'manual',signal:abort,
    headers:{Authorization:'Bearer '+token.trim(),Accept:mime,'User-Agent':'H24-V6','X-GitHub-Api-Version':'2026-03-10'}});
   if(res.status===302){
    const u=new URL(res.headers.get('location')??'');
    if(u.protocol!=='https:'||u.port||u.username||u.password||u.hash||
      !(/\.blob\.core\.windows\.net$/.test(u.hostname)||/\.actions\.githubusercontent\.com$/.test(u.hostname)))return null;
    // Signed one-hop URL only; never forward auth, cookies, or any secret.
    res=await fetch(u.href,{redirect:'error',signal:abort,credentials:'omit'});
   }
   if(res.status!==200||!res.body)return null;
   const r=res.body.getReader(), d=new TextDecoder('utf-8',{fatal:true});let total=0,out='';
   while(true){const {value,done}=await r.read();if(done)break;total+=value.byteLength;
    if(total>262144){await r.cancel();return {invalid:true};}out+=d.decode(value,{stream:true});}
   return {text:out+d.decode()};
  }catch{return null;}
 };
 return {
  async preflight(a){
   if(!allowed(a))return false;
   const r=await api(a,'/'),w=await api(a,'/actions/workflows/'+a.workflow_id);
   return r?.data?.id===a.repo_id&&r.data.private===true&&w?.data?.id===a.workflow_id&&
    w.data.path==='.github/workflows/h24-v6-project-executor.yml'&&w.data.state==='active';
  },
  async dispatch(a,c){
   if(!allowed(a)||!operations.has(a.operation)||!hex(c,64))return null;
   const r=await api(a,'/actions/workflows/'+a.workflow_id+'/dispatches','POST',{ref:a.branch,inputs:{project:a.project_id,step:a.step_id,correlation:c,expected_head:a.head,...(a.operation==='commit-offline'?{}:{revision:String(a.plan_revision)})}});
   return int(r?.data?.workflow_run_id)?r.data.workflow_run_id:null; // 204 and any timeout require readback; never resend.
  },
  async findExact(a,c){
   if(!allowed(a)||!hex(c,64))return null;
   const hits=[], scanned=new Set();let total=null;
   for(let page=1;page<=4;page++){
    const r=await api(a,'/actions/workflows/'+a.workflow_id+'/runs?event=workflow_dispatch&head_sha='+a.head+'&per_page=50&page='+page);
    const v=r?.data,items=v?.workflow_runs;if(!Array.isArray(items)||!Number.isInteger(v.total_count)||v.total_count>200)return null;
    if(total!==null&&total!==v.total_count)return null;total=v.total_count;
    for(const y of items){if(!int(y?.id)||scanned.has(y.id))return null;scanned.add(y.id);if(matches(a,c,y))hits.push(y);}
    if(hits.length>1||scanned.size>total)return null;
    if(scanned.size===total)return hits.length===1?hits[0]:null;
    if(items.length<50)return null;
   }
   return null;
  },
  async read(a,n){
   if(!int(n))return null;const p=await api(a,'/actions/runs/'+n);return p?.data?.id===n?p.data:null;
  },
  async readProof(a,c,run){
   if(!matches(a,c,run)||run.status!=='completed'||run.conclusion!=='success')return null;
   const r=await api(a,'/actions/runs/'+run.id+'/jobs?filter=latest&per_page=20');
   const jobs=r?.data?.jobs;
   if(!Array.isArray(jobs))return null;
   if(r.data.total_count!==1||jobs.length!==1)return {invalid:true};
   const j=jobs[0], ok=name=>j.steps?.filter(q=>q.name===name&&q.conclusion==='success').length===1;
   if(j.run_id!==run.id||j.head_sha!==a.head||j.name!=='verify-source-checkpoint'||j.conclusion!=='success'||!ok(guardStep)||!operations.has(a.operation)||!ok(proofStep(a.operation)))return {invalid:true};
   const fingerprint=await manifestFingerprint(j.head_sha,a.workflow_id,a.operation);
   if(fingerprint!==a.proof_digest)return {invalid:true};
   let product={};
   if(a.operation!=='commit-offline'){
    const contents=await log(a,j.id); if(!contents||contents.invalid)return contents;
    product=await inspectProduct(contents.text,a,c,run);if(product.invalid)return product;
   }
   return {authenticated:true,runId:run.id,commit:j.head_sha,correlation:c,digest:fingerprint,...product};
  }
 };
}
