#Requires -Version 5.1
param([switch]$Apply)
$ErrorActionPreference='Stop'
$n='EufemioV6RunnerPilotSvc'
$root=Join-Path ([Environment]::GetFolderPath('CommonApplicationData')) 'EufemioV6-Pilot'
$bin=Join-Path $root 'bin'
$code=Join-Path $bin 'runner-pilot-main.mjs'
$flag=Join-Path $bin 'isolated-ready.flag'
$db=Join-Path $root 'data\isolated-core.sqlite'
$key='HKLM:\SYSTEM\CurrentControlSet\Services\'+$n
$node=Join-Path ([Environment]::GetFolderPath('ProgramFiles')) 'nodejs\node.exe'
$sc=Join-Path $env:WINDIR 'System32\sc.exe'
$receipt='C:\Users\nicop\H24-Pilot-Local-20261208-verified.json'
$identity=[Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
$p=Get-ItemProperty -LiteralPath $key
$st=Get-Service -Name $n
if(!$Apply){[pscustomobject]@{Disabled=($p.Start -eq 4);Stopped=($st.Status -eq 'Stopped');Elevated=$identity.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator);Scope='NativeServiceLocalOnly'};return}
if(!$identity.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)){throw 'Administrator token required'}
if(Test-Path -LiteralPath $receipt){throw 'Receipt exists: refusing to overwrite or retry'}
$out=[ordered]@{test='CORE_LOCAL_ISOLATO';verifiedPrevious=$false;state='BLOCKED';boot='DISABLED';time=(Get-Date).ToUniversalTime().ToString('o')}
$armed=$false
$flagCreated=$false
try {
 if($p.Start -ne 4 -or $st.Status -ne 'Stopped' -or $p.ObjectName -ine ('NT SERVICE\'+$n) -or $p.ImagePath.Trim('"') -ine (Join-Path $bin 'RunnerPilotService.exe')){throw 'Wrong pilot service configuration'}
 foreach($f in @($root,$bin,$code,$db)){if(((Get-Item -LiteralPath $f).Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0){throw 'Unexpected link'}}
 if((Get-FileHash -LiteralPath $code -Algorithm SHA256).Hash -ne '77A615A243E050EACAF6BE7CB2FB9D09F62E98F6519BE82F85762F3675FF29BD'){throw 'Unexpected code digest'}
 if(Test-Path -LiteralPath $flag){throw 'Unexpected ready marker'}
 $read='const {DatabaseSync}=require("node:sqlite");const d=new DatabaseSync(process.argv[2],{readOnly:true});const jobs=d.prepare("SELECT task,fence,state FROM jobs ORDER BY task").all();const pids=d.prepare("SELECT DISTINCT pid FROM pilot_idle ORDER BY pid").all().map(r=>r.pid);console.log(JSON.stringify({jobs,pids}));d.close()'
 $readFile=Join-Path $bin 'verify-pilot-process-v2.cjs'
 if(Test-Path -LiteralPath $readFile){throw 'Existing process verifier'}
 [IO.File]::WriteAllText($readFile,$read,[Text.UTF8Encoding]::new($false))
 $v=& $node $readFile $db
 if($LASTEXITCODE -ne 0){throw 'Test database read failed'}
 $baseline=$v|ConvertFrom-Json
 if(@($baseline.jobs).Count -ne 2 -or @($baseline.pids).Count -lt 1 -or $baseline.jobs[0].task -ne 'fixture-late-01' -or $baseline.jobs[1].task -ne 'fixture-late-02' -or @($baseline.jobs|Where-Object {$_.state -ne 'done' -or $_.fence -ne 1}).Count -ne 0){throw 'Expected two verified offline results, with no second lease'}
 $out.verifiedPrevious=$true
 $out.evidence='fixture-late-01 and fixture-late-02 done; both fence=1'
 [IO.File]::WriteAllText($flag,'H24-WINDOWS-PILOT-ISOLATED-V1',[Text.UTF8Encoding]::new($false));$flagCreated=$true
 Set-Service -Name $n -StartupType Manual;$armed=$true
 Start-Service -Name $n
 $newPid=$null
 for($i=0;$i -lt 30;$i++){
  $v=& $node $readFile $db
  if($LASTEXITCODE -eq 0){
    $later=$v|ConvertFrom-Json
    $fresh=@($later.pids|Where-Object {$_ -notin $baseline.pids})
    if($fresh.Count -eq 1){$candidate=Get-Process -Id $fresh[0] -ErrorAction SilentlyContinue;if($candidate.ProcessName -eq 'node'){$newPid=$fresh[0];break}}
  }
  Start-Sleep -Milliseconds 400
 }
 if(!$newPid -or (Get-Service -Name $n).Status -ne 'Running' -or !(Get-Process -Id $newPid -ErrorAction SilentlyContinue)){throw 'No real new isolated runner process'}
 & $sc config $n 'start=' 'delayed-auto'
 if($LASTEXITCODE -ne 0){throw 'Automatic restart configuration failed'}
 $now=Get-ItemProperty -LiteralPath $key
 if($now.Start -ne 2 -or $now.DelayedAutostart -ne 1 -or (Get-Service -Name $n).Status -ne 'Running'){throw 'Automatic startup not verified'}
 $out.state='RUNNING_LOCAL_ONLY';$out.boot='DELAYED_AUTO';$out.runnerPid=$newPid
}catch{
 $out.error=$_.Exception.Message
 if($armed){try{if((Get-Service -Name $n).Status -ne 'Stopped'){Stop-Service -Name $n}}finally{Set-Service -Name $n -StartupType Disabled}}
 if($flagCreated -and (Test-Path -LiteralPath $flag)){Remove-Item -LiteralPath $flag}
}finally{
 $json=$out|ConvertTo-Json -Compress
 $f=[IO.File]::Open($receipt,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write,[IO.FileShare]::Read)
 try{$w=[IO.StreamWriter]::new($f);$w.WriteLine($json);$w.Dispose()}finally{$f.Dispose()}
 $json
}
