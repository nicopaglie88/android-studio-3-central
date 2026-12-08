import {WorkerEntrypoint} from 'cloudflare:workers';
import {makeLedger} from './ledger.mjs';
import {makeGitHub} from './transport.mjs';
const now=()=>Math.floor(Date.now()/1000);
const safeRepo=(env,a)=>{
 const raw=env.H24_V6_EXEC_APPROVED_REPOS;
 if(typeof raw!=='string'||raw.length>500)return false;
 return !!a&&raw.split(',').includes(a.repo_id+':'+a.repo_full);
};
export default {fetch(){return new Response(null,{status:404})}};
// Private service binding only. This module has no public policy, timer, or listener.
export class V6ProjectExecutor extends WorkerEntrypoint {
 #gh(){return makeGitHub({token:this.env.H24_V6_GITHUB_EXEC_TOKEN});}
 #db(){return makeLedger(this.env.DB);}
 async preflight(a){return safeRepo(this.env,a)&&await this.#gh().preflight(a);}
 async dispatch(_a,k,c,lease){
  const q=await this.#db().enterProvider(c,k,now(),lease);
  if(!safeRepo(this.env,q))return null;
  return this.#gh().dispatch(q,k);
 }
 async findExact(_a,k,c){
  const q=await this.#db().claimForRead(c,k);
  return safeRepo(this.env,q)?this.#gh().findExact(q,k):null;
 }
 async read(_a,n,k,c){
  const q=await this.#db().claimForRead(c,k);
  return safeRepo(this.env,q)&&q.native_run===n?this.#gh().read(q,n):null;
 }
 async readProof(_a,k,run,c){
  const q=await this.#db().claimForRead(c,k);
  if(!safeRepo(this.env,q)||q.native_run!==run?.id)return null;
  const canonical=await this.#gh().read(q,q.native_run);
  return this.#gh().readProof(q,k,canonical);
 }
}
