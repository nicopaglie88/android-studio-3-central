import {makeWindowsAuth} from './windows-auth.mjs';
import {fromPrivateWindowsRunner} from './windows-ingress.mjs';
import {makeWindowsCore} from './windows-ledger.mjs';

// Explicit isolated binding only. Never called by the existing CORE fetch or cron.
// The authenticated proofReader has its own identity and reads independently of the runner.
export function bindIsolatedWindowsPilot({db,privateOrigin,proofReader,clock,uuid}){
 if(typeof proofReader?.read!=='function')throw Error('Missing isolated proof source');
 const auth=makeWindowsAuth({db,origin:privateOrigin,clock});
 const core=makeWindowsCore({db,clock,uuid,verifyProduct:async row=>{
  const p=await proofReader.read({claim:row.claim_ref,runner:row.runner,project:row.project_id,task:row.step_id,revision:row.plan_revision,fence:row.fence});
  if(p?.claim!==row.claim_ref||p.runner!==row.runner||p.project!==row.project_id||p.task!==row.step_id||
     p.revision!==row.plan_revision||p.fence!==row.fence||!(p.bytes instanceof Uint8Array)||p.bytes.length<1||p.bytes.length>65536)return null;
  const bytes=new Uint8Array(await crypto.subtle.digest('SHA-256',p.bytes));
  const digest=Array.from(bytes,b=>b.toString(16).padStart(2,'0')).join('');
  return digest===row.expected_digest?{digest,ref:p.ref,execRef:p.execRef,startedAt:p.startedAt,finishedAt:p.finishedAt}:null;
 }});
 return request=>fromPrivateWindowsRunner(request,{H24_V6_WINDOWS_CANDIDATE:'1',WINDOWS_AUTH:auth,WINDOWS_CORE:core});
}
