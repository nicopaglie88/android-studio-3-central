import {createRemoteJWKSet,jwtVerify} from 'jose';

function settings(issuer,audience){
 const u=new URL(issuer);
 if(u.origin!==issuer||u.protocol!=='https:'||u.port||
    !/^[a-z0-9][a-z0-9-]*\.cloudflareaccess\.com$/.test(u.hostname)||
    typeof audience!=='string'||!/^[a-f0-9]{64}$/.test(audience))throw Error('Missing exact Access configuration');
}
export function makeAccessAppVerifier({issuer,audience,keyset}){
 settings(issuer,audience);
 const keys=keyset??createRemoteJWKSet(new URL('/cdn-cgi/access/certs',issuer),{timeoutDuration:3000});
 return async token=>{
  try{
   await jwtVerify(token,keys,{issuer,audience,algorithms:['RS256'],requiredClaims:['iss','aud','exp'],clockTolerance:0});
   return true;
  }catch{return false;}
 };
}
