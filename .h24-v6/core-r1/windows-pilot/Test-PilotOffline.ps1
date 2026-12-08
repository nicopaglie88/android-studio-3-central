#Requires -Version 5.1
param([switch]$Run)
$ErrorActionPreference='Stop'
$n='EufemioV6RunnerPilotSvc'
$sid='NT SERVICE\'+$n
$key='HKLM:\SYSTEM\CurrentControlSet\Services\'+$n
$root=Join-Path ([Environment]::GetFolderPath('CommonApplicationData')) 'EufemioV6-Pilot'
$bin=Join-Path $root 'bin'
$data=Join-Path $root 'data'
$code=Join-Path $bin 'runner-pilot-main.mjs'
$flag=Join-Path $bin 'isolated-ready.flag'
$node=Join-Path ([Environment]::GetFolderPath('ProgramFiles')) 'nodejs\node.exe'
$source='C:\Users\nicop\H24-RunnerPilot-Offline-20261208.mjs'
$sha='77A615A243E050EACAF6BE7CB2FB9D09F62E98F6519BE82F85762F3675FF29BD'
$identity=[Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
$p=Get-ItemProperty -LiteralPath $key
$st=Get-Service -Name $n
if(!$Run){
 [pscustomobject]@{Stage='OFFLINE_ONLY';Disabled=($p.Start -eq 4);Stopped=($st.Status -eq 'Stopped');SourceMatches=((Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash -eq $sha);ExistingFixture=(Test-Path -LiteralPath $code);Elevated=$identity.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)}
 return
}
if(!$identity.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)){throw 'Administrator token required; no changes made'}
if($p.Start -ne 4 -or $st.Status -ne 'Stopped' -or $p.ObjectName -ine $sid -or $p.ImagePath.Trim('"') -ine (Join-Path $bin 'RunnerPilotService.exe')){throw 'Wrong service configuration'}
if((Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash -ne $sha){throw 'Offline fixture hash mismatch'}
foreach($d in @($root,$bin)){
 if(((Get-Item -LiteralPath $d).Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0){throw 'Unexpected link'}
}
foreach($p in @($data,$code,$flag)){if(Test-Path -LiteralPath $p){throw 'Existing pilot files: refusing to overwrite or replay'}}
function Native($tool,[string[]]$args2){& $tool @args2;if($LASTEXITCODE -ne 0){throw ('Native command failed: '+$LASTEXITCODE)}}
$ic=Join-Path $env:WINDIR 'System32\icacls.exe'
New-Item -ItemType Directory -Path $data | Out-Null
Native $ic @($root,'/grant:r',("${sid}:(RX)"))
Native $ic @($bin,'/grant:r',("${sid}:(OI)(CI)RX"))
Native $ic @($data,'/grant:r',("${sid}:(OI)(CI)M"))
Copy-Item -LiteralPath $source -Destination $code
if((Get-FileHash -LiteralPath $code -Algorithm SHA256).Hash -ne $sha){throw 'Copied source does not match'}
Native $node @($code,'setup')
[IO.File]::WriteAllText($flag,'H24-WINDOWS-PILOT-ISOLATED-V1',[Text.UTF8Encoding]::new($false))
try {
 Set-Service -Name $n -StartupType Manual
 Start-Service -Name $n
 $idle=$false
 for($i=0;$i -lt 30;$i++){ & $node $code 'armed-check'; if($LASTEXITCODE -eq 0){$idle=$true;break}; Start-Sleep -Milliseconds 400 }
 if(!$idle){throw 'No idle observation from actual service'}
 Native $node @($code,'post')
 $verified=$false
 for($i=0;$i -lt 30;$i++){ & $node $code 'check'; if($LASTEXITCODE -eq 0){$verified=$true;break}; Start-Sleep -Milliseconds 400 }
 if(!$verified){throw 'Native service did not complete two synthetic late arrivals'}
}finally{
 try{if((Get-Service -Name $n).Status -ne 'Stopped'){Stop-Service -Name $n -ErrorAction Stop}}
 finally{
   Set-Service -Name $n -StartupType Disabled
   if(Test-Path -LiteralPath $flag){Remove-Item -LiteralPath $flag}
   Get-Service -Name $n | Select-Object Name,Status,StartType
 }
}
