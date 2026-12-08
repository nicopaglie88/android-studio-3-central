import assert from 'node:assert/strict';
import {readFileSync as file} from 'node:fs';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import vm from 'node:vm';
const local=n=>file(new URL(n,import.meta.url));
const sha=b=>createHash('sha256').update(b).digest('hex');
const source=JSON.parse(local('source.json')), slice=local('app104.slice.txt');
assert.equal(sha(slice),source.slice_sha256);
if(process.argv[2]){
 const archive=process.argv[2];assert.equal(sha(file(archive)),source.archive_sha256);
 const js=execFileSync('unzip',['-p',archive,source.path],{maxBuffer:2e6});
 assert.equal(sha(js),source.file_sha256);
 const lines=js.toString().match(/[^\n]*\n|[^\n]+$/g);
 assert.deepEqual(source.ranges.map(([a,b])=>lines.slice(a-1,b).join('')).join(''),slice.toString());
}
const [refresh,health,zepp]=(()=>{const l=slice.toString().split(/(?<=\n)/);let i=0;return source.ranges.map(([a,b])=>{const out=l.slice(i,i+b-a+1).join('');i+=b-a+1;return out})})();
const msg=[], healthCards=[], imported={inserted:0,updated:0,unchanged:0,skipped:0};
const els=new Map();let nextResp, zeppImport=0, callbacks=0;
const noop=()=>{};
const env={localDate:()=>'',load:async()=>({newRows:0}),toast:(...a)=>msg.push(a),status:noop,window:{EvoluzioneHealth:{}},params:[],vals:[],
 evidenceTime:Date.parse,fitbitTodayCount:()=>0,lastHealthSyncAt:0,hcPill:noop,hcMessage:noop,hcCall:async()=>nextResp,
 hcImportRecords:async()=>({...imported}),setSyncCardState:(...a)=>healthCards.push(a),console:{error:noop},
 zeppRenderStatus:noop,zeppEvidence:()=>({bia:false,weight:null}),zeppLatestRecordDate:()=>null,
 sb:{functions:{invoke:async()=>({data:{ok:true,upserted:zeppImport}})}},zeppCheckInProgress:false,zeppLastSyncOk:false,zeppLastSyncAt:null,
 $:id=>{if(!els.has(id))els.set(id,{addEventListener:(_event,fn)=>{if(id==='refreshBtn')env.click=fn;callbacks++},style:{},classList:{add:noop,remove:noop}});return els.get(id)}
};
const ctx=vm.createContext(env,{codeGeneration:{strings:false,wasm:false}});
vm.runInContext(refresh+'\n'+health+'\n'+zepp,ctx);
assert.ok(callbacks>=1);
await env.click();assert.equal(msg.at(-1)?.[0],'Dati aggiornati.');
const reproduced=[{id:'GENERIC_FALSE_SUCCESS',expected:'non dichiarare aggiornati dati senza nuove misure verificate',observed:'il click refresh mostra Dati aggiornati con zero misure dopo load riuscito',scope:'PWA app.js, refreshBtn'}];
nextResp={ok:true,records:[]};await env.runHealthSync();
assert.match(msg.at(-1)[0],/Nessun dato scaricato/);
assert.equal(healthCards.at(-1)[1],'stale');
nextResp={ok:false,needsPermissions:true};
await assert.rejects(env.runHealthSync(),/Permessi Health Connect mancanti/);
await env.runZeppRefresh();assert.match(msg.at(-1)[0],/Nessun dato scaricato da Zepp/);
zeppImport=1;await env.runZeppRefresh();
assert.match(msg.at(-1)[0],/1 valori importati/);
const report={schema:'ev104-sync-diagnostic/v1',source,scope:process.argv[2]?'exact-archive-and-extract':'pinned-exact-source-slice',correlation:process.env.CORRELATION??null,run_id:process.env.GITHUB_RUN_ID??null,commit:process.env.GITHUB_SHA??null,
 reproduced,controls:['Health Connect senza record: Fitbit non verificato','Negazione permessi: errore esplicito','Zepp con zero import e nessuna misura odierna: nessun dato','Zepp con import sintetico: conteggio'],
 hypotheses:['WebView potrebbe caricare risorse remote diverse dalla copia archiviata','Fitbit potrebbe non esportare un record odierno con provenienza Fitbit univoca','Zepp Cloud potrebbe rispondere senza nuovi campioni, oppure con lettura permessa ma nessuna misura'],
 needs_device:['Confrontare asset/versione effettivamente caricati nella WebView i cui hash sono approvati','Controllare permessi e provenienza/ora del dato Fitbit in Health Connect, senza acquisire valori personali nel report','Confrontare timestamp pesata Zepp, esito bridge e indicatore, senza invocare API reali da questo job'],
 excludes:['Nessun dato reale, installazione, nuova APK, diagnosi definitiva del backend o correzione app']};
console.log(JSON.stringify(report,null,2));
