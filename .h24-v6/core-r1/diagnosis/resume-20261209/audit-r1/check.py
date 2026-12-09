import sqlite3,json,pathlib
p=pathlib.Path('.')
def check():
 db=sqlite3.connect(':memory:'); db.row_factory=sqlite3.Row
 defs=json.loads((p/'prod-schema.fixture.json').read_text())
 for x in sorted(defs,key=lambda x:x['name']=='h24_handoff_audit_v1'):
    db.executescript(x['sql'])
 db.executescript((p/'h24-audit-r1.sql').read_text())
 for name in ('EV','MG','W'):
    db.execute('INSERT INTO h24_project_policy(project_id,mode,policy_revision,changed_at) VALUES (?,?,?,0)',(name,'active',1))
 for project,task,rev,decision,key,s in [('EV','e',1,10,'ev1','decided'),('EV','e',2,11,'ev2','decided'),('MG','m',1,20,'mg','decided'),('W','w',1,30,'w','decided')]:
    source='src'+project
    db.execute('INSERT OR IGNORE INTO h24_handoff_route(source_ref,project_id,backend,min_comment_id,cursor_at,cursor_id) VALUES (?,?,\'cloudflare\',0,\'2026-12-09\',0)',(source,project))
    db.execute('INSERT INTO h24_handoff_request(request_key,source_ref,project_id,task,revision,comment_id,updated_at,digest,status,claim_ref,decision_id) VALUES (?,?,?,?,?,?,\'2026-12-09\',\'digest\',?,?,?)',(key,source,project,task,rev,decision+100,s,'h-'+key,decision))
 def step(project,step,key,decision,origin,state,policy=1):
    db.execute("""INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state,started_at,finished_at,exec_ref,proof_ref,reason) VALUES (?,?,1,?,?,?,?,?,?,?,?,?,?,?,?)""",
      (project,step,key,decision,policy,origin,'cause','claim-'+step,state,None if state=='reserved' else 1,2 if state=='completed' else None,None if state=='reserved' else 'provider-'+step,'proof-'+step if state=='completed' else None,'unclear' if state=='uncertain' else None))
 def row(k):return dict(db.execute('SELECT * FROM h24_handoff_audit_with_r1_v1 WHERE request_key=?',(k,)).fetchone())
 assert row('ev1')['legacy_dispatch_evidence']=='NO_REGISTERED_DISPATCH' and row('ev1')['r1_completed']==0
 step('EV','old','ev1',10,'manual','completed'); step('EV','one','ev2',11,'scheduled','completed')
 step('EV','two','ev2',11,'native_callback','completed');step('EV','reserve','ev2',11,'manual','reserved')
 step('MG','wrong','mg',999,'native_callback','completed');step('MG','waiting','mg',20,'scheduled','uncertain')
 step('W','late','w',30,'manual','completed')
 assert row('ev1')['audit_state']=='SUPERSEDED' and row('ev1')['r1_manual_completed']==1 and row('ev1')['r1_current_request']==0
 assert row('ev2')['legacy_dispatch_evidence']=='NO_REGISTERED_DISPATCH' and row('ev2')['r1_completed']==2
 assert row('ev2')['r1_scheduled_completed']==1 and row('ev2')['r1_callback_completed']==1 and row('ev2')['r1_reserved']==1
 assert row('mg')['r1_unmatched_rows']==1 and row('mg')['r1_uncertain']==1 and row('mg')['r1_completed']==0
 db.execute("UPDATE h24_project_policy SET mode='paused',policy_revision=2 WHERE project_id='W'")
 assert row('w')['r1_manual_completed']==1 and row('w')['r1_other_policy_rows']==1 and row('w')['r1_current_request']==0
 assert db.execute('SELECT COUNT(*) FROM h24_handoff_audit_with_r1_v1').fetchone()[0]==4
 assert db.execute('SELECT COUNT(*) FROM h24_step_dispatch_v1').fetchone()[0]==7
 print('PASS: empty, legacy distinction, history, three origins, reserved, uncertain, foreign decision, policy change, no duplicate rows/writes')
check()
