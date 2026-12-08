// Isolated SQLite acceptance candidate. Not a deployed endpoint or a Windows service.
// The caller must pass the authenticated server-side runner identity, never an identity from request JSON.
const schema = `
CREATE TABLE projects (project TEXT PRIMARY KEY, policy_revision INTEGER NOT NULL,
  mode TEXT NOT NULL CHECK(mode IN ('active','paused','manual_only')));
CREATE TABLE capabilities (runner TEXT NOT NULL,project TEXT NOT NULL,operation TEXT NOT NULL,
  PRIMARY KEY(runner,project,operation));
CREATE TABLE jobs (project TEXT NOT NULL,task TEXT NOT NULL,revision INTEGER NOT NULL,
  policy_revision INTEGER NOT NULL,operation TEXT NOT NULL,decision TEXT NOT NULL,priority INTEGER NOT NULL,
  state TEXT NOT NULL DEFAULT 'ready' CHECK(state IN ('ready','claimed','done')),
  runner TEXT,fence INTEGER NOT NULL DEFAULT 0,claim_at INTEGER,
  PRIMARY KEY(project,task,revision));
CREATE UNIQUE INDEX one_project_claim ON jobs(project) WHERE state='claimed';
CREATE UNIQUE INDEX one_runner_claim ON jobs(runner) WHERE state='claimed';
`;
const claimSql = `
UPDATE jobs SET state='claimed',runner=?,fence=fence+1,claim_at=?
WHERE state='ready' AND rowid=(
 SELECT j.rowid FROM jobs j
 JOIN projects p ON j.project=p.project AND p.policy_revision=j.policy_revision AND p.mode='active'
 JOIN capabilities c ON j.project=c.project AND j.operation=c.operation AND c.runner=?
 WHERE j.state='ready' AND j.decision='PROSEGUI'
   AND NOT EXISTS(SELECT 1 FROM jobs x WHERE x.state='claimed' AND (x.runner=c.runner OR x.project=j.project))
 ORDER BY j.priority ASC,j.rowid ASC LIMIT 1
)
RETURNING project,task,revision,operation,fence`;
function claimNext(db, authenticatedRunner, now) {
  if(typeof authenticatedRunner!=='string'||!authenticatedRunner||!Number.isSafeInteger(now)) return null;
  return db.prepare(claimSql).get(authenticatedRunner,now,authenticatedRunner) ?? null;
}
// Scope intentionally limited to the claim acceptance fixture. In integration, only the CORE's
// verified closure/outbox may do this transition. Age alone never frees a claim or replays work.
function finish(db, authenticatedRunner, verifiedClaim) {
  const {project,task,revision,fence}=verifiedClaim;
  return db.prepare(`UPDATE jobs SET state='done' WHERE runner=? AND project=? AND task=?
    AND revision=? AND fence=? AND state='claimed'`).run(authenticatedRunner,project,task,revision,fence).changes===1;
}

// Disabled-by-default runner core; no network, credentials, subprocess or SCM bindings.
const validClaim = c => c && [c.project,c.task,c.operation].every(x=>typeof x==='string' && /^[A-Za-z0-9._:/-]{1,180}$/.test(x)) &&
  [c.revision,c.fence].every(x=>Number.isSafeInteger(x)&&x>0);
function createRunnerSession({broker,journal,operations}) {
  let busy=false;
  async function step() {
    if(busy) return 'busy';
    busy=true;
    try {
      const previous=await journal.read();
      if(previous) {
        if(!validClaim(previous.claim)) return 'uncertain';
        if(await broker.reconcile(previous.claim)!=='verified') return 'uncertain';
        await journal.clear();
        return 'verified';
      }
      const claim=await broker.claim();
      if(claim===null) return 'idle';
      if(!validClaim(claim)) return 'uncertain';
      await journal.write({phase:'claimed',claim});
      const op=operations.get(claim.operation);
      if(typeof op!=='function') return 'uncertain';
      const proof=await op(claim);
      if(!proof||typeof proof.digest!=='string'||!/^[0-9a-f]{64}$/.test(proof.digest)) return 'uncertain';
      await journal.write({phase:'prepared',claim,digest:proof.digest});
      if(await broker.submit(claim,{digest:proof.digest})!=='verified') return 'uncertain';
      await journal.clear();
      return 'verified';
    } catch {return 'uncertain';} finally {busy=false;}
  }
  async function run({signal,wait}) {
    while(!signal.aborted) {
      const state=await step();
      if(!signal.aborted && state!=='verified') await wait(state,signal);
    }
  }
  return {step,run};
}

