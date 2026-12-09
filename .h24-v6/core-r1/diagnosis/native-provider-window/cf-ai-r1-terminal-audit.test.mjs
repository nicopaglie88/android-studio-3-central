import test from 'node:test';
import assert from 'node:assert/strict';
import { verifyTerminalAudit } from './cf-ai-r1-terminal-audit.mjs';
const a={acceptanceUtc:'2026-12-09T04:03:55.468Z',terminalEventUtc:'2026-12-09T04:04:09.415Z',terminalSource:'provider_event'};
test('records only the exact acceptance and terminal facts from the previous native case',()=>assert.equal(verifyTerminalAudit(JSON.stringify(a)),true));
test('refuses substituted queue/processing times, source, extras, timezone-free values',()=>{
 for(const r of [{...a,terminalEventUtc:a.acceptanceUtc},{...a,terminalSource:'wrapper_stop'},{...a,acceptanceUtc:a.acceptanceUtc.slice(0,-1)},{...a,authorization:'go'}]){
  assert.equal(verifyTerminalAudit(JSON.stringify(r)),false);
 }
});
