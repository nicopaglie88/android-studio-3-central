from test_consumer import Consumer, D
import unittest

class Recovery(Consumer):
 def setUp(self):
  super().setUp()
  self.sql_recovery=(D/'consume.mjs').read_text().split('const recoverSql=`',1)[1].split('`;',1)[0]
 def recover(self, claim='C1', project='P', task='T2', rev=1, decision=1, policy=2, ttl=60):
  deadline=self.db.execute('SELECT unixepoch()+?',(ttl,)).fetchone()[0]
  return self.db.execute(self.sql_recovery,(claim,project,task,rev,decision,policy,deadline)).fetchall()
 def test_readback_exact_cause_and_reservation(self):
  self.assertEqual(self.recover(),[])
  self.assertEqual(self.take(),[('C2',)])
  self.assertEqual(self.recover(),[('C2',)])
  self.assertEqual(self.recover(project='other'),[])
  self.assertEqual(self.recover(claim='other'),[])
  self.assertEqual(self.recover(decision=2),[])
  self.assertEqual(self.recover(ttl=-5),[])
 def test_entered_provider_never_eligible_for_recovery(self):
  self.take()
  for state in ('uncertain','running','completed','blocked'):
   self.db.execute("UPDATE h24_step_dispatch_v1 SET state=?",(state,))
   self.assertEqual(self.recover(),[])
 def test_pause_fences_readback(self):
  self.take()
  self.db.execute("UPDATE h24_project_policy SET mode='paused'")
  self.assertEqual(self.recover(),[])
 def test_cancelled_and_superseded_decision_fenced(self):
  self.take()
  self.db.execute("UPDATE h24_handoff_request SET outcome='SOSPENDI'")
  self.assertEqual(self.recover(),[])
  self.db.execute("UPDATE h24_handoff_request SET outcome='PROSEGUI'")
  self.db.execute("INSERT INTO h24_handoff_request VALUES('P','T2',2,'repo#1',2,'P/T2/2','pending',NULL,0)")
  self.assertEqual(self.recover(),[])
