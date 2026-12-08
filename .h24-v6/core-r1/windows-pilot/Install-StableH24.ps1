#Requires -Version 5.1
param([switch]$Apply)
$ErrorActionPreference='Stop'
$Svc='EufemioV6RunnerPilotSvc'
$Root='C:\ProgramData\EufemioV6-Pilot'
$Bin=Join-Path $Root 'bin'
$Private=Join-Path $Root 'private'
$Main=Join-Path $Bin 'runner-pilot-main.mjs'
$Baseline=Join-Path $Bin 'runner-pilot-baseline.mjs'
$Backup=Join-Path $Bin 'runner-pilot-pre-persistent.bak'
$Target=Join-Path $Bin 'cloud-persistent'
$Policy=Join-Path $Bin 'core-persistent-policy.json'
$SealDest=Join-Path $Private 'core-persistent.dpapi'
$Seal=Join-Path $PSScriptRoot 'core-persistent.dpapi'
$PolicySource=Join-Path $PSScriptRoot 'core-persistent-policy.json'
$Node='C:\Program Files\nodejs\node.exe'
$Receipt=Join-Path $PSScriptRoot 'stable-install-receipt.json'
$Proof=Join-Path $Root 'data\persistent-link-first-proof.json'
$Hashes=@{
 'windows-auth.mjs'='97F3FD3BE8B12AFCDC23114AB63DF1A88A843C03B73C2CFDAE81695961C0FB27';
 'windows-pilot\persistent-private-link.mjs'='0E8AFE9C772475163944E965B3A359638ED3B2926135CC41E23FD93CC5999663';
 'windows-pilot\persistent-service-heartbeat.mjs'='4C06048A07DAD16DD27244C8FE4A33066E2B2E7DF8000984EB112ED87ABC3C5A';
 'windows-pilot\persistent-service-main.mjs'='32A4113D609F2DE64D6FED326522674AEB360ED685041142938D5AC0011AB015'
}
$ExpectedBaseline='77A615A243E050EACAF6BE7CB2FB9D09F62E98F6519BE82F85762F3675FF29BD'
$ExpectedCurrent='65AD76C50F4A6398D94E8926AFD3759528CA74A53C66A7ED9D72528B8110456B'
function NoLink([string]$P){
 $q=Get-Item -LiteralPath $P
 if(($q.Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0){throw 'Unexpected filesystem link'}
 return $q
}
function HashOK([string]$P,[string]$H){
 [void](NoLink $P)
 if((Get-FileHash -LiteralPath $P).Hash -ine $H){throw 'Source or baseline hash mismatch'}
}
function Test-Package{
 foreach($f in $Hashes.Keys){HashOK (Join-Path $PSScriptRoot $f) $Hashes[$f]}
 return [bool]((Test-Path -LiteralPath $PolicySource -PathType Leaf) -and (Test-Path -LiteralPath $Seal -PathType Leaf))
}
if(!$Apply){
 $ready=Test-Package
 Write-Host 'H24 V6 | Collegamento privato stabile' -ForegroundColor Cyan
 Write-Host 'Installazione: riavvio del solo servizio H24. Nessun riavvio del PC e nessun incarico.'
 if($ready){Write-Host 'Pacchetto e configurazione presenti. La verifica del CORE avviene separatamente.'}
 else{Write-Host 'Pacchetto verificato. In attesa della configurazione privata del CORE. Nessuna modifica applicata.' -ForegroundColor Yellow}
 return
}

$Phase='preflight';$Stopped=$false;$Switched=$false;$CreatedTarget=$false;$CreatedPolicy=$false;$CreatedSeal=$false
try {
 $pr=[Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
 if(!$pr.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)){throw 'Administrator confirmation required'}
 if(!(Test-Package)){throw 'Private CORE configuration missing'}
 foreach($p in @($Root,$Bin,$Private,(Join-Path $Root 'data'),$Node)){[void](NoLink $p)}
 HashOK $Main $ExpectedCurrent
 HashOK $Baseline $ExpectedBaseline
 $sr=Get-ItemProperty ('HKLM:\SYSTEM\CurrentControlSet\Services\'+$Svc)
 if($sr.ObjectName -ine ('NT SERVICE\'+$Svc) -or $sr.ImagePath.Trim('"') -ine (Join-Path $Bin 'RunnerPilotService.exe') -or $sr.Start -ne 2 -or $sr.DelayedAutostart -ne 1 -or (Get-Service $Svc).Status -ne 'Running'){throw 'Service configuration changed'}
 foreach($p in @($Target,$Policy,$SealDest,$Backup,$Proof)){if(Test-Path -LiteralPath $p){throw 'Persistent installation path already occupied'}}
 if((NoLink $Seal).Length -gt 8192 -or (NoLink $PolicySource).Length -gt 1024){throw 'Invalid CORE package limits'}
 $params=Get-Content -LiteralPath $PolicySource -Raw -Encoding UTF8|ConvertFrom-Json
 if($params.stage -cne 'link-only' -or $params.enabled -ne $true -or $params.origin -cne 'https://h24-v6-nicola-link.nicopaglie.workers.dev'){throw 'Expected authenticated link-only gateway'}
 Add-Type -AssemblyName System.Security
 $plain=[Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($Seal),$null,[Security.Cryptography.DataProtectionScope]::LocalMachine)
 try{
  $config=[Text.Encoding]::UTF8.GetString($plain)|ConvertFrom-Json
  if($config.origin -cne $params.origin -or $config.mode -cne 'persistent-private' -or $config.enabled -ne $true -or !$config.pkcs8 -or !$config.clientId -or !$config.clientSecret -or !$config.keyId){throw 'Protected CORE identity mismatch'}
 }finally{[Array]::Clear($plain,0,$plain.Length)}
 $acl=Get-Acl -LiteralPath $Private
 $svcSid=([Security.Principal.NTAccount]::new('NT SERVICE\'+$Svc).Translate([Security.Principal.SecurityIdentifier])).Value
 $allowed=@('S-1-5-18','S-1-5-32-544',$svcSid)
 if(!$acl.AreAccessRulesProtected){throw 'Private credential directory is not protected'}
 foreach($ace in $acl.Access){if($ace.AccessControlType -eq 'Allow' -and $ace.IdentityReference.Translate([Security.Principal.SecurityIdentifier]).Value -notin $allowed){throw 'Unexpected credential-directory access'}}
 $Phase='copy'
 New-Item -ItemType Directory -Path (Join-Path $Target 'windows-pilot')|Out-Null;$CreatedTarget=$true
 foreach($f in $Hashes.Keys){Copy-Item -LiteralPath (Join-Path $PSScriptRoot $f) -Destination (Join-Path $Target $f); HashOK (Join-Path $Target $f) $Hashes[$f]}
 Copy-Item -LiteralPath $PolicySource -Destination $Policy;$CreatedPolicy=$true
 Copy-Item -LiteralPath $Seal -Destination $SealDest;$CreatedSeal=$true
 $New=Join-Path $Target 'windows-pilot\persistent-service-main.mjs'
 & $Node --check $New
 if($LASTEXITCODE -ne 0){throw 'Invalid Node entrypoint'}
 $Phase='replace'
 Stop-Service -Name $Svc;$Stopped=$true
 [IO.File]::Replace($New,$Main,$Backup);$Switched=$true
 $Phase='restart'
 Start-Service -Name $Svc
 Start-Sleep -Seconds 4
 if((Get-Service $Svc).Status -ne 'Running'){throw 'Service did not remain running'}
 $c=Get-CimInstance Win32_Service -Filter ("Name='"+$Svc+"'")
 $child=@(Get-CimInstance Win32_Process -Filter ('ParentProcessId='+$c.ProcessId)|Where-Object Name -eq 'node.exe')
 if($child.Count -ne 1){throw 'Expected exactly one service child'}
 $Phase='verify-core'
 $Observed=$null
 for($i=0;$i -lt 20;$i++){
  if(Test-Path -LiteralPath $Proof){
   [void](NoLink $Proof)
   try{$Observed=Get-Content -LiteralPath $Proof -Raw -Encoding UTF8|ConvertFrom-Json}catch{$Observed=$null}
   if($Observed.state -eq 'CORE_AUTHENTICATED' -and [int]$Observed.pid -eq [int]$child[0].ProcessId){break}
  }
  Start-Sleep -Seconds 1
 }
 if($Observed.state -ne 'CORE_AUTHENTICATED' -or [int]$Observed.pid -ne [int]$child[0].ProcessId){throw 'No authenticated CORE response from new child'}
 @{state='SERVICE_AND_CORE_LINK_VERIFIED';servicePid=$c.ProcessId;nodePid=$child[0].ProcessId;utc=(Get-Date).ToUniversalTime().ToString('o')}|ConvertTo-Json -Compress|Set-Content -LiteralPath $Receipt -Encoding UTF8
 Write-Host 'Servizio H24 avviato e risposta privata del CORE ricevuta. Nessun incarico attivato.' -ForegroundColor Green
} catch {
 $Type=$_.Exception.GetBaseException().GetType().Name
 if($Switched){
  if((Get-Service $Svc).Status -eq 'Running'){Stop-Service $Svc}
  HashOK $Backup $ExpectedCurrent
  Copy-Item -LiteralPath $Backup -Destination $Main -Force
 }
 if($CreatedSeal -and (Test-Path -LiteralPath $SealDest)){Remove-Item -LiteralPath $SealDest -Force}
 if($CreatedPolicy -and (Test-Path -LiteralPath $Policy)){Remove-Item -LiteralPath $Policy -Force}
 if($CreatedTarget -and (Test-Path -LiteralPath $Target)){
  foreach($f in $Hashes.Keys){$x=Join-Path $Target $f;if(Test-Path -LiteralPath $x){Remove-Item -LiteralPath $x}}
  Remove-Item -LiteralPath (Join-Path $Target 'windows-pilot')
  Remove-Item -LiteralPath $Target
 }
 if($Stopped -and (Get-Service $Svc).Status -ne 'Running'){Start-Service $Svc}
 @{state='NOT_INSTALLED';phase=$Phase;failureType=$Type;service=(Get-Service $Svc).Status.ToString();utc=(Get-Date).ToUniversalTime().ToString('o')}|ConvertTo-Json -Compress|Set-Content -LiteralPath $Receipt -Encoding UTF8
 Write-Host ('Installazione non eseguita: '+$Phase+'.') -ForegroundColor Yellow
 exit 2
}finally{
 if($CreatedSeal -and (Test-Path -LiteralPath $Seal)){Remove-Item -LiteralPath $Seal -Force}
}
