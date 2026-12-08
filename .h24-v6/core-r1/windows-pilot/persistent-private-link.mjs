import {createWindowsAuthorization} from '../windows-auth.mjs';
const paths=new Set(['/claim','/status','/result']);
const value=s=>typeof s==='string'&&/^[A-Za-z0-9._:/-]{1,180}$/.test(s);

// Transport only: the CORE owns authorization, leases, proof and dispatch.
// An absent, disabled, or inconsistent service configuration never connects.
export function makePersistentPrivateLink({expectedOrigin,settings,privateKey,fetcher=fetch,clock}){
 const url=new URL(expectedOrigin);
 if(url.protocol!=='https:'||url.origin!==expectedOrigin||settings?.origin!==expectedOrigin||
    settings?.mode!=='persistent-private'||settings?.enabled!==true||
    !value(settings.clientId)||!value(settings.clientSecret))throw Error('Persistent CORE link is not configured');
 const {clientId,clientSecret,keyId}=settings;
 const sign=createWindowsAuthorization({origin:expectedOrigin,keyId,privateKey,clock});
 return async (path,body,{signal}={})=>{
  if(!paths.has(path)||typeof body!=='string'||new TextEncoder().encode(body).length>1024)throw Error('Request outside CORE scope');
  const timeout=AbortSignal.timeout(8000);
  const lifecycle=signal?AbortSignal.any([signal,timeout]):timeout;
  if(lifecycle.aborted)throw lifecycle.reason;
  const authorization=await sign({method:'POST',audience:expectedOrigin,path,body});
  if(lifecycle.aborted)throw lifecycle.reason;
  const reply=await fetcher(expectedOrigin+path,{method:'POST',redirect:'error',signal:lifecycle,
   headers:{'content-type':'application/json',authorization,'CF-Access-Client-Id':clientId,'CF-Access-Client-Secret':clientSecret},body});
  if([401,403].includes(reply.status))throw Error('CORE service identity refused');
  // Return uncertain HTTP statuses to the caller. Never replay here.
  return reply;
 };
}
