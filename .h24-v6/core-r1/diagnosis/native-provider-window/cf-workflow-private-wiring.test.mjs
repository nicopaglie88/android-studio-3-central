import assert from 'node:assert/strict';
import test from 'node:test';
import {createWorkflowMetadataReader} from './cf-workflow-private-wiring.mjs';
const cfg={scope:'TEST',accountId:'1'.repeat(32),workflowName:'h24-closed',workerScript:'h24-closed',workflowId:'logical',version:'graph-v',workerReleaseId:'worker-v'};
const expected={workflowId:'logical',version:'graph-v',workflowName:cfg.workflowName,workerScript:cfg.workerScript};
const p='/accounts/'+cfg.accountId+'/workflows/'+cfg.workflowName;
function stub(changed={}){
 const calls=[];
 const http=async (url,opt)=>{
  calls.push([url,opt.method,opt.redirect,opt.headers.Authorization==='Bearer mock-firewall-secret']);
  let result;
  if(url.endsWith('/deployments'))result=changed.deployments??{deployments:[{versions:[{version_id:'worker-v',percentage:100}]}]};
  else if(url.endsWith('/versions'))result=changed.versions??[{id:'graph-v'}];
  else if(url.endsWith('/instances/abc'))result={versionId:'graph-v'};
  else result={id:'logical',script_name:cfg.workerScript,jurisdiction:'eu',...changed.workflow};
  return {ok:true,json:async()=>({success:true,result})};
 };
 return {access:createWorkflowMetadataReader(cfg,'mock-firewall-secret',http),calls};
}
test('only fixed HTTPS readback path, and exactly one pinned 100 percent release',async()=>{
 const x=stub();
 assert.equal(await x.access.read(p+'/instances/../outside'),null);
 assert.equal(await x.access.read('https://outside.test'),null);
 assert.equal(x.calls.length,0);
 assert.equal((await x.access.read(p+'/instances/abc')).result.versionId,'graph-v');
 assert.equal(await x.access.pin(expected),true);
 assert.equal(x.calls.length,4);
 assert.ok(x.calls.every(([u,m,r,a])=>u.startsWith('https://api.cloudflare.com/client/v4/')&&m==='GET'&&r==='error'&&a));
});
test('mixed or wrong deployment and graph versions cannot pass',async()=>{
 for(const patch of [{versions:[{id:'other'}]},{deployments:{deployments:[{versions:[{version_id:'worker-v',percentage:50},{version_id:'other',percentage:50}]}]}},{workflow:{jurisdiction:'us'}}]){
  const x=stub(patch);assert.equal(await x.access.pin(expected),false);
 }
});
