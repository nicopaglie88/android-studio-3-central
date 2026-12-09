const testOnly=(scope,db)=>{
 if(scope!=='TEST'||typeof db?.prepare!=='function')throw Error('windows_expiry_test_only');
 return (sql,...params)=>db.prepare(sql).bind(...params).first();
};
const key=x=>typeof x==='string'&&/^[A-Za-z0-9_-]{1,150}$/.test(x);
export function listWindowsReconciliation({scope,db}={}){
 const first=testOnly(scope,db);
 return async claim=>{
  if(!key(claim))return null;
  const p=await first(`SELECT d.claim_ref,l.until_at,d.state AS dispatch_state,d.exec_ref
    FROM h24_step_dispatch_v1 d JOIN r45_lease_test l USING(claim_ref)
    JOIN r45_enter_test e USING(claim_ref)
    WHERE d.claim_ref=? AND l.grant_ref=d.cause_ref AND l.until_at<=unixepoch()
      AND d.state IN ('uncertain','running')`,claim);
  return p?.claim_ref===claim?{state:'entered_or_running_need_readback',claimRef:claim,nativeRef:p.exec_ref??null}:null;
 };
}
export function expiredWindowsReservation({scope,db}={}){
 const first=testOnly(scope,db), pending=listWindowsReconciliation({scope,db});
 // Call from the existing authorized control, never from a second scheduler or a callback.
 // No cleanup or retry is possible once an effect might have been entered.
 return async claim=>{
  if(!key(claim))return {state:'no_action'};
  try{
   const r=await first(`UPDATE h24_step_dispatch_v1 SET state='blocked',reason='windows_reservation_expired_before_effect',finished_at=unixepoch()
    WHERE claim_ref=? AND state='reserved' AND started_at IS NULL AND exec_ref IS NULL
      AND EXISTS(SELECT 1 FROM r45_lease_test l WHERE l.claim_ref=h24_step_dispatch_v1.claim_ref 
          AND l.grant_ref=h24_step_dispatch_v1.cause_ref AND l.until_at<=unixepoch())
      AND NOT EXISTS(SELECT 1 FROM r45_enter_test e WHERE e.claim_ref=h24_step_dispatch_v1.claim_ref)
      AND NOT EXISTS(SELECT 1 FROM r45_native_start_test s WHERE s.claim_ref=h24_step_dispatch_v1.claim_ref)
    RETURNING claim_ref`,claim);
   if(r?.claim_ref===claim)return {state:'released_before_effect',claimRef:claim};
   return {state:await pending(claim)?'reconcile_only':'no_action'};
  }catch{return {state:'reconcile_only'};}
 };
}
