import {createHash} from 'node:crypto';
import {DatabaseSync} from 'node:sqlite';
import {setTimeout as delay} from 'node:timers/promises';
import {createWindowsAuthorization} from '../windows-auth.mjs';
import {createPilotBroker} from './pilot-bridge.mjs';

export const PILOT_ORIGIN='https://h24-v6-win-pilot-20261208.nicopaglie.workers.dev';
const PROJECT='WINDOWS-PILOT-FIXTURE';
const sha=task=>createHash('sha256').update('h24-remote-fixture-v1:'+task).digest('hex');
const valid=s=>typeof s==='string'&&/^[A-Za-z0-9._:/-]{1,180}$/.test(s);
export function createServiceCloudLink({config,privateKey,journal,signal,fetcher=fetch,now=Date.now,onState=()=>{}}){
 const ok=()=>!signal.aborted&&config.expiresAt>now();
 if(config.origin!==PILOT_ORIGIN||config.mode!=='private-fixture'||!Number.isSafeInteger(config.expiresAt)
    ||config.expiresAt-now()>30*60*1000||!ok()||!valid(config.clientId)||!valid(config.clientSecret))throw Error('Pilot configuration refused');
 const sign=createWindowsAuthorization({origin:PILOT_ORIGIN,keyId:config.keyId,privateKey,clock:()=>Math.floor(now()/1000)});
 const request=async(url,init)=>{
  if(!ok())throw Error('Pilot window closed');
  return fetcher(url,{...init,headers:{...init.headers,'CF-Access-Client-Id':config.clientId,'CF-Access-Client-Secret':config.clientSecret}});
 };
 const broker=createPilotBroker({origin:PILOT_ORIGIN,authorize:sign,fetcher:request,signal});
 async function step(){
  if(!ok())return 'closed';
  const previous=journal.read();
  if(previous){
   if(await broker.reconcile(previous)!=='verified')return 'uncertain';
   journal.clear();return 'verified';
  }
  const claim=await broker.claim();
  if(!claim)return 'idle';
  journal.write(claim);
  if(!ok()||claim.project!==PROJECT||claim.operation!=='sha256-fixture'||claim.revision!==1||!['A','B'].includes(claim.task))return 'uncertain';
  if(await broker.submit(claim,{digest:sha(claim.task)})!=='verified')return 'uncertain';
  journal.clear();return 'verified';
 }
 return {async run(){
  while(ok()){
   let state;try{state=await step();}catch {state='uncertain';}
   onState(state);
   if(ok()&&state!=='verified')await delay(2000,undefined,{signal}).catch(e=>{if(e.name!=='AbortError')throw e;});
  }
 }};
}
export function localRecoveryJournal(path){
 const db=new DatabaseSync(path);
 db.exec("PRAGMA synchronous=FULL; CREATE TABLE IF NOT EXISTS pending(id INTEGER PRIMARY KEY CHECK(id=1), claim TEXT NOT NULL)");
 return {
  read(){const v=db.prepare('SELECT claim FROM pending WHERE id=1').get();return v?JSON.parse(v.claim):null;},
  write(c){db.prepare('INSERT INTO pending VALUES (1,?)').run(JSON.stringify(c));},
  clear(){db.prepare('DELETE FROM pending WHERE id=1').run();},
  close(){db.close();}
 };
}
