import assert from 'node:assert/strict';
import {cycle} from './cycle.mjs';
import {digest} from './transport.mjs';
const now=1796698500, a={claim_ref:'previous',native_run:88,provider_entered_at:now-50,repo_full:'repo/fixture',repo_id:21,workflow_id:22,
 head:'a'.repeat(40),branch:'h24-v6/fixture',proof_digest:'b'.repeat(64),operation:'commit-offline',project_id:'P',step_id:'A',plan_revision:1};
a.correlation=await digest(a);
const successor={...a,step_id:'B',native_run:null};
const run={id:88,workflow_id:22,repository:{id:21},head_sha:a.head,head_branch:a.branch,event:'workflow_dispatch',
 display_title:'H24-V6 '+a.correlation,run_attempt:1,status:'completed',conclusion:'success',
 run_started_at:new Date((now-45)*1000).toISOString(),updated_at:new Date((now-5)*1000).toISOString()};
let closed=false,sends=0,preflights=0;
const ledger={open:async id=>id===a.claim_ref&&!closed?[a]:[],eligible:async()=>[{...successor,step_id:'UNRELATED'},successor],
 close:async()=>{if(closed)return false;closed=true;return true;},completed:async()=>({next_project:'P',next_step:'B',next_revision:1}),
 reserve:async q=>{assert.equal(q.step_id,'B');return true;},begin:async()=>true,authorizable:async()=>true,noteRun:async()=>true};
const provider={read:async()=>run,readProof:async()=>({authenticated:true,runId:88,commit:a.head,correlation:a.correlation,digest:a.proof_digest}),
 preflight:async()=>{preflights++;return true},dispatch:async()=>{sends++;return 89;}};
const go=(run,launch=true)=>cycle({kind:'private_completion_hint',hint:{claim:a.claim_ref,run},at:now,ledger,provider,launch,now:()=>now,uuid:()=>String(sends+1)});
assert.deepEqual(await go(999),[]);
const events=await go(88);assert.equal(events[0].verifiedAt-events[0].providerFinishedAt,5);assert.equal(events[1].run,89);
assert.deepEqual(await go(88),[]);assert.equal(sends,1);assert.equal(preflights,1);
closed=false;const stopped=await go(88,false);assert.equal(stopped.length,1);assert.equal(sends,1);
console.log('PASS completion hint: canonical readback, duplicate ignored, successor only, stop preserves readback, latency recorded');
