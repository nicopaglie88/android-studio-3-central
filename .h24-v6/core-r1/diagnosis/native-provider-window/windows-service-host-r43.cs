// Candidate only. This file neither installs a Windows service nor provisions a broker.
public sealed class H24WindowsServiceHostR43 : System.ServiceProcess.ServiceBase
{
 private readonly string runtimeRoot, packageRoot, runtimeHash, supervisorHash;
 private readonly object gate=new object();
 private readonly System.Threading.ManualResetEvent finished=new System.Threading.ManualResetEvent(true);
 private volatile bool stopping;
 private H24PinnedChild active;
 public H24WindowsServiceHostR43(string runtimeRoot,string packageRoot,string runtimeHash,string supervisorHash)
 {
  if(!System.Text.RegularExpressions.Regex.IsMatch(runtimeHash??"","\\A[0-9a-fA-F]{64}\\z")||
     !System.Text.RegularExpressions.Regex.IsMatch(supervisorHash??"","\\A[0-9a-fA-F]{64}\\z"))
    throw new System.InvalidOperationException("package_manifest_hash_malformed");
  this.runtimeRoot=runtimeRoot;
  this.packageRoot=packageRoot;
  this.runtimeHash=runtimeHash;
  this.supervisorHash=supervisorHash;
  ServiceName="EufemioH24R43Candidate";
  CanStop=true;CanShutdown=true;AutoLog=false;
 }
 protected override void OnStart(string[] args)
 {
  if(args!=null&&args.Length!=0)throw new System.InvalidOperationException("service_start_arguments_not_allowed");
  lock(gate)
  {
   if(!finished.WaitOne(0))throw new System.InvalidOperationException("service_child_already_owned");
   stopping=false;finished.Reset();
   var t=new System.Threading.Thread(Pump);t.IsBackground=true;t.Name="H24PinnedSupervisor";t.Start();
  }
 }
 private void Pump()
 {
  bool failed=false;
  try {
   H24PinnedChild c;
   lock(gate){
    if(stopping)return;
    c=H24PinnedChild.Open(runtimeRoot,System.IO.Path.Combine(runtimeRoot,"node.exe"),runtimeHash,
     packageRoot,System.IO.Path.Combine(packageRoot,"supervisor.cjs"),supervisorHash);
    active=c;
    c.Child.OutputDataReceived+=(sender,args)=>{};
    c.Child.BeginOutputReadLine();
   }
   c.Child.WaitForExit(); // service lifetime is tied to child, not a 45-second one-shot.
   failed=c.Child.ExitCode!=0;
  }catch{failed=true;}
  finally{
   lock(gate){
    if(active!=null){try{active.Dispose();}catch{failed=true;}active=null;}
    finished.Set();
   }
  }
  if(stopping)return;
  // No internal respawn timer or job replay. An explicitly configured, authorized SCM
  // recovery policy may restart the host; the broker must first reconcile durable work.
  if(failed)System.Environment.Exit(73);
  else System.Threading.ThreadPool.QueueUserWorkItem(delegate(object ignored){ Stop(); });
 }
 protected override void OnStop()
 {
  stopping=true;
  lock(gate){
   if(active!=null)active.Stop(7000);
  }
  if(!finished.WaitOne(10000))throw new System.InvalidOperationException("service_stop_not_verified");
 }
 protected override void OnShutdown(){OnStop();}
 public static int Main(string[] args)
 {
  // Native SCM only. Running the candidate binary in an interactive session does nothing.
  if(System.Environment.UserInteractive||args==null||args.Length!=3||args[0]!="--scm")return 64;
  var runtime=System.IO.Path.Combine(System.Environment.GetFolderPath(System.Environment.SpecialFolder.ProgramFiles),"nodejs");
  var package=System.IO.Path.Combine(System.Environment.GetFolderPath(System.Environment.SpecialFolder.CommonApplicationData),"EufemioH24R1","locked-deploy");
  using(var service=new H24WindowsServiceHostR43(runtime,package,args[1],args[2]))
   System.ServiceProcess.ServiceBase.Run(service);
  return 0;
 }
}
