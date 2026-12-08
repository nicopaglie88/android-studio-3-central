import {generateKeyPairSync} from 'node:crypto';
import {spawnSync} from 'node:child_process';
import {createInterface} from 'node:readline';
import {fileURLToPath} from 'node:url';
import {join} from 'node:path';
import {makePersistentPrivateLink} from './windows-pilot/persistent-private-link.mjs';
const origin='https://h24-v6-nicola-link.nicopaglie.workers.dev';
const sys=join(process.env.SystemRoot,'System32','WindowsPowerShell','v1.0','powershell.exe');
const target=fileURLToPath(new URL('./core-persistent.dpapi',import.meta.url));
const call=(script,input)=>spawnSync(sys,['-NoProfile','-NonInteractive','-Command',script],{
 input,env:{...process.env,H24_STABLE_TARGET:target},timeout:8000,windowsHide:true,maxBuffer:16384
});
const value=s=>typeof s==='string'&&/^[A-Za-z0-9._:/-]{1,180}$/.test(s);
if(process.argv[2]==='verify'){
 const read=String.raw`$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; $f=[Environment]::GetEnvironmentVariable('H24_STABLE_TARGET');$q=Get-Item -LiteralPath $f;if($q.Length -gt 8192 -or ($q.Attributes -band [IO.FileAttributes]::ReparsePoint)){exit 2};$bytes=[Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($f),$null,[Security.Cryptography.DataProtectionScope]::LocalMachine);try{$o=[Console]::OpenStandardOutput();$o.Write($bytes,0,$bytes.Length)}finally{[Array]::Clear($bytes,0,$bytes.Length)}`;
 const r=call(read);
 try {
  if(r.status!==0)throw Error();
  const c=JSON.parse(r.stdout.toString('utf8'));
  const bits=Buffer.from(c.pkcs8,'base64');
  let key;try{key=await crypto.subtle.importKey('pkcs8',bits,'Ed25519',false,['sign']);}finally{bits.fill(0);delete c.pkcs8;}
  const send=makePersistentPrivateLink({expectedOrigin:origin,settings:c,privateKey:key});
  const response=await send('/claim','{}');
  console.log('CORE_LINK_HTTP='+response.status);
  if(response.status!==204)process.exitCode=2;
 }catch{console.error('CORE_LINK_CHECK_FAILED');process.exitCode=2;}
 finally{r.stdout?.fill(0);}
}else{
 const rl=createInterface({input:process.stdin,crlfDelay:Infinity});
 console.log('READY_STABLE_CONFIG');
 for await(const line of rl){
  try{
   const c=JSON.parse(line);
   if(c.origin!==origin||c.mode!=='persistent-private'||c.enabled!==true||![c.clientId,c.clientSecret,c.keyId].every(value))throw Error();
   const {privateKey,publicKey}=generateKeyPairSync('ed25519');
   const b=privateKey.export({format:'der',type:'pkcs8'});c.pkcs8=b.toString('base64');b.fill(0);
   const src=Buffer.from(JSON.stringify(c));
   const script=String.raw`$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; $m=New-Object IO.MemoryStream; [Console]::OpenStandardInput().CopyTo($m); $b=$m.ToArray(); $m.Dispose(); try{$x=[Security.Cryptography.ProtectedData]::Protect($b,$null,[Security.Cryptography.DataProtectionScope]::LocalMachine);$target=[Environment]::GetEnvironmentVariable('H24_STABLE_TARGET'); $f=[IO.File]::Open($target,[IO.FileMode]::CreateNew);try{$f.Write($x,0,$x.Length)}finally{$f.Dispose()}}finally{[Array]::Clear($b,0,$b.Length)}`;
   let r;try{r=call(script,src);}finally{src.fill(0);delete c.pkcs8;}
   if(r.status!==0)throw Error();
   console.log('PUBLIC_HEX='+publicKey.export({type:'spki',format:'der'}).subarray(-32).toString('hex'));
  }catch{console.error('STABLE_SEAL_FAILED');process.exitCode=2;}
  break;
 }
 rl.close();process.stdin.pause();
}