import {DatabaseSync} from 'node:sqlite';
import {isAbsolute} from 'node:path';
// Open only a service-owned, non-shared directory provisioned by the caller.
// This journal is recovery state, not the CORE's queue or proof of acceptance.
function openJournal(path) {
  if(typeof path!=='string'||!isAbsolute(path))throw Error('Use an absolute, service-owned journal path');
  const db=new DatabaseSync(path);
  try{
    db.exec("PRAGMA busy_timeout=2000; PRAGMA synchronous=FULL; " +
      "CREATE TABLE IF NOT EXISTS runner_state(id INTEGER PRIMARY KEY CHECK(id=1),phase TEXT NOT NULL CHECK(phase IN ('claimed','prepared')),claim_json TEXT NOT NULL,digest TEXT,CHECK((phase='prepared')=(digest IS NOT NULL)));");
    const find=db.prepare('SELECT phase,claim_json,digest FROM runner_state WHERE id=1');
    const insert=db.prepare("INSERT INTO runner_state VALUES(1,'claimed',?,NULL) ON CONFLICT DO NOTHING");
    const prepare=db.prepare("UPDATE runner_state SET phase='prepared',digest=? WHERE id=1 AND phase='claimed' AND claim_json=?");
    const clear=db.prepare('DELETE FROM runner_state WHERE id=1');
    const valid=s=>typeof s==='string'&&/^[A-Za-z0-9._:/-]{1,180}$/.test(s);
    function serialize(c){
      if(!c||![c.project,c.task,c.operation].every(valid)||![c.revision,c.fence].every(x=>Number.isSafeInteger(x)&&x>0))throw Error('Invalid claim');
      return JSON.stringify({project:c.project,task:c.task,revision:c.revision,fence:c.fence,operation:c.operation});
    }
    return {
      read(){const r=find.get();if(!r)return null;const claim=JSON.parse(r.claim_json);serialize(claim);return r.phase==='prepared'?{phase:r.phase,claim,digest:r.digest}:{phase:r.phase,claim};},
      write(record){
        const encoded=serialize(record.claim);
        if(record.phase==='claimed' && record.digest===undefined){
          if(insert.run(encoded).changes===1)return;
        }else if(record.phase==='prepared'&&typeof record.digest==='string'&&/^[0-9a-f]{64}$/.test(record.digest)){
          if(prepare.run(record.digest,encoded).changes===1)return;
        }
        throw Error('Journal transition refused');
      },
      clear(){clear.run();},close(){db.close();},
    };
  }catch(e){db.close();throw e;}
}

import {createHash} from 'node:crypto';
import {fileURLToPath} from 'node:url';
import {setTimeout as delay} from 'node:timers/promises';
const localMode=process.argv[2]??'serve';
if (!['setup','post','check','armed-check','serve'].includes(localMode)) throw Error('Unsupported pilot mode');
if(localMode==='serve'&&process.env.H24_RUNNER_MODE!=='isolated-pilot')throw Error('Pilot host required');
const db=new DatabaseSync(fileURLToPath(new URL('../data/isolated-core.sqlite',import.meta.url)));
db.exec('PRAGMA busy_timeout=2000; PRAGMA synchronous=FULL;');
if(localMode==='setup'){
 db.exec(schema);
 db.exec("INSERT INTO projects VALUES ('PILOT',1,'active'); INSERT INTO capabilities VALUES ('nicola-test','PILOT','sha256-fixture'); CREATE TABLE pilot_idle(pid INTEGER NOT NULL, observed INTEGER NOT NULL);");
 console.log('ISOLATED_CORE_READY');
 db.close();
}else if(localMode==='armed-check'){
 const r=db.prepare('SELECT pid FROM pilot_idle LIMIT 1').get();
 db.close(); if(!r) process.exitCode=2; else console.log('PILOT_IDLE_PID='+r.pid);
}else if(localMode==='post'){
 const wait=db.prepare('SELECT pid FROM pilot_idle LIMIT 1').get();
 if(!wait) throw Error('No observed idle service process');
 const add=db.prepare("INSERT INTO jobs(project,task,revision,policy_revision,operation,decision,priority) VALUES ('PILOT',?,1,1,'sha256-fixture','PROSEGUI',?)");
 add.run('fixture-late-01',1);add.run('fixture-late-02',2);
 db.close(); console.log('PUBLISHED_AFTER_IDLE');
}else if(localMode==='check'){
 const a=db.prepare('SELECT task,state,fence FROM jobs ORDER BY priority').all();
 const pid=db.prepare('SELECT DISTINCT pid FROM pilot_idle').all();
 db.close();
 if(a.length!==2||a.some(x=>x.state!=='done'||x.fence!==1)||pid.length!==1) process.exitCode=2;
 else console.log('PASS native Windows pilot one PID='+pid[0].pid+' and two verified synthetic results');
}else{
 const ctl=new AbortController();
 process.stdin.once('end',()=>ctl.abort()).resume();
 const j=openJournal(fileURLToPath(new URL('../data/runner-journal.sqlite',import.meta.url)));
 const dig=task=>createHash('sha256').update('H24-PILOT-FIXTURE:'+task).digest('hex');
 const owner='nicola-test';
 const broker={
  claim:async()=>claimNext(db,owner,Math.floor(Date.now()/1000)),
  reconcile:async c=>db.prepare("SELECT 1 FROM jobs WHERE runner=? AND project=? AND task=? AND revision=? AND fence=? AND state='done'").get(owner,c.project,c.task,c.revision,c.fence)?'verified':'unknown',
  submit:async(c,p)=>p.digest===dig(c.task)&&finish(db,owner,c)?'verified':'unknown'
 };
 try{
  const operations=new Map([['sha256-fixture',async c=>({digest:dig(c.task)})]]);
  await createRunnerSession({broker,journal:j,operations}).run({signal:ctl.signal,wait:async(state,signal)=>{
    if(state==='idle'&&!db.prepare('SELECT 1 FROM pilot_idle WHERE pid=?').get(process.pid))db.prepare('INSERT INTO pilot_idle VALUES (?,unixepoch())').run(process.pid);
    await delay(350,undefined,{signal}).catch(e=>{if(e.name!=='AbortError')throw e});
  }});
 }finally{j.close();db.close();}
}
