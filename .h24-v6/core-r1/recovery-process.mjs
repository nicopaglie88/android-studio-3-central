import {spawn} from 'node:child_process';
import {once} from 'node:events';
import {mkdtempSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import assert from 'node:assert/strict';
const dir=mkdtempSync(join(tmpdir(),'h24-crash-'));
const start=(db,stage)=>spawn(process.execPath,[new URL('./check.mjs',import.meta.url).pathname],{
 env:{...process.env,H24_CRASH_DB:db,H24_CRASH_STAGE:stage},stdio:['ignore','pipe','inherit']});
try {
 for(const stage of ['before-entry','after-entry']){
  const db=join(dir,stage+'.sqlite'),p=start(db,stage);
  const life=once(p,'exit');
  const ready=Promise.race([once(p.stdout,'data'),life.then(()=>{throw Error('died before checkpoint')})]);
  assert.match(String((await ready)[0]),/READY/);
  assert.ok(p.kill('SIGKILL'));assert.equal((await life)[1],'SIGKILL');
  const child=start(db,'resume');const end=once(child,'exit');child.stdout.pipe(process.stdout,{end:false});
  assert.equal((await end)[0],0);
 }
}finally{rmSync(dir,{recursive:true,force:true});}
