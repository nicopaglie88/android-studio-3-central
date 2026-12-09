import {readNative,reconcile} from './adapter.mjs';
// Private adapter entry point. authenticate must be bound to the transport identity,
// never a self-asserted JSON field. Provider events are hints, not terminal proof.
export async function onTerminal(event,{authenticate,read,lookup,proofCheck,closeAndOutbox,notify,recordRecoveredReceipt}){
 if(event?.kind!=='provider-terminal-v1'||!(/^[a-f0-9]{32}$/).test(event.nonce??'')||!(/^task_[A-Za-z0-9_-]{16,96}$/).test(event.nativeId??'')||!(await authenticate(event)))return {state:'rejected'};
 let rec;try{rec=await read(event.nonce,event.nativeId);}catch{return {state:'retry_readback'};}
 if(rec?.claim?.nonce!==event.nonce)return {state:'unknown_receipt'};
 let savedReceipt=rec.receipt, verifiedLookup=lookup;
 if(savedReceipt==null){
  // Optional: only for a provider with authoritative nonce lookup. Neither task title nor
  // a callback's self-asserted nonce establishes correlation. No resubmit in this path.
  if(!Number.isSafeInteger(rec.providerEnteredAt)||rec.providerEnteredAt<1||typeof recordRecoveredReceipt!=='function')
   return {state:'unknown_receipt'};
  const matched=await readNative(rec.claim,lookup);
  if(matched.state!=='matched'||matched.run.id!==event.nativeId)return {state:'unknown_receipt'};
  // The persistence adapter must atomically CAS the original entered claim, nonce and base;
  // it may return an existing receipt only if identical. It must not extend or reassign a lease.
  try{savedReceipt=await recordRecoveredReceipt(rec.claim,matched.run);}catch{return {state:'retry_readback'};}
  if(savedReceipt?.id!==matched.run.id||savedReceipt.url!==matched.run.url)return {state:'receipt_conflict'};
  verifiedLookup=async()=>[matched.run];
 }
 if(savedReceipt?.id!==event.nativeId)return {state:'unknown_receipt'};
 const remote=await reconcile(rec.claim,{lookup:verifiedLookup,proofCheck},savedReceipt);
 if(remote.state!=='verified')return remote;
 // A SINGLE D1 transaction: record immutable proof and enqueue successor intent
 // if still admitted under current policy. Pause blocks successor, not closure.
 let closed;
 try{closed=await closeAndOutbox(rec.claim,savedReceipt,remote);}catch{return {state:'retry_readback'};}
 if(['duplicate','conflict','rejected'].includes(closed?.state))return {state:closed.state};
 if(closed?.state!=='committed')return {state:'retry_readback'};
 if(closed.outbox==null)return {...remote,outbox:null};
 try{await notify(closed.outbox);}catch{return {...remote,state:'verified_pending_recovery',outbox:closed.outbox};}
 return {...remote,outbox:closed.outbox};
}
