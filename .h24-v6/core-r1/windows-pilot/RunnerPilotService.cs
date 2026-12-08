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
