import {DatabaseSync} from 'node:sqlite';
import {isAbsolute} from 'node:path';
// Open only a service-owned, non-shared directory provisioned by the caller.
// This journal is recovery state, not the CORE's queue or proof of acceptance.
export function openJournal(path) {
  if(typeof path!=='string'||!isAbsolute(path))throw Error('Use an absolute, service-owned journal path');
  const db=new DatabaseSync(path);
  try{
    db.exec("PRAGMA busy_timeout=2000; PRAGMA synchronous=FULL; " +
      "CREATE TABLE IF NOT EXISTS runner_state(id INTEGER PRIMARY KEY CHECK(id=1),phase TEXT NOT NULL CHECK(phase IN ('claimed','prepared')),claim_json TEXT NOT NULL,digest TEXT,CHECK((phase='prepared')=(digest IS NOT NULL)));");
    const find=db.prepare('SELECT phase,claim_json,digest FROM runner_state WHERE id=1');
    const insert=db.prepare("INSERT INTO runner_state VALUES(1,'claimed',?,NULL) ON CONFLICT DO NOTHING");
    const prepare=db.prepare("UPDATE runner_state SET phase='prepared',digest=? WHERE id=1 AND phase='claimed' AND claim_json=?");
    const clear=db.prepare('DELETE FROM runner_state WHERE id=1');
    const valid=s=>typeof s==='string'&&/^[A-Za-z0-9._:/-]{1,180}$/.test(s);
    function serialize(c){
      if(!c||![c.project,c.task,c.operation].every(valid)||![c.revision,c.fence].every(x=>Number.isSafeInteger(x)&&x>0))throw Error('Invalid claim');
      return JSON.stringify({project:c.project,task:c.task,revision:c.revision,fence:c.fence,operation:c.operation});
    }
    return {
      read(){const r=find.get();if(!r)return null;const claim=JSON.parse(r.claim_json);serialize(claim);return r.phase==='prepared'?{phase:r.phase,claim,digest:r.digest}:{phase:r.phase,claim};},
      write(record){
        const encoded=serialize(record.claim);
        if(record.phase==='claimed' && record.digest===undefined){
          if(insert.run(encoded).changes===1)return;
        }else if(record.phase==='prepared'&&typeof record.digest==='string'&&/^[0-9a-f]{64}$/.test(record.digest)){
          if(prepare.run(record.digest,encoded).changes===1)return;
        }
        throw Error('Journal transition refused');
      },
      clear(){clear.run();},close(){db.close();},
    };
  }catch(e){db.close();throw e;}
}
