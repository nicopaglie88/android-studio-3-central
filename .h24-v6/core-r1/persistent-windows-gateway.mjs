import {makePersistentWindowsGateway} from './persistent-core-router.mjs';
import {makeAccessAppVerifier} from './windows-access-verifier.mjs';

let identity;
export default {async fetch(request,env){
 if(env.H24_WINDOWS_LINK_MODE!=='link-only')return new Response(null,{status:404});
 const key=JSON.stringify([env.H24_ACCESS_ISSUER,env.H24_ACCESS_AUD]);
 try{
  if(identity?.key!==key)identity={key,verify:makeAccessAppVerifier({issuer:env.H24_ACCESS_ISSUER,audience:env.H24_ACCESS_AUD})};
  return await makePersistentWindowsGateway({origin:env.H24_WINDOWS_ORIGIN,verifyAccess:identity.verify,core:env.H24_CORE_LINK,enabled:true})(request);
 }catch{return new Response(null,{status:503});}
}};
