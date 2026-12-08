import { test } from 'node:test';
import assert from 'node:assert/strict';
import { DatabaseSync } from 'node:sqlite';
import {mkdtempSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {schema, claimNext, finish} from './discovery.mjs';

test('same runner discovers late authorized ID; wrong identity and concurrent claim are denied', () => {
  const dir=mkdtempSync(join(tmpdir(),'h24-discovery-'));
  const path=join(dir,'state.db');
  const db=new DatabaseSync(path), other=new DatabaseSync(path);
  try {
    db.exec(schema);
    db.exec("INSERT INTO projects VALUES ('EV',1,'active'),('MG',1,'paused'),('CTRL',1,'manual_only'); INSERT INTO capabilities VALUES ('nicola','EV','diagnose'); INSERT INTO capabilities VALUES ('nicola','MG','diagnose'),('nicola','CTRL','diagnose');");
    const insert=db.prepare("INSERT INTO jobs(project,task,revision,policy_revision,operation,decision,priority) VALUES (?,?,1,?,?,?,?)");
    const runner=()=>claimNext(db,'nicola',100);
    assert.equal(runner(),null);
    insert.run('MG','paused',1,'diagnose','PROSEGUI',1);
    insert.run('CTRL','manual',1,'diagnose','PROSEGUI',1);
    insert.run('EV','wrong-rev',2,'diagnose','PROSEGUI',1);
    insert.run('EV','no-permission',1,'diagnose','CORREGGI',1);
    insert.run('EV','wrong-operation',1,'not-allowed','PROSEGUI',1);
    insert.run('EV','late-01',1,'diagnose','PROSEGUI',2);
    insert.run('EV','late-02',1,'diagnose','PROSEGUI',3);
    assert.equal(claimNext(other,'unknown-runner',100),null);
    const first=runner();
    assert.equal(first.task,'late-01');
    assert.equal(claimNext(other,'nicola',100),null);
    assert.equal(claimNext(other,'nicola',150),null);
    assert.equal(finish(other,'unknown-runner',first),false);
    assert.equal(finish(other,'nicola',{...first,fence:0}),false);
    assert.equal(finish(other,'nicola',first),true);
    assert.equal(finish(other,'nicola',first),false);
    assert.equal(runner().task,'late-02');
    db.exec("UPDATE projects SET mode='paused' WHERE project='EV'");
    assert.equal(runner(),null);
  } finally {other.close(); db.close(); rmSync(dir,{recursive:true,force:true});}
});
