// TEST D1 port. A stable profile must be allowlisted before admission, outside this module.
export function createAiLedger({db,scope,now}){
 if(scope!=='TEST'||typeof now!=='function'||typeof db?.prepare!=='function')throw Error('ai_ledger_test_only');
 const first=(q,...v)=>db.prepare(q).bind(...v).first();
 const status=(state,a)=>({state,claim:a.claim,requestId:a.requestId});
 const text=(x,max=512)=>typeof x==='string'&&x.length>0&&x.length<=max&&x.trim()===x;
 return {
  get:item=>first(`SELECT r.claim_ref claim,r.item,r.model,r.proof_gate proofGate,r.entered_ms enteredAt,r.return_until_ms returnUntil,
  r.request_id requestId,CASE WHEN s.state='completed' THEN 'verified' ELSE 'entered' END state
  FROM h24_v6_ai_receipt_test r JOIN h24_step_dispatch_v1 s USING(claim_ref)
  WHERE r.item=? AND s.state IN ('uncertain','running','completed')`,item),
  async finish(a){
   if(!a||![a.claim,a.item,a.model,a.ref,a.proofGate,a.requestId].every(v=>text(v))||
      !/^[a-f0-9]{64}$/.test(a.digest)||!Number.isSafeInteger(a.eventAt))return {state:'reconcile'};
   const current=now();
   if(!Number.isSafeInteger(current)||a.eventAt>current+30000)return status('reconcile',a);
   try{
    const inserted=await first(`INSERT INTO h24_v6_ai_proof_test(claim_ref,request_id,digest,proof_ref,event_ms)
     SELECT r.claim_ref,?,?,?,? FROM h24_v6_ai_receipt_test r JOIN h24_step_dispatch_v1 s USING(claim_ref)
     WHERE r.claim_ref=? AND r.item=? AND r.model=? AND r.proof_gate=? AND (r.request_id IS NULL OR r.request_id=?)
     AND ? BETWEEN r.entered_ms AND r.return_until_ms AND s.state IN ('uncertain','running')
     ON CONFLICT(claim_ref) DO NOTHING RETURNING claim_ref`,
      a.requestId,a.digest,a.ref,a.eventAt,a.claim,a.item,a.model,a.proofGate,a.requestId,a.eventAt);
    const saved=await first(`SELECT x.request_id,x.digest,x.proof_ref,x.event_ms,s.state FROM h24_v6_ai_proof_test x
    JOIN h24_v6_ai_receipt_test r USING(claim_ref) JOIN h24_step_dispatch_v1 s USING(claim_ref)
    WHERE x.claim_ref=? AND r.item=? AND r.model=? AND r.proof_gate=?`,a.claim,a.item,a.model,a.proofGate);
    if(!saved)return status('reconcile',a);
    if(saved.request_id!==a.requestId||saved.digest!==a.digest||saved.proof_ref!==a.ref||saved.event_ms!==a.eventAt)
      return status('conflict',a);
    if(saved.state!=='completed')return status('reconcile',a);
    return status(inserted?'verified':'duplicate',a);
   }catch{return status('reconcile',a);}
  }
 };
}
