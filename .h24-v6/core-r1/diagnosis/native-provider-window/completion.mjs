import {reconcile,recoverReceipt} from './adapter.mjs';
// Private adapter entry point. authenticate must be bound to the transport identity,
// never a self-asserted JSON field. Provider events are hints, not terminal proof.
export async function onTerminal(event,{authenticate,read,lookup,proofCheck,closeAndOutbox,notify,recordReceipt}){
 if(event?.kind!=='provider-terminal-v1'||!(/^[a-f0-9]{32}$/).test(event.nonce??'')||!(/^task_[A-Za-z0-9_-]{16,96}$/).test(event.nativeId??'')||!(await authenticate(event)))return {state:'rejected'};
 const rec=await read(event.nonce,event.nativeId);
 if(rec?.claim?.nonce!==event.nonce)return {state:'unknown_receipt'};
 let receipt=rec.receipt;
 let readRun=lookup;
 if(!receipt){
  if(rec.entered!==true)return {state:'unknown_receipt'};
  const recovered=await recoverReceipt(rec.claim,event.nativeId,{lookup,recordReceipt});
  if(!recovered)return {state:'uncertain',reason:'receipt_recovery_unproven'};
  receipt=recovered.receipt;readRun=async()=>[recovered.run];
 }
 if(receipt.id!==event.nativeId)return {state:'unknown_receipt'};
 const remote=await reconcile(rec.claim,{lookup:readRun,proofCheck},receipt);
 if(remote.state!=='verified')return remote;
 // A SINGLE D1 transaction: record immutable proof and enqueue successor intent
 // if still admitted under current policy. Pause blocks successor, not closure.
 const closed=await closeAndOutbox(rec.claim,receipt,remote);
 if(closed?.state==='duplicate'||closed?.state==='conflict')return {state:closed.state};
 if(closed?.state==='rejected')return {state:'unverified',reason:'closure_rejected'};
 if(closed?.state!=='committed')return {state:'retry_readback'};
 if(closed.outbox==null)return {...remote,outbox:null};
 try{await notify(closed.outbox);}catch{return {...remote,state:'verified_pending_recovery',outbox:closed.outbox};}
 return {...remote,outbox:closed.outbox};
}
