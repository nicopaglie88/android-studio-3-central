export function verifyTerminalAudit(txt){
 if(typeof txt!=='string'||txt.length>550)return false;
 try{
  const x=JSON.parse(txt.trim().replace(/^\x60{3}(?:json)?\s*/i,'').replace(/\s*\x60{3}$/,''));
  return !!x&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).length===3&&
    x.acceptanceUtc==='2026-12-09T04:03:55.468Z'&&x.terminalEventUtc==='2026-12-09T04:04:09.415Z'&&
    x.terminalSource==='provider_event';
 }catch{return false;}
}
