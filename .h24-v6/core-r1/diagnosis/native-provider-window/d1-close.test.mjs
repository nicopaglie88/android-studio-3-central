import {test} from 'node:test';
import assert from 'node:assert/strict';
import {makeTestCloser} from './d1-close.mjs';
const n='3'.repeat(32), id='task_'+'4'.repeat(32), base='1'.repeat(40), sha256='2'.repeat(64), ref='git-private:receipt-artifact';
const c={claimRef:'claim-1',nonce:n,base,project:'EVOLUZIONE',policyRevision:5};const receipt={id};const status={state:'verified',id,sha256,proofRef:ref,startedAt:11,finishedAt:12};
test('no production binding and no proof-length or time fabrication', async()=>{const db={prepare(){throw Error('must not write')}};assert.throws(()=>makeTestCloser({db,scope:'PROD'}));const fn=makeTestCloser({db,scope:'TEST'});assert.equal((await fn(c,receipt,{...status,startedAt:undefined})).state,'rejected');});
test('persist only exact verification, then read associated outbox',async()=>{let writes=0;const db={prepare(sql){return {bind(...args){if(sql.startsWith('INSERT'))assert.deepEqual(args,['claim-1',n,id,base,sha256,ref,11,12]);return {async first(){if(sql.startsWith('INSERT')){writes++;return writes===1?{claim_ref:'claim-1'}:null;} return {claim_ref:'claim-1'};}}}}}};const fn=makeTestCloser({db,scope:'TEST'});assert.deepEqual(await fn(c,receipt,status),{state:'committed',outbox:'claim-1'});assert.equal((await fn(c,receipt,status)).state,'duplicate');});
