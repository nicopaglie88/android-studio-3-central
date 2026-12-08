const id=x=>typeof x==='string'&&/^[a-zA-Z0-9._:/-]{1,180}$/.test(x);
const seq=x=>Number.isSafeInteger(x)&&x>0;
const hash=x=>typeof x==='string'&&/^[0-9a-f]{64}$/.test(x);
const joined='FROM h24_step_dispatch_v1 s JOIN h24_v6_windows_attempt w USING(claim_ref)';
const scope='w.runner=? AND s.project_id=? AND s.step_id=? AND s.plan_revision=? AND w.fence=?';
export function makeWindowsCore({db,clock=()=>Math.floor(Date.now()/1000),uuid=()=>crypto.randomUUID(),verifyProduct}){
 if(!db?.prepare||!db?.batch||typeof verifyProduct!=='function')throw Error('Missing canonical CORE bindings');
 const st=(q,...p)=>db.prepare(q).bind(...p);
 const find=async(r,c)=>id(r)&&id(c?.project)&&id(c?.task)&&seq(c?.revision)&&c?.fence===1?
   st(`SELECT s.*,w.runner,w.fence,w.closed_at,w.disposition,w.expected_digest ${joined} WHERE ${scope}`,
     r,c.project,c.task,c.revision,c.fence).first():null;
 return {
  async claimNext(r){
   if(!id(r))return null;
   const now=clock(),claim='windows-pilot:'+uuid();if(!seq(now)||!id(claim))return null;
   try{
    const v=await db.batch([
     st(`INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state,reserved_at)
     SELECT a.project_id,a.step_id,a.plan_revision,a.request_key,a.decision_id,a.policy_revision,'scheduled',?,?, 'reserved',?
     FROM h24_v6_windows_pilot_ready a
     WHERE EXISTS(SELECT 1 FROM h24_v6_windows_pilot_gate WHERE id=1 AND armed=1 AND runner=? AND before_at<=? AND until_at>?)
     AND NOT EXISTS(SELECT 1 FROM h24_v6_windows_attempt w WHERE w.runner=? AND w.closed_at IS NULL)
     AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=a.project_id
       AND ((s.step_id=a.step_id AND s.plan_revision=a.plan_revision) OR s.state IN('reserved','running','uncertain')))
     ORDER BY a.priority,a.project_id,a.step_id LIMIT 1 RETURNING claim_ref`,claim,claim,now,r,now,now,r),
     st(`INSERT INTO h24_v6_windows_attempt(claim_ref,runner,fence,operation,expected_digest)
       SELECT s.claim_ref,?,1,a.operation,a.expected_digest FROM h24_step_dispatch_v1 s
       JOIN h24_v6_windows_pilot_allow a USING(project_id,step_id,plan_revision) WHERE s.claim_ref=? RETURNING claim_ref`,r,claim),
     st(`SELECT s.project_id AS project,s.step_id AS task,s.plan_revision AS revision ${joined}
       WHERE s.claim_ref=? AND w.runner=? AND s.state='reserved'`,claim,r)
    ]);
    if(!v.every(x=>x.results?.length===1))return null;
    return {...v[2].results[0],operation:'sha256-fixture',fence:1};
   }catch{return null;}
  },
  async reconcile(r,c){const a=await find(r,c);return a?.state==='completed'&&a.closed_at!==null?'verified':'unknown';},
  async acceptVerifiedResult(r,c,d){
   const a=await find(r,c);if(!a||!hash(d)||a.expected_digest!==d)return 'unknown';
   if(a.state==='completed'&&a.closed_at!==null)return 'verified';
   if(a.state!=='reserved')return 'unknown';
   const proof=await verifyProduct(a);
   if(proof?.digest!==d||!id(proof?.ref)||!id(proof?.execRef)||!seq(proof.startedAt)||!seq(proof.finishedAt))return 'unknown';
   const now=clock();if(!seq(now)||proof.startedAt<a.reserved_at||proof.finishedAt<proof.startedAt||proof.finishedAt>now)return 'unknown';
   try {
    await db.batch([
     st(`UPDATE h24_v6_windows_attempt AS w SET closed_at=?,disposition=CASE WHEN EXISTS(
       SELECT 1 FROM h24_step_dispatch_v1 s JOIN h24_v6_windows_pilot_ready a USING(project_id,step_id,plan_revision,policy_revision)
       WHERE s.claim_ref=w.claim_ref AND a.request_key=s.request_key AND a.decision_id=s.decision_id
     ) THEN 'verified' ELSE 'historical' END
     WHERE claim_ref=? AND runner=? AND fence=? AND closed_at IS NULL
       AND EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.claim_ref=w.claim_ref AND s.state='reserved') RETURNING claim_ref`,now,a.claim_ref,r,c.fence),
     st(`UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='terminal_proof_reconciliation' WHERE claim_ref=? AND state='reserved'
       AND EXISTS(SELECT 1 FROM h24_v6_windows_attempt WHERE claim_ref=? AND closed_at=?) RETURNING claim_ref`,a.claim_ref,a.claim_ref,now),
     st(`UPDATE h24_step_dispatch_v1 SET state='completed',started_at=?,finished_at=?,exec_ref=?,proof_ref=?,reason=NULL WHERE claim_ref=? AND state='uncertain'
       AND EXISTS(SELECT 1 FROM h24_v6_windows_attempt WHERE claim_ref=? AND closed_at=?) RETURNING claim_ref`,proof.startedAt,proof.finishedAt,proof.execRef,proof.ref,a.claim_ref,a.claim_ref,now),
     st(`UPDATE h24_ready_step_v1 AS q SET state='verified',proof_ref=?,updated_at=? WHERE q.state='candidate' AND EXISTS(
       SELECT 1 ${joined} WHERE s.claim_ref=? AND s.state='completed' AND s.proof_ref=? AND w.closed_at=? AND w.disposition='verified'
       AND q.project_id=s.project_id AND q.step_id=s.step_id AND q.plan_revision=s.plan_revision AND q.policy_revision=s.policy_revision) RETURNING step_id`,
       proof.ref,now,a.claim_ref,proof.ref,now),
    ]);
   }catch{return 'unknown';}
   const closed=await find(r,c);return closed?.state==='completed'&&closed.closed_at!==null&&closed.proof_ref===proof.ref?'verified':'unknown';
  }
 };
}
