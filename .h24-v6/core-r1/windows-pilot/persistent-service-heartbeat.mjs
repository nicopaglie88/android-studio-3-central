import {setTimeout as delay} from 'node:timers/promises';
const wait=(ms,signal)=>delay(ms,undefined,{signal}).catch(e=>{if(e.name!=='AbortError')throw e;});

// Reuse the service's execution loop; no Cloudflare cron or Windows scheduled task.
// A 204 proves link reachability only. This stage never executes or completes jobs.
export async function maintainLinkOnly({transport,signal,sleep=wait,onState=()=>{}}){
 let failures=0;
 while(!signal.aborted){
  let state='unreachable';
  try{
   const r=await transport('/claim','{}',{signal});
   if(r.status===204){failures=0;state='connected';}
   else{
    // Do not continue polling if a project claim ever reaches this mode.
    if(r.status===200){await r.body?.cancel();onState('wrong_core_mode');return;}
    await r.body?.cancel();
   }
  }catch{if(signal.aborted)return;}
  if(state!=='connected')failures++;
  onState(state);
  await sleep(state==='connected'?60000:Math.min(300000,60000*2**Math.min(failures-1,3)),signal);
 }
}
