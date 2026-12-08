import {readFileSync as file} from 'node:fs';
import {createHash} from 'node:crypto';
import assert from 'node:assert/strict';
const [mode,path]=process.argv.slice(2);
let result;
if(mode==='sync-diagnosis'){
 const r=JSON.parse(file(path,'utf8'));
 assert.equal(r.scope,'pinned-exact-source-slice');
 assert.equal(r.reproduced.length,1);assert.equal(r.reproduced[0].id,'GENERIC_FALSE_SUCCESS');
 assert.equal(r.controls.length,4);assert.ok(r.hypotheses.length&&r.needs_device.length);
 assert.equal(r.correlation,process.env.CORRELATION);assert.equal(r.run_id,process.env.GITHUB_RUN_ID);assert.equal(r.commit,process.env.GITHUB_SHA);
 result={kind:'diagnosis',reproduced:r.reproduced[0].id,expected:'no_update_claim_without_verified_measurement',
  observed:'zero_new_measurements_and_updated_toast',hypotheses:'unverified_remote_assets_or_source_provenance',
  device:'required_to_verify_webview_permissions_and_source_timestamps',acceptance:false,correction:false,
  controls:['empty_hc_stale','permissions_denied','empty_zepp_no_new','synthetic_zepp_import'],file:r.source.file_sha256,slice:r.source.slice_sha256};
}else if(mode==='update-offline'){
 assert.match(file(path,'utf8'),/^PASS: 6 offline release-to-consent fixtures; no APK, network or installation\.$/m);
 result={kind:'update-component-check',fixtures:6,acceptance:false,correction:false};
}else throw Error('Unsupported product');
const e=process.env;
const p={schema:'h24-product/v1',project:e.PROJECT,step:e.STEP,revision:Number(e.REVISION),operation:mode,
 run:Number(e.GITHUB_RUN_ID),correlation:e.CORRELATION,commit:e.GITHUB_SHA,result};
const bytes=Buffer.from(JSON.stringify(p));
console.log('H24_PRODUCT_V1 '+createHash('sha256').update(bytes).digest('hex')+' '+bytes.toString('base64'));
