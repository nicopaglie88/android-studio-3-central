$ErrorActionPreference='Stop'
$root=[IO.Path]::GetFullPath($env:TEMP); $d=[IO.Path]::GetFullPath((Join-Path $root ('H24HostProbe043Build-' + [Guid]::NewGuid().ToString('N'))))
if((Split-Path -Parent $d) -ne $root -or (Test-Path -LiteralPath $d)){throw 'Invalid fresh build scope'}
$source=Join-Path $d 'HostCandidate.cs'; $out=Join-Path $d 'H24HostCandidate.exe'; $fw=Join-Path $env:windir 'Microsoft.NET\Framework64\v4.0.30319'
try {
 New-Item -ItemType Directory -Path $d | Out-Null
 if((Get-Item -LiteralPath $d).Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Unexpected link'}
 $code=(Get-Content -LiteralPath (Join-Path $PSScriptRoot 'windows-pinned-child.cs') -Raw) + [Environment]::NewLine + (Get-Content -LiteralPath (Join-Path $PSScriptRoot 'windows-service-host-r43.cs') -Raw)
 [IO.File]::WriteAllText($source,$code,[Text.UTF8Encoding]::new($false))
 & (Join-Path $fw 'csc.exe') '/nologo' '/target:exe' ('/out:'+$out) ('/r:'+(Join-Path $fw 'System.ServiceProcess.dll')) $source
 if($LASTEXITCODE -ne 0 -or -not(Test-Path -LiteralPath $out)){throw 'Compile failed'}
 [pscustomobject]@{Compiled=$true; BinaryBytes=(Get-Item -LiteralPath $out).Length; BinaryHash=(Get-FileHash -LiteralPath $out -Algorithm SHA256).Hash; Executed=$false; Installed=$false} | ConvertTo-Json -Compress
} finally {
 foreach($f in @($out,$source)){if(Test-Path -LiteralPath $f){Remove-Item -LiteralPath $f}}
 if(Test-Path -LiteralPath $d){Remove-Item -LiteralPath $d}
}
if(Test-Path -LiteralPath $d){throw 'Build scope cleanup not verified'}else{'cleanup-verified'}