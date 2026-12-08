import {makeLedger} from './ledger.mjs';
import {cycle} from './cycle.mjs';
const available=env=>env.H24_V6_OBSERVE_ENABLED==='1'&&env.DB&&env.V6_PROJECT_EXECUTOR;
// Use only after the existing Sentinel. Disabling dispatch does not prevent terminal reconciliation.
export async function fromExistingCoreCron(event,env){
 if(event?.cron!=='*/5 * * * *'||!available(env))return [];
 return cycle({kind:'existing_core_tick',at:Math.floor(event.scheduledTime/1000),
   ledger:makeLedger(env.DB),provider:env.V6_PROJECT_EXECUTOR,launch:env.H24_V6_EXEC_ENABLED==='1'});
}
// Not remotely exposed by the candidate. A future existing, authenticated relay may
// invoke this with a hint (NOT a result). It still reads the native provider, then only considers the recorded successor.
export async function fromPrivateCompletionHint(hint,env){
 if(!available(env)||env.H24_V6_HINT_ENABLED!=='1')return [];
 return cycle({kind:'private_completion_hint',hint,at:Math.floor(Date.now()/1000),
  ledger:makeLedger(env.DB),provider:env.V6_PROJECT_EXECUTOR,launch:env.H24_V6_EXEC_ENABLED==='1'});
}
