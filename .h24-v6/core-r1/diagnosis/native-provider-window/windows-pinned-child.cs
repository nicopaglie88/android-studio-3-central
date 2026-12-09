using System;
using System.IO;
using System.Diagnostics;
using System.Collections;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;

public sealed class H24PinnedChild : IDisposable
{
 public readonly Process Child;
 private readonly FileStream runtimePin, scriptPin;
 private H24PinnedChild(Process child, FileStream runtime, FileStream script) { Child=child;runtimePin=runtime;scriptPin=script; }
 private static string ExactChild(string root, string file, string leaf)
 {
  if(String.IsNullOrEmpty(root)||String.IsNullOrEmpty(file))throw new InvalidOperationException("missing_path");
  var fullRoot=Path.GetFullPath(root).TrimEnd(Path.DirectorySeparatorChar);
  var fullPath=Path.GetFullPath(file);
  if(!Path.IsPathRooted(file)||fullRoot.StartsWith(@"\\",StringComparison.Ordinal)||
     fullPath.IndexOf(':',2)>=0||!fullPath.StartsWith(fullRoot+Path.DirectorySeparatorChar,StringComparison.OrdinalIgnoreCase)||
     !String.Equals(Path.GetFileName(fullPath),leaf,StringComparison.OrdinalIgnoreCase))throw new InvalidOperationException("outside_pinned_path");
  string current=fullPath;bool rootSeen=false;
  while(current!=null)
  {
   if((File.GetAttributes(current)&FileAttributes.ReparsePoint)!=0)throw new InvalidOperationException("path_link_refused");
   if(String.Equals(current,fullRoot,StringComparison.OrdinalIgnoreCase))rootSeen=true;
   current=Path.GetDirectoryName(current);
  }
  if(!rootSeen)throw new InvalidOperationException("root_not_reached");
  return fullPath;
 }
 private static FileStream OpenPin(string file,string expected)
 {
  if(expected==null||!Regex.IsMatch(expected,"\\A[0-9a-fA-F]{64}\\z"))throw new InvalidOperationException("bad_hash_format");
  var pin=new FileStream(file,FileMode.Open,FileAccess.Read,FileShare.Read);
  try
  {
   string hash;
   using(var sha=SHA256.Create())hash=BitConverter.ToString(sha.ComputeHash(pin)).Replace("-","");
   if(!String.Equals(hash,expected,StringComparison.OrdinalIgnoreCase))throw new InvalidOperationException("hash_mismatch");
   return pin;
  }
  catch{pin.Dispose();throw;}
 }
 public static H24PinnedChild Open(string runtimeRoot,string runtime,string runtimeHash,string packageRoot,string script,string scriptHash)
 {
  var exe=ExactChild(runtimeRoot,runtime,"node.exe");
  var source=ExactChild(packageRoot,script,"supervisor.cjs");
  FileStream a=null,b=null; Process child=null;
  try {
   a=OpenPin(exe,runtimeHash);
   b=OpenPin(source,scriptHash);
   var p=new ProcessStartInfo(exe,"\""+source+"\"");
   p.WorkingDirectory=Path.GetFullPath(packageRoot);
   p.UseShellExecute=false;p.CreateNoWindow=true;
   p.RedirectStandardInput=true;p.RedirectStandardOutput=true;p.RedirectStandardError=true;
   // No HOST flags, untrusted Node options, API keys or personal environment inherited.
   p.EnvironmentVariables.Clear();
   foreach(string key in new string[]{"SystemRoot","WINDIR","SystemDrive","TEMP","TMP"})
   {
    var value=Environment.GetEnvironmentVariable(key);
    if(!String.IsNullOrWhiteSpace(value))p.EnvironmentVariables[key]=value;
   }
   child=new Process();child.StartInfo=p;
   child.ErrorDataReceived+=(sender,args)=>{};
   if(!child.Start())throw new InvalidOperationException("child_start_failed");
   child.BeginErrorReadLine();
   return new H24PinnedChild(child,a,b);
  }catch{
   if(child!=null){try{if(!child.HasExited)child.Kill();}catch{}child.Dispose();}
   if(b!=null)b.Dispose();if(a!=null)a.Dispose();throw;
  }
 }
 public bool Stop(int milliseconds)
 {
  if(milliseconds<1||milliseconds>12000)throw new ArgumentOutOfRangeException("milliseconds");
  if(Child.HasExited)return true;
  try{Child.StandardInput.WriteLine("H24_STOP");Child.StandardInput.Flush();}catch(IOException){}
  if(Child.WaitForExit(milliseconds))return true;
  try{Child.Kill();}catch(InvalidOperationException){}
  if(!Child.WaitForExit(2000))throw new InvalidOperationException("owned_child_did_not_stop");
  return false;
 }
 public void Dispose()
 {
  try{if(!Child.HasExited)Stop(3000);}
  finally{Child.Dispose();scriptPin.Dispose();runtimePin.Dispose();}
 }
}
public static class H24HostProbe
{
 public static string Check(string node,string nHash,string path,string cHash)
 {
  var runtimeRoot=Path.GetDirectoryName(node);
  var script=Path.Combine(path,"supervisor.cjs");
  using(var h=H24PinnedChild.Open(runtimeRoot,node,nHash,path,script,cHash))
  {
   var l=h.Child.StandardOutput.ReadLineAsync();
   if(!l.Wait(7000)||l.Result!="READY")throw new InvalidOperationException("child_not_ready");
   bool locked=false;
   try{using(var f=new FileStream(script,FileMode.Open,FileAccess.Write,FileShare.ReadWrite)){}}
   catch(IOException){locked=true;}
   if(!locked)throw new InvalidOperationException("script_not_pinned");
   if(!h.Stop(4500)||h.Child.ExitCode!=0)throw new InvalidOperationException("cooperative_stop_not_verified");
  }
  bool hash=false, escaped=false;
  try{using(var i=H24PinnedChild.Open(runtimeRoot,node,nHash,path,script,new string('0',64))){}}
  catch(InvalidOperationException e){hash=e.Message=="hash_mismatch";}
  try{using(var i=H24PinnedChild.Open(runtimeRoot,node,nHash,path,Path.Combine(path,"..","supervisor.cjs"),cHash)){}}
  catch(InvalidOperationException e){escaped=e.Message=="outside_pinned_path";}
  if(!hash||!escaped)throw new InvalidOperationException("guards_not_verified");
  return "ready,locked,cooperative,hash-rejected,path-rejected";
 }
}
