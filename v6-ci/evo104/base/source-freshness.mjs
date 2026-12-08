const stamp=x=>typeof x==='string' && /(Z|[+-]\d{2}:\d{2})$/i.test(x) ? Date.parse(x) : NaN;
export function status({source,metric,records=[],attempt={},now,zone='Europe/Rome',policy={}}){
 const out={source,metric,state:'unknown',reason:'non verificato',lastMeasurement:null,attemptAt:attempt.at??null,lastSuccessfulReadAt:attempt.lastSuccessfulReadAt??null,lastImportAt:attempt.lastImportAt??null};
 const state=(kind,reason)=>({...out,state:kind,reason});
 if(!source||!metric||!Number.isFinite(stamp(now)))return state('unknown','identità o orologio non verificati');
 const date=t=>new Intl.DateTimeFormat('sv-SE',{timeZone:zone,year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date(t));
 const time=stamp(now), known=new Map();
 let invalid=false;
 for(const x of records.filter(x=>x.source===source&&x.metric===metric)){
  const ts=stamp(x.measuredAt);
  if(!x.id||!Number.isFinite(ts)||ts>time){invalid=true;continue;}
  const old=known.get(x.id);
  if(old&&(old.measuredAt!==x.measuredAt||!Object.is(old.value,x.value))){invalid=true;continue;}
  if(x.persisted!==true)continue;
  known.set(x.id,x);
 }
 const top=[...known.values()].sort((a,b)=>stamp(b.measuredAt)-stamp(a.measuredAt))[0];
 if(top)out.lastMeasurement=top.measuredAt;
 if(attempt.outcome==='permission')return state('permission','permesso mancante');
 if(attempt.outcome==='error')return state('error','lettura non riuscita');
 if(attempt.outcome!=='success')return state('unknown','fonte non verificata in questo controllo');
 if(invalid)return state('unknown','dato futuro, ambiguo o duplicato in conflitto');
 if(!top)return state('unconfirmed','nessuna misurazione persistita per fonte e metrica');
 if(policy.cadence==='daily')return date(stamp(top.measuredAt))===date(time)?state('fresh','misurazione odierna verificata'):state('stale','ultima misurazione di un altro giorno');
 if(policy.cadence==='window'&&Number.isFinite(policy.maxAgeMs)&&policy.maxAgeMs>0)return time-stamp(top.measuredAt)<=policy.maxAgeMs?state('fresh','nella finestra configurata'):state('stale','misurazione fuori finestra');
 return state('available','dato disponibile; frequenza non giornaliera o non definita');
}

// Frontend gates: use measurement time, not fetch/receipt/update time.
export const evidenceTime=(value,now=Date.now())=>{
 const t=stamp(value);
 return typeof value==='string' && /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$/i.test(value)&&Number.isFinite(t)&&t<=now?new Date(t).toISOString():null;
};
const rome=t=>new Intl.DateTimeFormat('sv-SE',{timeZone:'Europe/Rome',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date(t));
export const measurementDay=(value,now=Date.now())=>{const t=evidenceTime(value,now);return t?rome(t):null;};
const isFitbit=source=>typeof source==='string'&&/^Health Connect - [a-z0-9_]+ \| fonti: com\.fitbit\.fitbitmobile$/i.test(source);
export function fitbitTodayCount(rows,now=Date.now()){
 const metrics=new Set();
 for(const x of rows)if(x.source==='health_connect'&&isFitbit(x.source_reference)&&x.parameter_id&&measurementDay(x.measured_at,now)===rome(now))metrics.add(x.parameter_id);
 return metrics.size;
}
export function todayZepp(rows,biaIds,weightId,now=Date.now()){
 const isToday=x=>measurementDay(x.measured_at,now)===rome(now);
 const bia=rows.some(x=>x.source==='zepp_scale'&&biaIds.has(x.parameter_id)&&isToday(x));
 const weight=rows.find(x=>weightId!=null&&x.parameter_id===weightId&&isToday(x)&&(x.source==='zepp_scale'||(x.source==='health_connect'&&/^Health Connect - weight_kg \| fonti: com\.huami\.watch\.hmwatchmanager$/i.test(x.source_reference||''))));
 return {bia,weight:weight??null};
}
export function foregroundRefresh(run,{now=Date.now,minMs=300000}={}){
 let pending=null,lastStart=-Infinity;
 return ({quiet=false}={})=>{
  if(pending)return pending;
  if(now()-lastStart<minMs)return Promise.resolve({throttled:true});
  lastStart=now();
  pending=Promise.resolve().then(()=>run({quiet})).finally(()=>{pending=null;});
  return pending;
 };
}
export function preserveNewerMeasurement(previous,incoming,now=Date.now()){
 const p=evidenceTime(previous,now),n=evidenceTime(incoming,now);
 return !!p&&(!n||p>n);
}
