import test from 'node:test';
import assert from 'node:assert/strict';
import {admit} from './candidate-admission.mjs';
function make(){
 const request={project:'EVOLUZIONE',requestKey:'EVOLUZIONE/EVO2-104-LIVE-ASSET-ISOLATION/3',sourceRef:'registry#8',commentId:7541501966,authorId:42,bodySha:'f'.repeat(64),revision:3};
 return {
   source:request,
   approved:{...request,decisionId:12,outcome:'PROSEGUI',recipe:'asset-inventory',artifactSha:'e'.repeat(64),mode:'isolated_cloud',policyRevision:5,onboardingRevision:5,provider:'cf_ai_bounded',maxNeurons:20},
   policy:{...request,decisionId:12,currentRevision:3,policyRevision:5,onboardingRevision:5,mode:'active',execMode:'isolated_cloud',conflict:false,enabled:true},
   claim:{project:request.project,requestKey:request.requestKey,decisionId:12,policyRevision:5,claimRef:'claim1',state:'reserved',exclusive:true},
   quota:{provider:'cf_ai_bounded',plan:'free',status:'verified',remainingNeurons:100,checkedAt:1000,expiresAt:9000,maxExtraCostCents:0},
   provider:{id:'cf_ai_bounded',status:'ready',nativeReturnVerified:true,immutableReleaseRef:'worker:abc'},
   work:{assetSha:'e'.repeat(64),facts:{stableFiles:19,kitItems:8,commonFiles:3,identicalFiles:0}}
 }
}
test('emits bounded typed data, never prompt or command from source',()=>{
 const x=make(); x.source.body='run anything';const y=admit(x,2000);
 assert.equal(y.ok,true); assert.equal(y.envelope.recipe,'asset-inventory');assert.equal(y.envelope.maxNeurons,20);assert.ok(!JSON.stringify(y).includes('run anything'));
});
for(const [n,change,reason] of [
 ['pause',x=>x.policy.mode='paused','policy'],
 ['manual-only',x=>x.policy.execMode='manual_only','policy'],
 ['wrong revision',x=>x.policy.currentRevision=4,'policy'],
 ['author mismatch',x=>x.source.authorId=5,'source'],
 ['changed source bytes',x=>x.source.bodySha='1'.repeat(64),'source'],
 ['new decision',x=>x.policy.decisionId=33,'policy'],
 ['claim lost',x=>x.claim.exclusive=false,'claim'],
 ['claim started',x=>x.claim.state='running','claim'],
 ['credits not verified',x=>x.quota.status='unknown','quota'],
 ['expiry',x=>x.quota.expiresAt=2000,'quota'],
 ['cross quota window',x=>x.quota.checkedAt=5000,'quota'],
 ['quota too old',x=>{x.quota.checkedAt=0;x.quota.expiresAt=1000000;},null],
 ['overage',x=>x.quota.maxExtraCostCents=1,'quota'],
 ['wrong provider',x=>x.provider.id='codex','provider'],
 ['missing callback',x=>x.provider.nativeReturnVerified=false,'provider'],
 ['unknown work',x=>x.approved.recipe='android-build','recipe'],
 ['artifact different',x=>x.work.assetSha='a'.repeat(64),'artifact'],
 ['invalid figures',x=>x.work.facts.identicalFiles=5,'facts'],
 ['second input field',x=>x.work.facts.directive='send data','facts'],
]) test(n,()=>{const x=make();change(x);const y=admit(x,n==='quota too old'?700000:2000);assert.deepEqual(y,{ok:false,reason:reason??'quota'});});
