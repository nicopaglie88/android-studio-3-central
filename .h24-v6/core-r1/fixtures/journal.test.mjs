import {test} from 'node:test';
import assert from 'node:assert/strict';
import {mkdtempSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {spawn} from 'node:child_process';
import {once} from 'node:events';
import {openJournal} from './runner-journal.mjs';
import {createRunnerSession} from './runner-session.mjs';

const claim={project:'EV',task:'late-A',revision:1,fence:1,operation:'diagnose'};
const digest='a'.repeat(64);

test('the prepared journal survives a real interrupted process and forbids replay',async()=>{
 const root=mkdtempSync(join(tmpdir(),'h24-durable-'));
 const path=join(root,'journal.sqlite');
 let proc;
 try {
  const script="import {openJournal} from "+JSON.stringify(new URL('./runner-journal.mjs',import.meta.url).href)+";"+
     "const j=openJournal(process.argv[1]);"+
     "j.write({phase:'claimed',claim:"+JSON.stringify(claim)+"});"+
     "j.write({phase:'prepared',claim:"+JSON.stringify(claim)+",digest:"+JSON.stringify(digest)+"});"+
     "console.log('READY');setInterval(()=>{},1000);";
  proc=spawn(process.execPath,['--input-type=module','-e',script,path],{stdio:['ignore','pipe','inherit']});
  const ready=Promise.race([once(proc.stdout,'data').then(([x])=>String(x).trim()),once(proc,'exit').then(()=> 'exited')]);
  assert.equal(await ready,'READY');
  const stopped=once(proc,'exit'); assert.equal(proc.kill('SIGKILL'),true); const exit=await stopped;
  assert.ok(exit[0]!==0 || exit[1]);
  const j=openJournal(path);
  try{
   assert.deepEqual(j.read(),{phase:'prepared',claim,digest});
   assert.throws(()=>j.write({phase:'claimed',claim:{...claim,task:'foreign'}}));
   let launches=0;
   const s=createRunnerSession({broker:{claim:async()=>{launches++;return null},reconcile:async c=>{assert.deepEqual(c,claim);return 'verified'}},journal:j,operations:new Map()});
   assert.equal(await s.step(),'verified'); assert.equal(launches,0); assert.equal(j.read(),null);
  }finally{j.close()}
 } finally {if(proc&&proc.exitCode===null&&proc.signalCode===null)proc.kill();rmSync(root,{recursive:true,force:true});}
});
