import {WorkerEntrypoint} from 'cloudflare:workers';
import {makePersistentCoreLinkOnly} from './persistent-core-router.mjs';

// Additive named entrypoint for the existing CORE. Does not replace default fetch or cron.
export class H24WindowsPrivateLink extends WorkerEntrypoint {
 async fetch(request){
  const e=this.env;
  if(e.H24_WINDOWS_LINK_MODE!=='link-only')return new Response(null,{status:404});
  try{return await makePersistentCoreLinkOnly({origin:e.H24_WINDOWS_ORIGIN,db:e.DB,runner:e.H24_WINDOWS_RUNNER,enabled:true})(request);}
  catch{return new Response(null,{status:503});}
 }
}
