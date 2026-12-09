// No environment fallback: this candidate accepts only a D1 TEST binding.
export function makeTestCloser({db,scope}){
 if(scope!=='TEST'||typeof db?.prepare!=='function')throw Error('codex_closer_test_only');
 const bind=(s,...p)=>db.prepare(s).bind(...p);
 return async (claim,receipt,proof)=>{
  if(proof?.state!=='verified'||proof.id!==receipt?.id||!/^task_[A-Za-z0-9_-]{16,96}$/.test(proof.id??'')||
  !/^[a-f0-9]{64}$/.test(proof.sha256??'')||!/^[a-f0-9]{32}$/.test(claim?.nonce??'')||!/^[a-f0-9]{40}$/.test(claim?.base??'')||
  typeof claim.claimRef!=='string'||!claim.claimRef||typeof proof.proofRef!=='string'||!proof.proofRef.trim()||proof.proofRef.length>2048||
  !Number.isSafeInteger(proof.startedAt)||!Number.isSafeInteger(proof.finishedAt)||proof.startedAt<1||proof.startedAt>proof.finishedAt)return {state:'rejected'};
  // Insertion runs the compare-and-set closure and outbox trigger in the same SQL statement.
  const row=await bind('INSERT INTO h24_v6_codex_proof_candidate(claim_ref,nonce,native_id,base_sha,digest,proof_ref,started_at,finished_at) VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(claim_ref) DO NOTHING RETURNING claim_ref',claim.claimRef,claim.nonce,proof.id,claim.base,proof.sha256,proof.proofRef,proof.startedAt,proof.finishedAt).first();
  if(!row){
   const persisted=await bind('SELECT nonce,native_id,base_sha,digest,proof_ref,started_at,finished_at FROM h24_v6_codex_proof_candidate WHERE claim_ref=?',claim.claimRef).first();
   if(!persisted)return {state:'retry_readback'};
   const identical=persisted.nonce===claim.nonce&&persisted.native_id===proof.id&&persisted.base_sha===claim.base&&
    persisted.digest===proof.sha256&&persisted.proof_ref===proof.proofRef&&persisted.started_at===proof.startedAt&&persisted.finished_at===proof.finishedAt;
   return {state:identical?'duplicate':'conflict'};
  }
  if(row.claim_ref!==claim.claimRef)throw Error('codex_closure_reference_mismatch');
  const next=await bind("SELECT claim_ref FROM h24_v6_codex_outbox_candidate WHERE claim_ref=? AND state='pending'",claim.claimRef).first();
  return {state:'committed',outbox:next?.claim_ref??null};
 };
}
