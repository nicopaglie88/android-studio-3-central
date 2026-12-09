import pathlib, sqlite3, unittest
D=pathlib.Path(__file__).parent
class TestEntry(unittest.TestCase):
 def setUp(self):
  self.db=sqlite3.connect(':memory:')
  self.db.executescript('''
  CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY, mode TEXT, policy_revision INT);
  CREATE TABLE h24_v6_project_gate(project_id TEXT PRIMARY KEY, mode TEXT);
  CREATE TABLE h24_v6_runtime(id INT PRIMARY KEY,armed INT,zero_spend INT,budget_valid_until INT);
  CREATE TABLE h24_step_dispatch_v1(claim_ref TEXT PRIMARY KEY,project_id TEXT,step_id TEXT,plan_revision INT,policy_revision INT,state TEXT,reason TEXT);
  INSERT INTO h24_project_policy VALUES('P','active',2);
  INSERT INTO h24_v6_project_gate VALUES('P','isolated');
  INSERT INTO h24_v6_runtime VALUES(1,1,1,unixepoch()+500);
  INSERT INTO h24_step_dispatch_v1 VALUES('C','P','T',1,2,'reserved',NULL);
  ''')
  self.db.executescript((D/'entry-candidate.sql').read_text())
  p=(D/'enter.mjs').read_text();self.sql=p.split('const enterSql=`',1)[1].split('`;',1)[0]
 def run_entry(self,nonce='a'*32,ttl=40):
  deadline=self.db.execute('SELECT unixepoch()+?',(ttl,)).fetchone()[0]
  return [r[0] for r in self.db.execute(self.sql,(nonce,'b'*40,'env','h24-v6/private',deadline,'C','P','T',1,2,deadline))]
 def test_no_retry_after_transport_lost(self):
  self.assertEqual(self.run_entry(),['a'*32]);self.db.commit();self.assertEqual(self.run_entry('c'*32),[])
  self.assertEqual(self.db.execute('SELECT state FROM h24_step_dispatch_v1').fetchone()[0],'uncertain')
 def test_no_entry_on_stale_authority(self):
  self.db.execute("UPDATE h24_project_policy SET policy_revision=3");self.assertEqual(self.run_entry(),[])
 def test_no_entry_when_expired(self):
  self.db.execute("UPDATE h24_v6_runtime SET budget_valid_until=unixepoch()-1");self.assertEqual(self.run_entry(),[])
 def test_expired_mandate_fences_start(self):
  self.assertEqual(self.run_entry(ttl=-1),[])
 def test_pause_fences_new_start(self):
  self.db.execute("UPDATE h24_v6_project_gate SET mode='manual_only'");self.assertEqual(self.run_entry(),[])
if __name__=='__main__': unittest.main()
