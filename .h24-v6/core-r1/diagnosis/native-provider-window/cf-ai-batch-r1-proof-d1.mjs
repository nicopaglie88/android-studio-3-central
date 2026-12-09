const same='r.claim_ref=? AND r.project_id=? AND r.step_id=? AND r.policy_revision=? AND r.fence=? AND r.model=? AND r.request_id=? AND r.external_ref=? AND r.opened_ms=? AND r.expires_ms=?';
const HASH=/^[0-9a-f]{64}$/;
export function makeAiBatchProofCas({scope,db}={}){
 if(scope!=='TEST'||typeof db?.prepare!=='function')throw new Error('test_batch_proof_closed');
 return async p=>{
  const r=p?.receipt; const t=Date.parse(p?.eventAt);
  if(!r||!Number.isFinite(t)||t<r.openedAt||t>r.expiresAt)return 'stale';
  if(p.kind==='success'){
   if(typeof p.artifact!=='string'||!p.artifact.length||p.artifact.length>12000||!HASH.test(p.sha256))return 'stale';
   const raw=new TextEncoder().encode(p.artifact);
   if(raw.byteLength>12000)return 'stale';
   const h=Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',raw)),c=>c.toString(16).padStart(2,'0')).join('');
   if(h!==p.sha256)return 'stale';
  } else if(p.kind!=='failure'||p.artifact!==null||p.sha256!==null)return 'stale';
  const key=[r.claimRef,r.projectId,r.stepId,r.policyRevision,r.fence,r.model,r.requestId,r.externalRef,r.openedAt,r.expiresAt];
  const out=await db.prepare(`INSERT INTO h24_ai_r1_batch_proof_test(claim_ref,kind,artifact,sha256,event_at)
    SELECT r.claim_ref,?,?,?,? FROM h24_ai_r1_batch_receipt_test r WHERE ${same}
     AND unixepoch('now','subsec')*1000 BETWEEN r.opened_ms AND r.expires_ms
     ON CONFLICT(claim_ref) DO NOTHING RETURNING claim_ref`)
   .bind(p.kind,p.artifact,p.sha256,p.eventAt,...key).first();
  const existing=await db.prepare(`SELECT p.kind,p.artifact,p.sha256
    FROM h24_ai_r1_batch_receipt_test r JOIN h24_ai_r1_batch_proof_test p USING(claim_ref) WHERE ${same}`)
   .bind(...key).first();
  if(!existing)return 'stale';
  if(existing.kind!==p.kind||existing.artifact!==p.artifact||existing.sha256!==p.sha256)return 'conflict';
  return out?.claim_ref===r.claimRef?'recorded':'duplicate';
 };
}
