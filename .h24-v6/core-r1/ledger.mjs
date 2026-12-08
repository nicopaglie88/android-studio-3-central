import {matches} from './transport.mjs';
const time=x=>Number.isSafeInteger(x)&&x>0;
const id=x=>typeof x==='string'&&/^[a-zA-Z0-9._:-]{1,120}$/.test(x);
const hex=(s,n)=>typeof s==='string'&&s.length===n&&/^[0-9a-f]+$/.test(s);
const terminalConclusions=new Set(['success','failure','cancelled','timed_out','action_required','startup_failure','stale','skipped','neutral']);
const runtime=`SELECT * FROM h24_v6_runtime c WHERE c.id=1 AND c.armed=1 AND c.zero_spend=1
 AND c.budget_checked_at<=? AND c.budget_valid_until>?`;
const matched=`a.request_key=s.request_key AND a.decision_id=s.decision_id AND a.policy_revision=s.policy_revision
 AND a.repo_id=e.repo_id AND a.workflow_id=e.workflow_id AND a.repo_full=e.repo_full AND a.branch=e.branch AND a.head=e.head AND a.proof_digest=e.proof_digest AND a.operation=e.operation AND a.read_scope IS s.v6_read_scope`;
const slots=`(SELECT count(*) FROM h24_step_dispatch_v1 peer
 WHERE peer.project_id=s.project_id AND peer.state IN ('reserved','running','uncertain')) <=
 coalesce((SELECT cap FROM h24_v6_read_overlap WHERE project_id=s.project_id),1)`;
const join=`FROM h24_step_dispatch_v1 s JOIN h24_v6_execution e USING(claim_ref)`;
const guard=`EXISTS(SELECT 1 FROM h24_v6_authorized a WHERE a.project_id=s.project_id AND a.step_id=s.step_id
 AND a.plan_revision=s.plan_revision AND ${matched})`;
