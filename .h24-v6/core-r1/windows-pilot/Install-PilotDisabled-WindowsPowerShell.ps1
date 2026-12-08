#Requires -Version 5.1
[CmdletBinding(SupportsShouldProcess=$true)]
param([switch]$Install)
$ErrorActionPreference='Stop'
$name='EufemioV6RunnerPilotSvc'
$root=Join-Path ([Environment]::GetFolderPath('CommonApplicationData')) 'EufemioV6-Pilot'
$bin=Join-Path $root 'bin'
$exe=Join-Path $bin 'RunnerPilotService.exe'
$win= [Environment]::GetFolderPath('Windows')
$sc=Join-Path $win 'System32\sc.exe'
$acl=Join-Path $win 'System32\icacls.exe'
$framework=Join-Path $win 'Microsoft.NET\Framework64\v4.0.30319'
$csc=Join-Path $framework 'csc.exe'
$key='HKLM:\SYSTEM\CurrentControlSet\Services\'+$name
function Invoke-Native([string]$Tool, [string[]]$Arguments) {
  $info=[Diagnostics.ProcessStartInfo]::new($Tool)
  $info.UseShellExecute=$false
  $escaped=foreach($arg in $Arguments){
    '"' + [regex]::Replace($arg, '(\\*)("|$)', {param($m)
      if($m.Groups[2].Value -eq '"') { return ($m.Groups[1].Value + $m.Groups[1].Value + '\"') }
      return ($m.Groups[1].Value + $m.Groups[1].Value)
    }) + '"'
  }
  $info.Arguments=$escaped -join ' '
  $p=[Diagnostics.Process]::Start($info)
  try {
    $p.WaitForExit()
    if($p.ExitCode -ne 0){throw ([IO.Path]::GetFileName($Tool)+' failed: '+$p.ExitCode)}
  } finally {$p.Dispose()}
}
$who=[Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
$elevated=$who.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
if(!$Install){
  [pscustomobject]@{Service=$name;Elevated=$elevated;AlreadyRegistered=(Test-Path -LiteralPath $key);PilotDirectoryExists=(Test-Path -LiteralPath $root);CompilerPresent=(Test-Path -LiteralPath $csc);RequestedMode='Disabled';Changed=$false}
  return
}
if(!$elevated){throw 'Open Windows PowerShell as administrator; no changes made.'}
if((Test-Path -LiteralPath $key) -or (Test-Path -LiteralPath $root)){throw 'Existing pilot files or service require inspection; refusing to overwrite.'}
foreach($tool in @($sc,$acl,$csc)){if(!(Test-Path -LiteralPath $tool -PathType Leaf)){throw 'Required Windows tool missing; no changes made.'}}
if(!$PSCmdlet.ShouldProcess($name,'Compile and register the pilot as disabled; do not start')){return}
$source=@'
using System;
using System.IO;
using System.Diagnostics;
using System.Security.Principal;
using System.ServiceProcess;

public sealed class H24RunnerPilotService : ServiceBase
{
    public const string PilotName = "EufemioV6RunnerPilotSvc";
    private const string PilotIdentity = @"NT SERVICE\EufemioV6RunnerPilotSvc";
    private const string PilotMarker = "H24-WINDOWS-PILOT-ISOLATED-V1";
    private readonly object gate = new object();
    private volatile bool stopping;
    private Process child;

    public H24RunnerPilotService()
    {
        ServiceName = PilotName;
        CanStop = true;
        AutoLog = false;
    }

    public static bool CanEnter(string identity, bool isAdministrator, bool hasFixedClient, string marker)
    {
        return !isAdministrator && hasFixedClient &&
            String.Equals(identity, PilotIdentity, StringComparison.OrdinalIgnoreCase) &&
            String.Equals(marker, PilotMarker, StringComparison.Ordinal);
    }

    public static int Main(string[] args)
    {
        if (args.Length != 0) return 2;
        ServiceBase.Run(new H24RunnerPilotService());
        return 0;
    }

    protected override void OnStart(string[] args)
    {
        if (args.Length != 0) throw new InvalidOperationException("No service arguments accepted.");
        string root = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData), "EufemioV6-Pilot");
        string runtime = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "nodejs", "node.exe");
        string script = Path.Combine(root, "bin", "runner-pilot-main.mjs");
        string markerPath = Path.Combine(root, "bin", "isolated-ready.flag");
        string marker = null;
        if (File.Exists(markerPath))
        {
            var info = new FileInfo(markerPath);
            if (info.Length <= 64 && (info.Attributes & FileAttributes.ReparsePoint) == 0)
                marker = File.ReadAllText(markerPath).TrimEnd('\r', '\n');
        }
        using (WindowsIdentity principal = WindowsIdentity.GetCurrent())
        {
            if (!CanEnter(principal.Name, new WindowsPrincipal(principal).IsInRole(WindowsBuiltInRole.Administrator),
                         File.Exists(runtime) && File.Exists(script) &&
                         (File.GetAttributes(script) & FileAttributes.ReparsePoint) == 0, marker))
                throw new InvalidOperationException("Isolated pilot prerequisites are not installed.");
        }
        lock (gate)
        {
            if (child != null) throw new InvalidOperationException("Pilot process already exists.");
            stopping = false;
            var p = new Process();
            p.StartInfo = new ProcessStartInfo(runtime, "\"" + script + "\"");
            p.StartInfo.WorkingDirectory = root;
            p.StartInfo.UseShellExecute = false;
            p.StartInfo.CreateNoWindow = true;
            p.StartInfo.RedirectStandardInput = true;
            p.StartInfo.EnvironmentVariables.Remove("NODE_OPTIONS");
            p.StartInfo.EnvironmentVariables.Remove("NODE_PATH");
            p.StartInfo.EnvironmentVariables["H24_RUNNER_MODE"] = "isolated-pilot";
            p.EnableRaisingEvents = true;
            p.Exited += delegate { if (!stopping) Environment.Exit(23); };
            try
            {
                if (!p.Start()) throw new InvalidOperationException("Node process did not start.");
                child = p;
            }
            catch { stopping = true; p.Dispose(); throw; }
        }
    }

    protected override void OnStop()
    {
        stopping = true;
        lock (gate)
        {
            var p = child;
            child = null;
            if (p == null) return;
            try
            {
                try { p.StandardInput.Close(); } catch (IOException) { }
                if (!p.WaitForExit(5000))
                {
                    p.Kill();
                    if (!p.WaitForExit(3000))
                        throw new InvalidOperationException("Pilot process did not stop.");
                }
            }
            finally { p.Dispose(); }
        }
    }
}
'@
New-Item -ItemType Directory -Path $root -ErrorAction Stop | Out-Null
if(((Get-Item -LiteralPath $root).Attributes -band [IO.FileAttributes]::ReparsePoint) -ne 0){throw 'Unsafe pilot directory'}
Invoke-Native $acl @($root,'/inheritance:r','/grant:r','*S-1-5-32-544:(OI)(CI)F','*S-1-5-18:(OI)(CI)F')
New-Item -ItemType Directory -Path $bin -ErrorAction Stop | Out-Null
$cs=Join-Path $bin 'RunnerPilotService.cs'
[IO.File]::WriteAllText($cs,$source,[Text.UTF8Encoding]::new($false))
Invoke-Native $csc @('/nologo','/target:exe',"/out:$exe",('/reference:'+(Join-Path $framework 'System.ServiceProcess.dll')),$cs)
if(!(Test-Path -LiteralPath $exe -PathType Leaf)){throw 'Compiler did not produce the service executable.'}
Invoke-Native $sc @('create',$name,'binPath=',('"' + $exe + '"'),'start=','disabled','obj=',('NT SERVICE\'+$name))
$p=Get-ItemProperty -LiteralPath $key
if($p.Start -ne 4 -or $p.ObjectName -ine ('NT SERVICE\'+$name) -or $p.ImagePath.Trim('"') -ine $exe){throw 'Registered service does not match expected disabled pilot. Do not start it.'}
Invoke-Native $sc @('query',$name)
'Installed: disabled and not started. No readiness marker, runtime client, or CORE credential was provisioned.'
