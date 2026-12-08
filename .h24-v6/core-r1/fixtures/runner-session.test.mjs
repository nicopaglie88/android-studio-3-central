import {test} from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {createHash} from 'node:crypto';
import {schema,claimNext,finish} from './discovery.mjs';
import {createRunnerSession} from './runner-session.mjs';

test('late jobs, lost acknowledgement and restarted session do not rerun work', async () => {
  const db=new DatabaseSync(':memory:');
  db.exec(schema);
  db.exec("INSERT INTO projects VALUES ('EV',1,'active'); INSERT INTO capabilities VALUES ('nicola','EV','diagnose');");
  const add=id=>db.prepare("INSERT INTO jobs(project,task,revision,policy_revision,operation,decision,priority) VALUES ('EV',?,1,1,'diagnose','PROSEGUI',1)").run(id);
  const closed=new Set();
  let lost=true, entered=0,pending=null;
  const journal={read:async()=>structuredClone(pending),write:async x=>{pending=structuredClone(x)},clear:async()=>{pending=null}};
  const id=c=>JSON.stringify([c.project,c.task,c.revision,c.fence]);
  const broker={
    claim:async()=>claimNext(db,'nicola',123),
    reconcile:async c=>closed.has(id(c))?'verified':'unknown',
    submit:async(c,proof)=>{
      assert.equal(proof.digest,createHash('sha256').update(c.task).digest('hex'));
      assert.equal(finish(db,'nicola',c),true); closed.add(id(c));
      if(lost){lost=false;throw new Error('injected loss after commit')};return 'verified';
    },
  };
  const ops=new Map([['diagnose',async c=>{entered++;return {digest:createHash('sha256').update(c.task).digest('hex')}}]]);
  const make=()=>createRunnerSession({broker,journal,operations:ops});
  const first=make();
  assert.equal(await first.step(),'idle');
  add('late-A'); add('late-B');
  assert.equal(await first.step(),'uncertain');
  assert.equal(pending.phase,'prepared');
  const restarted=make();
  assert.equal(await restarted.step(),'verified');
  assert.equal(entered,1);
  assert.equal(await restarted.step(),'verified');
  assert.equal(entered,2);
  assert.equal(await restarted.step(),'idle');
  assert.equal(closed.size,2);
  db.close();
});
test('unknown outcome after claiming or interrupted execution never starts another job',async()=>{
  let claims=0,executed=0;
  let record={phase:'claimed',claim:{project:'EV',task:'late-A',revision:1,fence:1,operation:'diagnose'}};
  const journal={read:async()=>record,write:async x=>{record=x},clear:async()=>{record=null}};
  const broker={claim:async()=>{claims++;},reconcile:async()=>'unknown'};
  const s=createRunnerSession({broker,journal,operations:new Map([['diagnose',async()=>{executed++}]])});
  assert.equal(await s.step(),'uncertain');
  assert.equal(claims,0); assert.equal(executed,0);
});
test('the daemon loop stays available after an empty queue, consumes two jobs and stops',async()=>{
  const controller=new AbortController();
  const ids=[],claims=[];
  let pending=null, idle=0;
  const journal={read:async()=>pending,write:async x=>{pending=x},clear:async()=>{pending=null}};
  const broker={
    claim:async()=>claims.shift()??null,
    reconcile:async()=> 'unknown',
    submit:async(c)=>{ids.push(c.task); return 'verified';},
  };
  const ops=new Map([['diagnose',async c=>({digest:createHash('sha256').update(c.task).digest('hex')})]]);
  await createRunnerSession({broker,journal,operations:ops}).run({signal:controller.signal,wait:async state=>{
    assert.equal(state,'idle');
    if(++idle===1) for(const task of ['late-1','late-2']) claims.push({project:'EV',task,operation:'diagnose',revision:1,fence:1});
    else controller.abort();
  }});
  assert.deepEqual(ids,['late-1','late-2']); assert.equal(pending,null);
});
