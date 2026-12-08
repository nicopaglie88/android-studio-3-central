import {execFileSync} from 'node:child_process';
import {readFileSync,existsSync,writeFileSync} from 'node:fs';
import {join} from 'node:path';
import {fileURLToPath} from 'node:url';
import {makePersistentPrivateLink} from './cloud-persistent/windows-pilot/persistent-private-link.mjs';
import {maintainLinkOnly} from './cloud-persistent/windows-pilot/persistent-service-heartbeat.mjs';

if(process.platform!=='win32'||process.env.H24_RUNNER_MODE!=='isolated-pilot'||process.argv.length!==2)throw Error('Fixed service host required');
const sealed=fileURLToPath(new URL('../private/core-persistent.dpapi',import.meta.url));
const root=join(process.env.SystemRoot??'C:\\Windows','System32','WindowsPowerShell','v1.0','powershell.exe');
const ctl=new AbortController();
const stop=()=>ctl.abort();
process.stdin.once('end',stop).resume();
try{
 if(existsSync(sealed)){
  const settings=JSON.parse(readFileSync(new URL('./core-persistent-policy.json',import.meta.url),'utf8'));
  if(settings.enabled===true&&settings.stage==='link-only'){
   const ps=String.raw`$ErrorActionPreference='Stop'; Add-Type -AssemblyName System.Security; $f='C:\ProgramData\EufemioV6-Pilot\private\core-persistent.dpapi'; $item=Get-Item -LiteralPath $f; if($item.Length -gt 8192 -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)){exit 2}; $bytes=[Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($f),$null,[Security.Cryptography.DataProtectionScope]::LocalMachine); try{$out=[Console]::OpenStandardOutput();$out.Write($bytes,0,$bytes.Length)}finally{[Array]::Clear($bytes,0,$bytes.Length)}`;
   const bytes=execFileSync(root,['-NoProfile','-NonInteractive','-Command',ps],{timeout:8000,maxBuffer:16384,windowsHide:true,stdio:['ignore','pipe','ignore']});
   let cfg;
   try{cfg=JSON.parse(bytes.toString('utf8'));}finally{bytes.fill(0);}
   const pkcs8=Buffer.from(cfg.pkcs8,'base64');
   let privateKey;
   try{privateKey=await crypto.subtle.importKey('pkcs8',pkcs8,'Ed25519',false,['sign']);}finally{pkcs8.fill(0);delete cfg.pkcs8;}
   const transport=makePersistentPrivateLink({expectedOrigin:settings.origin,settings:cfg,privateKey});
   const proof=fileURLToPath(new URL('../data/persistent-link-first-proof.json',import.meta.url));
   let recorded=false;
   await maintainLinkOnly({transport,signal:ctl.signal,onState(state){
    if(state==='connected'&&!recorded){
     try{writeFileSync(proof,JSON.stringify({state:'CORE_AUTHENTICATED',pid:process.pid,utc:new Date().toISOString()}),{flag:'wx',encoding:'utf8'});recorded=true;}catch{}
    }
   }});
  }
 }
}catch{ /* Any bootstrap error leaves network access closed. */ }
process.stdin.removeListener('end',stop);
if(!ctl.signal.aborted&&!process.stdin.readableEnded)await import('./runner-pilot-baseline.mjs');
