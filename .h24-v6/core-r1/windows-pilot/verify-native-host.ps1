$src = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'RunnerPilotService.cs')
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.ServiceProcess.ServiceController
$refs=@(Get-ChildItem (Join-Path $PSHOME 'ref') -Filter '*.dll' | Select-Object -ExpandProperty FullName)
if(!($refs -match 'System.ServiceProcess.ServiceController.dll')){$refs+= [System.ServiceProcess.ServiceBase].Assembly.Location}
Add-Type -TypeDefinition $src -ReferencedAssemblies $refs -ErrorAction Stop
$t=[H24RunnerPilotService]
if(!$t::CanEnter('NT SERVICE\EufemioV6RunnerPilotSvc',$false,$true,'H24-WINDOWS-PILOT-ISOLATED-V1')){throw 'allow failed'}
if($t::CanEnter('NT AUTHORITY\SYSTEM',$false,$true,'H24-WINDOWS-PILOT-ISOLATED-V1')){throw 'wrong account accepted'}
if($t::CanEnter('NT SERVICE\EufemioV6RunnerPilotSvc',$true,$true,'H24-WINDOWS-PILOT-ISOLATED-V1')){throw 'admin allowed'}
if($t::CanEnter('NT SERVICE\EufemioV6RunnerPilotSvc',$false,$false,'H24-WINDOWS-PILOT-ISOLATED-V1')){throw 'missing client accepted'}
if($t::CanEnter('NT SERVICE\EufemioV6RunnerPilotSvc',$false,$true,'wrong-mode')){throw 'wrong mode accepted'}
'PASS compiled service class in memory; 5 start guard assertions; did not call Main or SCM'
