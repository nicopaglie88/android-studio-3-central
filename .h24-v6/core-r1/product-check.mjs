import assert from 'node:assert/strict';
import {spawnSync} from 'node:child_process';
import {mkdtempSync,writeFileSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {inspectProduct,sha} from './product.mjs';
import {makeGitHub,manifestFingerprint,verifiedCommit} from './transport.mjs';
const a={project_id:'EVOLUZIONE',step_id:'EVO2-104-SYNC-DIAG-OFFLINE',plan_revision:1,operation:'sync-diagnosis',
 repo_full:'private/fixture',repo_id:21,workflow_id:22,head:'e'.repeat(40),branch:'h24-v6/fixture'};
a.proof_digest=await manifestFingerprint(a.head,a.workflow_id,a.operation);
const c='a'.repeat(64),run={id:123,event:'workflow_dispatch',display_title:'H24-V6 '+c,repository:{id:21},workflow_id:22,head_sha:a.head,head_branch:a.branch,
 run_attempt:1,status:'completed',conclusion:'success',run_started_at:'2026-12-08T03:00:00Z',updated_at:'2026-12-08T03:00:10Z'};
const env={...process.env,PROJECT:a.project_id,STEP:a.step_id,REVISION:'1',CORRELATION:c,GITHUB_RUN_ID:String(run.id),GITHUB_SHA:a.head,TZ:'Europe/Rome'};
const sh=(script,...args)=>{
 const r=spawnSync(process.execPath,[new URL(script,import.meta.url).pathname,...args],{env,encoding:'utf8'});
 assert.equal(r.status,0,r.stderr);return r.stdout;
};
const d=mkdtempSync(join(tmpdir(),'h24-bytes-'));let line;
try{const p=join(d,'report.json'); writeFileSync(p,sh('./diagnosis/run.mjs')); line=sh('./emit-product.mjs',a.operation,p);}
finally{rmSync(d,{recursive:true,force:true});}
const product=await inspectProduct('2026-12-08T03:00:05.0000000Z '+line,a,c,run);assert.ok(product.productHash);
assert.equal((await inspectProduct(line+line,a,c,run)).invalid,true);
assert.equal((await inspectProduct(line,{...a,plan_revision:2},c,run)).invalid,true);
assert.equal((await inspectProduct(line.replace(/ ([a-f0-9])/,(_,x)=>' '+(x==='0'?'1':'0')),a,c,run)).invalid,true);
const wrong=JSON.parse(product.productBytes);wrong.result.acceptance=true;
const reencoded=Buffer.from(JSON.stringify(wrong));
assert.equal((await inspectProduct('H24_PRODUCT_V1 '+await sha(reencoded)+' '+reencoded.toString('base64'),a,c,run)).invalid,true);
const signed='https://native-fixture.blob.core.windows.net/one-hop';
let hop=0;
const gh=makeGitHub({token:'fixture-no-real-token',fetch:async(url,opt)=>{
 if(url===signed){hop++;assert.equal(opt.credentials,'omit');assert.equal(opt.headers,undefined);return new Response(line);}
 if(url.endsWith('/jobs/55/logs'))return new Response(null,{status:302,headers:{location:signed}});
 assert.ok(url.includes('/actions/runs/123/jobs'));
 return Response.json({total_count:1,jobs:[{id:55,run_id:123,head_sha:a.head,name:'verify-source-checkpoint',conclusion:'success',
 steps:['Require exact authorization','Diagnose Zepp and Fitbit build 104'].map(name=>({name,conclusion:'success'}))}]});
}});
const proof=await gh.readProof(a,c,run);assert.equal(hop,1);assert.equal(proof.productHash,product.productHash);
assert.ok(verifiedCommit(a,c,run,proof,Date.parse(run.updated_at)/1000+1));
console.log('PASS product: native job/readback mocked, report bytes, run/revision, merit, duplicates and no credential forwarding');
