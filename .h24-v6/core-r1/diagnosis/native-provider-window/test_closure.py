import pathlib, sqlite3, unittest

DIR=pathlib.Path(__file__).parent
class Closure(unittest.TestCase):
 def setUp(self):
  self.d=sqlite3.connect(':memory:')
  self.d.executescript('''
  PRAGMA foreign_keys=ON;
  CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY,mode TEXT,policy_revision INT);
  CREATE TABLE h24_v6_project_gate(project_id TEXT PRIMARY KEY,mode TEXT);
  CREATE TABLE h24_step_dispatch_v1(claim_ref TEXT PRIMARY KEY,project_id TEXT,step_id TEXT,plan_revision INT,policy_revision INT,state TEXT,started_at INT,finished_at INT,exec_ref TEXT UNIQUE,proof_ref TEXT,reason TEXT);
  CREATE TABLE h24_ready_step_v1(project_id TEXT,step_id TEXT,plan_revision INT,policy_revision INT,state TEXT,proof_ref TEXT,reason TEXT,updated_at INT, PRIMARY KEY(project_id,step_id,plan_revision));
  INSERT INTO h24_ready_step_v1 VALUES('P','T',7,9,'candidate',NULL,NULL,0);
  INSERT INTO h24_project_policy VALUES('P','active',9);
  INSERT INTO h24_v6_project_gate VALUES('P','isolated');
  INSERT INTO h24_step_dispatch_v1 VALUES('C','P','T',7,9,'uncertain',NULL,NULL,NULL,NULL,'guard');
  ''')
  self.d.executescript((DIR/'closure-candidate.sql').read_text())
  self.d.execute('INSERT INTO h24_v6_codex_receipt_candidate VALUES(?,?,?,?,?,?)',('C','a'*32,'task_'+'b'*32,'c'*40,10,11))
 def finish(self,body=None):
  return self.d.execute('INSERT INTO h24_v6_codex_proof_candidate VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(claim_ref) DO NOTHING RETURNING claim_ref',body or ('C','a'*32,'task_'+'b'*32,'c'*40,'d'*64,'verified-artifact',12,13)).fetchall()
 def outbox(self): return self.d.execute('SELECT claim_ref FROM h24_v6_codex_outbox_candidate').fetchall()
 def state(self): return self.d.execute("SELECT state FROM h24_step_dispatch_v1 WHERE claim_ref='C'").fetchone()[0]
 def test_single_successor(self):
  self.assertEqual(self.finish(),[('C',)]);self.assertEqual(self.state(),'completed');self.assertEqual(self.outbox(),[('C',)]);self.assertEqual(self.finish(),[]);self.assertEqual(self.outbox(),[('C',)])
 def test_exact_ready_prerequisite_moves_to_verified(self):
  self.finish()
  self.assertEqual(self.d.execute('SELECT state,proof_ref FROM h24_ready_step_v1').fetchone(),('verified','verified-artifact'))
 def test_no_close_if_ready_source_drifted(self):
  self.d.execute("UPDATE h24_ready_step_v1 SET policy_revision=10")
  with self.assertRaises(sqlite3.IntegrityError): self.finish()
  self.assertEqual(self.state(),'uncertain');self.assertEqual(self.outbox(),[])
 def test_pause_keeps_proof_no_successor(self):
  self.d.execute("UPDATE h24_project_policy SET mode='paused',policy_revision=10");self.finish();self.assertEqual(self.state(),'completed');self.assertEqual(self.outbox(),[])
 def test_manual_policy_forbids_successor(self):
  self.d.execute("UPDATE h24_v6_project_gate SET mode='manual_only'");self.finish();self.assertEqual(self.state(),'completed');self.assertEqual(self.outbox(),[])
 def test_bad_native_id_rolls_back(self):
  with self.assertRaises(sqlite3.IntegrityError): self.finish(('C','a'*32,'task_'+'e'*32,'c'*40,'d'*64,'wrong-artifact',12,13))
  self.assertEqual(self.state(),'uncertain');self.assertEqual(self.outbox(),[])
 def test_outbox_failure_rolls_back_claim_and_proof(self):
  self.d.executescript("CREATE TRIGGER test_fail BEFORE INSERT ON h24_v6_codex_outbox_candidate BEGIN SELECT RAISE(ABORT,'simulated unavailable'); END;")
  with self.assertRaises(sqlite3.IntegrityError): self.finish()
  self.assertEqual(self.state(),'uncertain');self.assertEqual(self.outbox(),[])
  self.assertEqual(self.d.execute('SELECT count(*) FROM h24_v6_codex_proof_candidate').fetchone()[0],0)

if __name__=='__main__': unittest.main()
