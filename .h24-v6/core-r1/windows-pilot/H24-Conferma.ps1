#Requires -Version 5.1
param([switch]$PreviewOnly)
$ErrorActionPreference='Stop'
$Installer=Join-Path $PSScriptRoot 'Install-StableH24.ps1'
$Expected='A5DE82205265EE93898DEEBD7E4A649470E1AC7E0F9026AB32BEE161FBD9DDCD'
if((Get-FileHash -LiteralPath $Installer).Hash -ine $Expected){throw 'Pacchetto non verificato'}
& $Installer
if($PreviewOnly){return}
if(!(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'core-persistent-policy.json') -PathType Leaf) -or !(Test-Path -LiteralPath (Join-Path $PSScriptRoot 'core-persistent.dpapi') -PathType Leaf)){return}
$escaped=$Installer.Replace("'","''")
$run="`$p='$escaped'; if((Get-FileHash -LiteralPath `$p).Hash -ine '$Expected'){throw 'Pacchetto non verificato'}; & `$p -Apply"
$encoded=[Convert]::ToBase64String([Text.Encoding]::Unicode.GetBytes($run))
Start-Process -FilePath (Join-Path $PSHOME 'powershell.exe') -Verb RunAs -ArgumentList @('-NoProfile','-NoExit','-EncodedCommand',$encoded) -ErrorAction Stop
