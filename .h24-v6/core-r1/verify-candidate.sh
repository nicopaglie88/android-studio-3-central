#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
for f in *.mjs diagnosis/run.mjs; do node --check "$f"; done
node check.mjs
node recovery-process.mjs
node product-check.mjs
node hint-check.mjs
node --input-type=module - <<'JS'
import assert from 'node:assert/strict';import {readFileSync as file} from 'node:fs';
const r=n=>JSON.parse(file(n));
const a=r('wrangler.core.isolated.json'),b=r('wrangler.executor.isolated.json');
assert.deepEqual(a.d1_databases,b.d1_databases);assert.equal(a.services[0].service,b.name);
assert.equal(a.services[0].entrypoint,'V6ProjectExecutor');
assert.ok([a,b].every(v=>v.workers_dev===false&&v.preview_urls===false&&!v.triggers&&!v.routes));
assert.ok(Object.values(a.vars).every(x=>x==='0'));assert.equal(b.vars.H24_V6_EXEC_APPROVED_REPOS,'');
console.log('PASS isolated manifests, same fixture binding, no routes or triggers, switches off');
JS
