$code=Get-Content -LiteralPath (Join-Path $PSScriptRoot 'windows-pinned-child.cs') -Raw
Add-Type -TypeDefinition $code
$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath($env:TEMP)
$name='H24HostProbe043-' + [Guid]::NewGuid().ToString('N')
$d=[IO.Path]::GetFullPath((Join-Path $root $name))
if((Split-Path -Parent $d) -ne $root -or (Test-Path -LiteralPath $d)){throw 'Invalid fresh probe path'}
$child=Join-Path $d 'supervisor.cjs'
$old=$env:NODE_OPTIONS
$list=[Collections.Generic.List[string]]::new()
try {
 New-Item -ItemType Directory -Path $d | Out-Null
 if((Get-Item -LiteralPath $d).Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Unexpected link'}
 $js=@'
// Private parent/child pipe only: no routes, credentials, paths or shell instructions.
function createStopChannel(input=process.stdin){
 const controller=new AbortController(), max=16;
 let buffer='',drop=false,disposed=false;
 const cancel=reason=>{if(!controller.signal.aborted)controller.abort(reason);};
 const end=()=>cancel('service_pipe_closed');
 const fault=()=>cancel('service_pipe_error');
 function data(chunk){
  if(controller.signal.aborted||disposed)return;
  for(const byte of (Buffer.isBuffer(chunk)?chunk:Buffer.from(chunk))){
   if(byte===10){
    if(!drop&&(buffer==='H24_STOP'||buffer==='H24_STOP\r'))cancel('service_stop');
    buffer='';drop=false;
    if(controller.signal.aborted)return;
   }else if(!drop){
    if(byte>127||buffer.length>=max){drop=true;buffer='';}
    else buffer+=String.fromCharCode(byte);
   }
  }
 }
 input.on('data',data);input.once('end',end);input.once('error',fault);
 if(input.readableEnded||input.destroyed)end();
 return {signal:controller.signal,dispose(){
  if(disposed)return;disposed=true;
  input.off('data',data);input.off('end',end);input.off('error',fault);
  if(input===process.stdin)input.destroy(); // this child exclusively owns its inherited control pipe
 }};
}
const stop=createStopChannel(process.stdin);
stop.signal.addEventListener('abort',()=>{stop.dispose();process.exitCode=0;},{once:true});
process.stdout.write('READY\n');
'@
 [IO.File]::WriteAllText($child,$js,[Text.UTF8Encoding]::new($false))
 $node=(Get-Command node.exe -ErrorAction Stop).Source
 $nh=(Get-FileHash -LiteralPath $node -Algorithm SHA256).Hash
 $ch=(Get-FileHash -LiteralPath $child -Algorithm SHA256).Hash
 # This variable changes this test process only; a correctly isolated child never inherits it.
 $env:NODE_OPTIONS='--invalid-for-h24-probe'
 $r=[H24HostProbe]::Check($node,$nh,$d,$ch)
 if($r -ne 'ready,locked,cooperative,hash-rejected,path-rejected'){throw "Probe result: $r"}
 $list.Add($r)
} finally {
 $env:NODE_OPTIONS=$old
 if(Test-Path -LiteralPath $child){Remove-Item -LiteralPath $child}
 if(Test-Path -LiteralPath $d){Remove-Item -LiteralPath $d}
}
if(Test-Path -LiteralPath $d){throw 'Probe cleanup failed'}
$list.Add('cleanup-verified'); $list -join ' | '