export function makeLedger(db){
 if(!db?.prepare||!db?.batch)throw Error('missing D1');
 const st=(q,...p)=>db.prepare(q).bind(...p);
 const first=(q,...p)=>st(q,...p).first();
 const rows=async(q,...p)=>(await st(q,...p).all()).results??[];
 const can=async(c,now)=>!!await first(`SELECT 1 ${join} WHERE s.claim_ref=? AND s.state IN ('reserved','uncertain') AND ${guard} AND ${slots} AND EXISTS(${runtime})`,c,now,now);
 return {
  async eligible(now){return time(now)?await rows(`SELECT a.* FROM h24_v6_eligible a WHERE EXISTS(${runtime}) ORDER BY priority,project_id,step_id LIMIT 20`,now,now):[]},
  async open(claim=null){return rows(`SELECT s.project_id,s.step_id,s.plan_revision,s.policy_revision,s.state,s.claim_ref,s.reserved_at,e.* ${join}
     WHERE s.state IN('reserved','uncertain','running') AND (? IS NULL OR s.claim_ref=?) ORDER BY s.reserved_at LIMIT 6`,claim,claim)},
  async reserve(a,c,k,now){
   if(!id(c)||!hex(k,64)||!time(now))return false;
   try {
    const z=await db.batch([
     st(`INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state,reserved_at,v6_read_scope)
     SELECT a.project_id,a.step_id,a.plan_revision,a.request_key,a.decision_id,a.policy_revision,'scheduled',
     coalesce((SELECT 'completion:'||prior.claim_ref FROM h24_v6_execution prior
       WHERE prior.next_project=a.project_id AND prior.next_step=a.step_id AND prior.next_revision=a.plan_revision
        AND prior.completed_at IS NOT NULL ORDER BY prior.completed_at DESC, prior.claim_ref LIMIT 1),?),?, 'reserved',?,a.read_scope
     FROM h24_v6_eligible a JOIN (${runtime}) ctl ON 1=1 WHERE a.project_id=? AND a.step_id=? AND a.plan_revision=?
     AND a.policy_revision=? AND a.request_key=? AND a.decision_id=? AND a.repo_id=? AND a.workflow_id=? AND a.repo_full=?
     AND a.branch=? AND a.head=? AND a.proof_digest=? AND a.operation=? AND a.read_scope IS ?
     AND (SELECT count(*) FROM h24_step_dispatch_v1 s JOIN h24_v6_execution e USING(claim_ref) WHERE s.state IN('reserved','uncertain','running')) < ctl.parallel_cap
     AND (SELECT count(*) FROM h24_v6_execution e WHERE e.sent_at>?-3600) < ctl.starts_per_hour
     ON CONFLICT DO NOTHING RETURNING claim_ref`,
     'existing-core-tick:'+now,c,now,now,now,a.project_id,a.step_id,a.plan_revision,a.policy_revision,a.request_key,a.decision_id,a.repo_id,a.workflow_id,a.repo_full,a.branch,a.head,a.proof_digest,a.operation,a.read_scope??null,now),
     st(`INSERT INTO h24_v6_execution(claim_ref,correlation,repo_id,workflow_id,repo_full,branch,head,proof_digest,operation)
        SELECT claim_ref,?,?,?,?,?,?,?,? FROM h24_step_dispatch_v1 WHERE claim_ref=? AND state='reserved'
        AND NOT EXISTS(SELECT 1 FROM h24_v6_execution WHERE claim_ref=?) RETURNING claim_ref`,k,a.repo_id,a.workflow_id,a.repo_full,a.branch,a.head,a.proof_digest,a.operation,c,c)
    ]);return z.every(q=>q.results?.[0]?.claim_ref===c);
   }catch{return false;}
  },
  authorizable:can,
  async begin(c,barrier,now){
   if(!id(c)||!id(barrier)||!time(now))return false;
   // If the previous lease was fenced before provider entry, R1 is already uncertain.
   // The new lease is still single-winner; a stale RPC cannot enter with the old lease.
   try{
    const z=await db.batch([
     st(`UPDATE h24_v6_execution SET submission_ref=?,sent_at=? WHERE claim_ref=? AND submission_ref IS NULL
      AND provider_entered_at IS NULL AND EXISTS(
      SELECT 1 ${join} JOIN (${runtime}) ctl ON 1=1 WHERE s.claim_ref=? AND s.state IN ('reserved','uncertain') AND ${guard} AND ${slots}
      AND (SELECT count(*) FROM h24_v6_execution WHERE sent_at>?-3600)<ctl.starts_per_hour) RETURNING claim_ref`,barrier,now,c,now,now,c,now),
     st(`UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='submission_barrier_entered' WHERE claim_ref=? AND state='reserved'
       AND EXISTS(SELECT 1 FROM h24_v6_execution WHERE claim_ref=? AND submission_ref=?) RETURNING claim_ref`,c,c,barrier),
     st(`SELECT s.claim_ref ${join} WHERE s.claim_ref=? AND s.state='uncertain' AND e.submission_ref=?`,c,barrier)
    ]);
    return z[0].results?.[0]?.claim_ref===c&&z[2].results?.[0]?.claim_ref===c;
   }catch{return false;}
  },
  async recoverBeforeProvider(c,now){
   if(!id(c)||!time(now))return false;
   return !!await first(`UPDATE h24_v6_execution SET submission_ref=NULL,sent_at=NULL WHERE claim_ref=?
    AND provider_entered_at IS NULL AND sent_at<?-35 AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1
    WHERE claim_ref=? AND state='uncertain') RETURNING claim_ref`,c,now,c);
  },
  async releaseUnentered(c,now){
   if(!id(c)||!time(now))return false;
   return !!await first(`UPDATE h24_step_dispatch_v1 SET state='blocked',reason='no_provider_entry_authorization_changed'
    WHERE claim_ref=? AND state IN ('reserved','uncertain') AND EXISTS(SELECT 1 ${join} WHERE s.claim_ref=?
      AND e.provider_entered_at IS NULL AND e.submission_ref IS NULL AND NOT ${guard}) RETURNING claim_ref`,c,c);
  },
  async enterProvider(c,k,now,lease){
   if(!id(c)||!hex(k,64)||!time(now)||!id(lease))return null;
   const won=await first(`UPDATE h24_v6_execution SET provider_entered_at=? WHERE claim_ref=? AND correlation=? AND submission_ref=?
    AND provider_entered_at IS NULL AND sent_at<=? AND sent_at>=?-35 AND EXISTS(SELECT 1 ${join} WHERE s.claim_ref=? AND s.state='uncertain'
    AND ${guard} AND ${slots} AND EXISTS(${runtime})) RETURNING claim_ref`,now,c,k,lease,now,now,c,now,now);
   return won?this.claimForRead(c,k):null;
  },
  async claimForRead(c,k){
   if(!id(c)||!hex(k,64))return null;
   return first(`SELECT s.project_id,s.step_id,s.plan_revision,s.policy_revision,s.state,s.claim_ref,s.reserved_at,e.* ${join}
     WHERE s.claim_ref=? AND e.correlation=? AND e.provider_entered_at IS NOT NULL
     AND s.state IN('uncertain','running')`,c,k);
  },
  async noteRun(c,runId,now){
   if(!id(c)||!time(runId)||!time(now))return false;
   try{
    await first(`UPDATE h24_v6_execution SET native_run=?,observed_at=? WHERE claim_ref=? AND native_run IS NULL AND provider_entered_at IS NOT NULL
       AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 WHERE claim_ref=? AND state IN('uncertain','running')) RETURNING claim_ref`,runId,now,c,c);
    return !!await first('SELECT 1 FROM h24_v6_execution WHERE claim_ref=? AND native_run=?',c,runId);
   }catch{return false;}
  },
  async findRun(c){return (await first('SELECT native_run FROM h24_v6_execution WHERE claim_ref=?',c))?.native_run??null},
  async markStarted(a,run,now){
   const t=Math.floor(Date.parse(run?.run_started_at)/1000);
   if(!matches(a,a.correlation,run)||a.native_run!==run.id||!time(t)||t>now||t<a.sent_at-2)return false;
   try{return !!await first(`UPDATE h24_step_dispatch_v1 SET state='running',exec_ref=?,started_at=?,reason=NULL WHERE claim_ref=? AND state='uncertain'
     AND EXISTS(SELECT 1 ${join} WHERE s.claim_ref=? AND e.native_run=? AND ${guard}) RETURNING claim_ref`,
     'github-run:'+run.id,t,a.claim_ref,a.claim_ref,run.id);}catch{return false;}
  },
  async closeFailure(a,run,now){
   const t=Math.floor(Date.parse(run?.updated_at)/1000);
   if(!matches(a,a.correlation,run)||a.native_run!==run.id||run.status!=='completed'||
      !['failure','cancelled','timed_out','action_required','startup_failure','stale','skipped','neutral'].includes(run.conclusion)||!time(t)||t>now||t<a.sent_at-2)return false;
   try{return !!await first(`UPDATE h24_step_dispatch_v1 SET state='failed',finished_at=?,reason=? WHERE claim_ref=? AND state IN('uncertain','running')
     AND EXISTS(SELECT 1 ${join} WHERE s.claim_ref=? AND e.native_run=? AND ${guard}) RETURNING claim_ref`,
     t,'github_'+run.conclusion,a.claim_ref,a.claim_ref,run.id);}catch{return false;}
  },
  async quarantine(a,run,now,product=null){
   const f=Math.floor(Date.parse(run?.updated_at)/1000);
   const t=Math.floor(Date.parse(run?.run_started_at||run?.created_at)/1000);
   if(!matches(a,a.correlation,run)||a.native_run!==run.id||run.status!=='completed'||
      !terminalConclusions.has(run.conclusion)||!time(t)||!time(f)||f<t||f>now||t<a.sent_at-2)return false;
   const invalid=product?.invalid===true;
   const valid=product?.authenticated===true&&product.runId===run.id&&product.correlation===a.correlation&&product.commit===a.head&&product.digest===a.proof_digest;
   if(run.conclusion==='success'&&!valid&&!invalid)return false;
   try{return !!await first(`INSERT INTO h24_v6_quarantine(claim_ref,run_id,concluded,disposition,observed_at,started_at,finished_at,product_sha256,product_json)
     SELECT s.claim_ref,e.native_run,?,?,?, ?, ?, ?, ? ${join} WHERE s.claim_ref=? AND e.native_run=? AND s.state IN ('uncertain','running')
      AND e.provider_entered_at IS NOT NULL AND (?=1 OR NOT ${guard})
      AND NOT EXISTS(SELECT 1 FROM h24_v6_quarantine q WHERE q.claim_ref=s.claim_ref) RETURNING claim_ref`,
     run.conclusion,invalid?'proof_rejected':'authorization_changed',now,t,f,valid?product.productHash??null:null,valid?product.productBytes??null:null,
     a.claim_ref,run.id,Number(invalid));}catch{return false;}
  },
  async successor(c){return first(`SELECT e.native_run AS predecessor_run,e.completed_at,n.native_run AS successor_run,
     n.repo_full AS successor_repo,s.project_id,s.step_id,s.plan_revision,s.started_at,s.proof_ref
     FROM h24_v6_execution e JOIN h24_step_dispatch_v1 s
     ON s.project_id=e.next_project AND s.step_id=e.next_step AND s.plan_revision=e.next_revision
     JOIN h24_v6_execution n ON s.claim_ref=n.claim_ref
     WHERE e.claim_ref=? AND n.native_run IS NOT NULL AND s.started_at>=e.completed_at AND s.cause_ref='completion:'||e.claim_ref`,c)},
  async completed(c){return first('SELECT * FROM h24_v6_execution WHERE claim_ref=? AND completed_at IS NOT NULL',c)},
  async close(c,r,now){
   if(!id(c)||!time(now)||r?.kind!=='commit'||!time(r.id)||!time(r.startedAt)||!time(r.finishedAt)||r.finishedAt<r.startedAt||r.finishedAt>now||!hex(r.head,40)||!hex(r.digest,64)||!hex(r.correlation,64))return false;
   if(!/^[A-Za-z0-9][A-Za-z0-9-]*\/[A-Za-z0-9][A-Za-z0-9_.-]*$/.test(r.repoFull??''))return false;
   const proof='https://github.com/'+r.repoFull+'/actions/runs/'+r.id+'#commit='+r.head+';sha256='+r.digest;
   // R1 result and next internally consistent candidate are written atomically. No cascade past pause or policy revision.
   try{
    const z=await db.batch([
     st(`UPDATE h24_step_dispatch_v1 SET state='completed',exec_ref=?,started_at=?,finished_at=?,proof_ref=?,reason=NULL WHERE claim_ref=? AND state IN ('uncertain','running') AND EXISTS(
      SELECT 1 ${join} WHERE s.claim_ref=? AND e.native_run=? AND e.repo_id=? AND e.repo_full=? AND e.workflow_id=? AND e.head=? AND e.proof_digest=? AND (e.operation='commit-offline' OR (? IS NOT NULL AND ? IS NOT NULL)) AND e.correlation=? AND e.sent_at<=?+2 AND ${guard}) RETURNING claim_ref`,
     'github-run:'+r.id,r.startedAt,r.finishedAt,proof,c,c,r.id,r.repoId,r.repoFull,r.workflowId,r.head,r.digest,r.productHash??null,r.productBytes??null,r.correlation,r.startedAt),
     st(`UPDATE h24_ready_step_v1 AS q SET state='verified',proof_ref=?,reason=NULL,updated_at=?
     WHERE q.state='candidate' AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.claim_ref=? AND s.state='completed' AND s.proof_ref=? AND s.project_id=q.project_id
     AND s.step_id=q.step_id AND s.plan_revision=q.plan_revision AND s.policy_revision=q.policy_revision)
     AND EXISTS(SELECT 1 FROM h24_v6_execution e WHERE e.claim_ref=? AND e.completed_at IS NULL) RETURNING step_id`,proof,now,c,proof,c),
     st(`WITH n AS(SELECT a.project_id,a.step_id,a.plan_revision FROM h24_v6_eligible a
       JOIN h24_step_dispatch_v1 s ON s.claim_ref=? AND s.project_id=a.project_id
       JOIN h24_ready_dependency_v1 d ON d.project_id=a.project_id AND d.step_id=a.step_id AND d.plan_revision=a.plan_revision
        AND d.needed_step_id=s.step_id AND d.needed_revision=s.plan_revision
       ORDER BY a.priority,a.step_id LIMIT 1)
      UPDATE h24_v6_execution SET completed_at=?,completed_digest=?,product_sha256=?,product_json=?, (next_project,next_step,next_revision)=(SELECT project_id,step_id,plan_revision FROM n)
      WHERE claim_ref=? AND completed_at IS NULL AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s JOIN h24_ready_step_v1 q USING(project_id,step_id,plan_revision)
      WHERE s.claim_ref=? AND s.state='completed' AND s.proof_ref=? AND q.state='verified' AND q.proof_ref=?) RETURNING claim_ref`,c,now,r.digest,r.productHash??null,r.productBytes??null,c,c,proof,proof)
    ]);return z.every(q=>q.results?.length===1);
   }catch{return false;}
  }
 };
}
