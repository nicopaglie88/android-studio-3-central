const test=require('node:test');
const assert=require('node:assert/strict');
const {spawn}=require('node:child_process');
const {createInterface}=require('node:readline');
const {DatabaseSync}=require('node:sqlite');
const fs=require('node:fs');
const supervisor=process.env.H24_TEST_SUPERVISOR || fs.readFileSync(require('node:path').join(__dirname,'windows-supervisor.cjs'),'utf8');
const child=String.raw`
const read=require('node:readline').createInterface({input:process.stdin});
const m={exports:{}};
new Function('module',process.env.H24_TEST_SUPERVISOR)(m);
let seq=0,pending;
read.on('line',line=>{const r=JSON.parse(line);if(pending?.id===r.id){const {resolve}=pending;pending=null;resolve(r.value);}});
const rpc=(op,args)=>new Promise(resolve=>{const id=++seq;pending={id,resolve};console.log(JSON.stringify({id,op,args}));});
(async()=>{
 const ports=Object.fromEntries(['reconcile','receive','currentAuthorization','enter','execute','close'].map(op=>[op,(...args)=>rpc(op,args)]));
 const result=await m.exports.servicePass({...ports,abort:()=>false,now:()=>100});
 console.log(JSON.stringify({state:result.state}));
 read.close();process.stdin.pause();
})().catch(err=>{console.error(err.message);process.exitCode=1;read.close();process.stdin.pause();});
`;
test('actual child death after an effect: the next Windows process reconciles without replay', {timeout:14000}, async t=>{
 const db=new DatabaseSync(':memory:');
 t.after(()=>db.close());
 db.exec(`CREATE TABLE dispatch(id TEXT PRIMARY KEY, fence INTEGER NOT NULL,state TEXT NOT NULL,digest TEXT, effects INTEGER NOT NULL DEFAULT 0);
 INSERT INTO dispatch(id,fence,state) VALUES ('first',4,'ready'),('second',7,'ready');`);
 const hash='c'.repeat(64), history=[];
 const claims=()=>db.prepare('SELECT * FROM dispatch ORDER BY id').all();
 const lease=row=>({id:row.id,fence:row.fence,project:'test',step:row.id,revision:1,policyRevision:1,recipe:'verify-copy',base:'a'.repeat(64),sourceRef:'fixture',requestKey:row.id,decisionId:12,expiresAt:200});
 const run=async cut=>{
  const cp=spawn(process.execPath,['-e',child],{env:{...process.env,H24_TEST_SUPERVISOR:supervisor},windowsHide:true,stdio:['pipe','pipe','pipe']});
  let result,killed=false,err='',failure;
  const lines=createInterface({input:cp.stdout});
  cp.stdin.on('error',()=>{});
  cp.stderr.on('data',x=>{err+=x});
  const timer=setTimeout(()=>{if(!cp.killed)cp.kill();},3500);
  lines.on('line',line=>{
   try{
    const msg=JSON.parse(line);
    if(msg.state){result=msg.state;return;}
    const [arg,artifact]=msg.args;
    history.push([cp.pid,msg.op,arg?.id??null]);
    let value;
    switch(msg.op){
     case 'reconcile':
      value={state:claims().some(x=>['entered','leased'].includes(x.state))?'entered':'idle',authoritative:true};break;
     case 'receive': {
      const row=db.prepare("UPDATE dispatch SET state='leased' WHERE id=(SELECT id FROM dispatch WHERE state='ready' ORDER BY id LIMIT 1) RETURNING *").get();
      value=row?{state:'leased',authoritative:true,lease:lease(row)}:{state:'empty',authoritative:true};break;
     }
     case 'currentAuthorization': {
      const row=db.prepare("SELECT * FROM dispatch WHERE id=? AND fence=? AND state IN ('leased','entered')").get(arg.id,arg.fence);
      value=row?{...lease(row),active:true,zeroExtraSpend:true,leaseWindowEnd:200}:{active:false};break;
     }
     case 'enter': {
      const row=db.prepare("UPDATE dispatch SET state='entered' WHERE id=? AND fence=? AND state='leased' RETURNING id,fence").get(arg.id,arg.fence);
      value=row?{state:'entered',...row}:{state:'reconcile'};break;
     }
     case 'execute': {
      const row=db.prepare("UPDATE dispatch SET effects=effects+1,digest=? WHERE id=? AND fence=? AND state='entered' AND effects=0 RETURNING id").get(hash,arg.id,arg.fence);
      assert.equal(row?.id,arg.id);
      if(cut){killed=cp.kill();return;}
      value={artifactSha256:hash,artifactRef:'fixture:'+arg.id};break;
     }
     case 'close': {
      assert.equal(artifact.artifactRef,'fixture:'+arg.id);
      const row=db.prepare("UPDATE dispatch SET state='verified' WHERE id=? AND fence=? AND state='entered' AND digest=? AND effects=1 RETURNING id,fence").get(arg.id,arg.fence,artifact.artifactSha256);
      value=row?{state:'verified',...row,...artifact}:{state:'reconcile'};break;
     }
     default: throw Error('unknown fixture operation');
    }
    cp.stdin.write(JSON.stringify({id:msg.id,value})+'\n');
   }catch(e){failure=e;cp.kill();}
  });
  const exit=await new Promise((resolve,reject)=>{cp.on('error',reject);cp.on('close',(code,signal)=>resolve({code,signal}));}).finally(()=>clearTimeout(timer));
  if(failure)throw failure;
  if(cut)assert.equal(killed,true,err);else assert.equal(exit.code,0,err);
  return {pid:cp.pid,result,exit};
 };
 const interrupted=await run(true);
 assert.equal(interrupted.result,undefined);
 assert.deepEqual(claims().map(x=>[x.id,x.state,x.effects]),[['first','entered',1],['second','ready',0]]);
 const denied=await run(false);
 assert.notEqual(denied.pid,interrupted.pid);
 assert.equal(denied.result,'reconcile');
 assert.deepEqual(history.filter(x=>x[0]===denied.pid).map(x=>x[1]),['reconcile']);
 // The fixture broker verifies its own terminal bytes; a process ID or leased state does not suffice.
 const recovered=db.prepare("UPDATE dispatch SET state='verified' WHERE id=? AND fence=? AND state='entered' AND effects=1 AND digest=? RETURNING id").get('first',4,hash);
 assert.equal(recovered.id,'first');
 const resumed=await run(false);
 assert.equal(resumed.result,'verified');
 assert.deepEqual(claims().map(x=>[x.id,x.state,x.effects]),[['first','verified',1],['second','verified',1]]);
});
