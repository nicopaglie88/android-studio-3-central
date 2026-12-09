// Private parent/child pipe only: no routes, credentials, paths or shell instructions.
function createStopChannel(input=process.stdin){
 const controller=new AbortController(), max=16;
 let buffer='',drop=false,disposed=false;
 const cancel=reason=>{if(!controller.signal.aborted)controller.abort(reason);};
 const end=()=>cancel('service_pipe_closed');
 const fault=()=>cancel('service_pipe_error');
 function data(chunk){
  if(controller.signal.aborted||disposed)return;
  for(const byte of (Buffer.isBuffer(chunk)?chunk:Buffer.from(chunk))){
   if(byte===10){
    if(!drop&&(buffer==='H24_STOP'||buffer==='H24_STOP\r'))cancel('service_stop');
    buffer='';drop=false;
    if(controller.signal.aborted)return;
   }else if(!drop){
    if(byte>127||buffer.length>=max){drop=true;buffer='';}
    else buffer+=String.fromCharCode(byte);
   }
  }
 }
 input.on('data',data);input.once('end',end);input.once('error',fault);
 if(input.readableEnded||input.destroyed)end();
 return {signal:controller.signal,dispose(){
  if(disposed)return;disposed=true;
  input.off('data',data);input.off('end',end);input.off('error',fault);
  if(input===process.stdin)input.destroy(); // this child exclusively owns its inherited control pipe
 }};
}
module.exports={createStopChannel};
