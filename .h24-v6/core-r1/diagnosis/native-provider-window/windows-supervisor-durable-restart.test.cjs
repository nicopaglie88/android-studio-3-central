const test=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');const path=require('node:path');const os=require('node:os');const {spawnSync}=require('node:child_process');const {DatabaseSync}=require('node:sqlite');
const supervisor=process.env.H24_TEST_SUPERVISOR||fs.readFileSync(path.join(__dirname,'windows-supervisor.cjs'),'utf8');
const child=String.raw`
const {DatabaseSync}=require('node:sqlite'),{createHash}=require('node:crypto');
const m={exports:{}};new Function('module',process.env.H24_TEST_SUPERVISOR)(m);
const db=new DatabaseSync(process.env.H24_TEST_DB);
const mode=process.env.H24_TEST_MODE;
const proof=id=>createHash('sha256').update('diagnostic result '+id).digest('hex');
const fromRow=r=>({id:r.id,fence:r.fence,project:'r1-isolated',step:r.id,revision:1,policyRevision:1,recipe:'diagnostic-read',base:'a'.repeat(64),sourceRef:'fixture',requestKey:r.id,decisionId:12,expiresAt:200});
const current=()=>db.prepare("SELECT * FROM ledger WHERE state IN ('leased','entered') ORDER BY id LIMIT 1").get();
(async()=>{
 if(mode==='reconcile'){
  const r=current();if(r?.state!=='entered'||r.n!==1||r.digest!==proof(r.id))throw Error('recovery requires exact durable evidence');
  const x=db.prepare("UPDATE ledger SET state='verified' WHERE id=? AND fence=? AND state='entered' AND digest=? AND n=1 RETURNING id").get(r.id,r.fence,r.digest);
  console.log(x.id);return;
 }
 const result=await m.exports.servicePass({
  reconcile:async()=>({state:current()?'entered':'idle',authoritative:true}),
  receive:async()=>{const r=db.prepare("UPDATE ledger SET state='leased' WHERE id=(SELECT id FROM ledger WHERE state='ready' ORDER BY id LIMIT 1) RETURNING *").get();return r?{state:'leased',authoritative:true,lease:fromRow(r)}:{state:'empty',authoritative:true}},
  currentAuthorization:async l=>{const r=current();return r?.id===l.id&&r.fence===l.fence?{...fromRow(r),active:true,zeroExtraSpend:true,leaseWindowEnd:200}:{active:false}},
  enter:async l=>{const r=db.prepare("UPDATE ledger SET state='entered' WHERE id=? AND fence=? AND state='leased' RETURNING id,fence").get(l.id,l.fence);return r?{state:'entered',...r}:{state:'not_entered'};},
  execute:async l=>{const digest=proof(l.id);const r=db.prepare("UPDATE ledger SET digest=?,n=n+1 WHERE id=? AND fence=? AND state='entered' AND n=0 RETURNING id").get(digest,l.id,l.fence);if(!r)throw Error('no duplicate effect');
   if(mode==='crash')process.exit(77);
   return {artifactSha256:digest,artifactRef:'local-test:'+l.id};
  },
  close:async(l,a)=>{if(a.artifactRef!=='local-test:'+l.id)return {state:'wrong_digest'};
   const r=db.prepare("UPDATE ledger SET state='verified' WHERE id=? AND fence=? AND state='entered' AND digest=? AND n=1 RETURNING id,fence").get(l.id,l.fence,a.artifactSha256);
   return r?{state:'verified',...r,...a}:{state:'reconcile'};
  },
  abort:()=>false,now:()=>100
 });
 console.log(result.state);
})().catch(err=>{console.error(err.message);process.exitCode=1;}).finally(()=>db.close());
`;
test('on-disk SQLite survives abrupt child exit and prevents a repeated effect',()=>{
 const root=fs.realpathSync(os.tmpdir());const dir=fs.mkdtempSync(path.join(root,'h24-r1-crash-'));
 const file=path.join(dir,'ledger.sqlite');
 assert.equal(path.dirname(fs.realpathSync(dir)),root);assert.ok(path.basename(dir).startsWith('h24-r1-crash-'));
 const safeRead=()=>{const h=new DatabaseSync(file,{readOnly:true});try{return h.prepare('SELECT id,state,n FROM ledger ORDER BY id').all().map(r=>[r.id,r.state,r.n]);}finally{h.close();}};
 function run(mode){const x=spawnSync(process.execPath,['-e',child],{env:{...process.env,H24_TEST_SUPERVISOR:supervisor,H24_TEST_MODE:mode,H24_TEST_DB:file},encoding:'utf8',timeout:5000,windowsHide:true});if(x.error)throw x.error;return [x.status,x.stdout.trim(),x.stderr];}
 try{
  const h=new DatabaseSync(file);h.exec("PRAGMA journal_mode=WAL; PRAGMA synchronous=FULL; CREATE TABLE ledger(id TEXT PRIMARY KEY,fence INTEGER,state TEXT,digest TEXT,n INTEGER DEFAULT 0); INSERT INTO ledger(id,fence,state) VALUES('first',3,'ready'),('second',7,'ready');");h.close();
  assert.equal(run('crash')[0],77);assert.deepEqual(safeRead(),[['first','entered',1],['second','ready',0]]);
  assert.deepEqual(run('normal').slice(0,2),[0,'reconcile']);assert.deepEqual(safeRead(),[['first','entered',1],['second','ready',0]]);
  assert.deepEqual(run('reconcile').slice(0,2),[0,'first']);assert.deepEqual(run('normal').slice(0,2),[0,'verified']);
  assert.deepEqual(safeRead(),[['first','verified',1],['second','verified',1]]);
 }finally{for(const n of ['ledger.sqlite','ledger.sqlite-wal','ledger.sqlite-shm'])fs.rmSync(path.join(dir,n),{force:true});fs.rmdirSync(dir);}
});
