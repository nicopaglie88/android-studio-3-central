// R44 loopback-only transport probe, not the installed or live Windows broker protocol.
// The host fixes the endpoint and keys. No routes, commands or secrets arrive from a job.
function makeLoopbackTestPorts({scope,url,key,signal,now,recipes,waitForAuthorizedPulse,timeoutMs=1500}={}){
 const http=require('node:http'), crypto=require('node:crypto');
 const match=typeof url==='string'?/^http:\/\/127\.0\.0\.1:([1-9]\d{0,4})$/.exec(url):null;
 if(scope!=='TEST'||!match||Number(match[1])>65535||
    !Buffer.isBuffer(key)||key.length!==32||!signal||typeof now!=='function'||
    !recipes||typeof recipes!=='object'||!Number.isInteger(timeoutMs)||timeoutMs<100||timeoutMs>5000)
    throw Error('loopback_test_transport_scope_closed');
 const port=Number(match[1]), k=Buffer.from(key), max=24*1024;
 const sign=b=>crypto.createHmac('sha256',k).update(b).digest();
 let disposed=false;
 const abort=()=>disposed||signal.aborted;
 function request(op,args={}){
  if(abort())return Promise.reject(Error('transport_stopped'));
  const nonce=crypto.randomBytes(16).toString('hex'), body=Buffer.from(JSON.stringify({op,args,nonce}),'utf8');
  if(body.byteLength>max)return Promise.reject(Error('request_bytes_exceeded'));
  return new Promise((resolve,reject)=>{
   let req, timer, settled=false;
   const finish=(error,result)=>{
    if(settled)return;settled=true;clearTimeout(timer);signal.removeEventListener('abort',cancel);
    if(error){if(req&&!req.destroyed)req.destroy();reject(error);}else resolve(result);
   };
   const cancel=()=>finish(Error('transport_stopped'));
   try{
    req=http.request({hostname:'127.0.0.1',port,method:'POST',path:'/r1-test-broker',agent:false,
       headers:{'content-type':'application/json','content-length':body.length,'x-h24-auth':sign(body).toString('hex')}},res=>{
     if(res.statusCode!==200||!/^application\/json(?:\s*;|$)/i.test(res.headers['content-type']??'')){
      res.destroy();finish(Error('response_contract_mismatch'));return;
     }
     let size=0;const chunks=[];
     res.on('data',chunk=>{
      size+=chunk.length;
      if(size>max){res.destroy();finish(Error('response_bytes_exceeded'));return;}
      chunks.push(chunk);
     });
     res.on('error',()=>finish(Error('response_uncertain')));
     res.on('aborted',()=>finish(Error('response_uncertain')));
     res.on('end',()=>{
      if(settled)return;
      try{
       const bytes=Buffer.concat(chunks,size), tag=res.headers['x-h24-auth'];
       if(typeof tag!=='string'||!/^[a-f0-9]{64}$/.test(tag)||!crypto.timingSafeEqual(Buffer.from(tag,'hex'),sign(bytes)))
        throw Error('response_authentication_failed');
       const data=JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(bytes));
       if(data?.nonce!==nonce||data.op!==op||Object.keys(data).length!==3||
          data.result===null||typeof data.result!=='object'||Array.isArray(data.result))
         throw Error('response_correlation_failed');
       finish(null,data.result);
      }catch(e){finish(e);}
     });
    });
    timer=setTimeout(()=>finish(Error('response_uncertain')),timeoutMs);
    req.on('error',()=>finish(Error('response_uncertain')));
    signal.addEventListener('abort',cancel,{once:true});
    if(abort()){cancel();return;}
    req.end(body);
   }catch(e){finish(e);}
  });
 }
 return Object.freeze({now,abort,reconcile:()=>request('reconcile'),receive:()=>request('receive'),
  currentAuthorization:lease=>request('authorize',{lease}),enter:lease=>request('enter',{lease}),
  execute:lease=>{if(abort()||!Object.hasOwn(recipes,lease?.recipe)||typeof recipes[lease.recipe]!=='function')throw Error('recipe_not_allowlisted');return recipes[lease.recipe](lease);},
  close:(lease,proof)=>request('close',{lease,proof}),
  wait:state=>!abort()&&typeof waitForAuthorizedPulse==='function'?waitForAuthorizedPulse(state,signal):Promise.resolve(false),
  dispose(){disposed=true;k.fill(0);}
 });
}

module.exports={makeLoopbackTestPorts};
