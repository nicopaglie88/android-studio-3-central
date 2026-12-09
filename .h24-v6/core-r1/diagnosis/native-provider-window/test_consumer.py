import pathlib, sqlite3, unittest
D=pathlib.Path(__file__).parent
class Consumer(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:')
  self.db.executescript('''
  CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY,mode TEXT,policy_revision INT);
  CREATE TABLE h24_v6_project_gate(project_id TEXT PRIMARY KEY,mode TEXT);
  CREATE TABLE h24_v6_runtime(id INT PRIMARY KEY,armed INT,zero_spend INT,budget_valid_until INT);
  CREATE TABLE h24_step_dispatch_v1(project_id TEXT,step_id TEXT,plan_revision INT,request_key TEXT,decision_id INT,policy_revision INT,origin TEXT,cause_ref TEXT,claim_ref TEXT UNIQUE,state TEXT, UNIQUE(project_id,step_id,plan_revision));
  CREATE TABLE h24_v6_codex_outbox_candidate(claim_ref TEXT PRIMARY KEY,project_id TEXT,policy_revision INT,state TEXT,updated_at INT);
  CREATE TABLE h24_ready_queue_v1(project_id TEXT,step_id TEXT,plan_revision INT,policy_revision INT,source_ref TEXT,queue_status TEXT);
  CREATE TABLE h24_handoff_request(project_id TEXT,task TEXT,revision INT,source_ref TEXT,decision_id INT,request_key TEXT UNIQUE,status TEXT,outcome TEXT,conflict INT);
  INSERT INTO h24_project_policy VALUES('P','active',2);
  INSERT INTO h24_v6_project_gate VALUES('P','isolated');
  INSERT INTO h24_v6_runtime VALUES(1,1,1,unixepoch()+500);
  INSERT INTO h24_v6_codex_outbox_candidate VALUES('C1','P',2,'pending',0);
  INSERT INTO h24_ready_queue_v1 VALUES('P','T2',1,2,'repo#1','CANDIDATE_PRECHECK');
  INSERT INTO h24_handoff_request VALUES('P','T2',1,'repo#1',1,'P/T2/1','decided','PROSEGUI',0);
  ''')
  self.db.executescript((D/'consumer-candidate.sql').read_text())
  self.sql=(D/'consume.mjs').read_text().split('const consumeSql=`',1)[1].split('`;',1)[0]
 def take(self,claim='C2',ttl=60):
  deadline=self.db.execute('SELECT unixepoch()+?',(ttl,)).fetchone()[0]
  return self.db.execute(self.sql,(claim,'T2',1,1,'C1','P',2,deadline)).fetchall()
 def outbox(self):return self.db.execute('SELECT state FROM h24_v6_codex_outbox_candidate').fetchone()[0]
 def test_take_ack_once(self):
  self.assertEqual(self.take(),[('C2',)]);self.assertEqual(self.outbox(),'acked');self.assertEqual(self.take('OTHER'),[])
 def test_expiry_holds(self):
  self.assertEqual(self.take(ttl=-5),[]);self.assertEqual(self.outbox(),'pending')
 def test_pause_between_commit_and_consume(self):
  self.db.execute("UPDATE h24_project_policy SET mode='paused',policy_revision=3");self.assertEqual(self.take(),[]);self.assertEqual(self.outbox(),'pending')
 def test_missing_current_decision(self):
  self.db.execute("UPDATE h24_handoff_request SET outcome='SOSPENDI'");self.assertEqual(self.take(),[])
 def test_claim_collision_keeps_outbox_unacked(self):
  self.db.execute("INSERT INTO h24_step_dispatch_v1 VALUES('OTHER','X',1,'OTHER/X/1',99,1,'manual','previous','C2','completed')")
  with self.assertRaises(sqlite3.IntegrityError): self.take()
  self.assertEqual(self.outbox(),'pending')
if __name__=='__main__': unittest.main()
