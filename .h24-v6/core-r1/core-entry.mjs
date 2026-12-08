import {makeLedger} from './ledger.mjs';
import {cycle} from './cycle.mjs';
// Call this hook after the existing Sentinel and reconciliations.
// Input is the platform scheduled event, not an HTTP request.
export async function fromExistingCoreCron(event,env){
 if(event?.cron!=='*/5 * * * *'||env.H24_V6_EXEC_ENABLED!=='1'||!env.DB||!env.V6_PROJECT_EXECUTOR)return [];
 return cycle({kind:'existing_core_tick',at:Math.floor(event.scheduledTime/1000),
   ledger:makeLedger(env.DB),provider:env.V6_PROJECT_EXECUTOR});
}
