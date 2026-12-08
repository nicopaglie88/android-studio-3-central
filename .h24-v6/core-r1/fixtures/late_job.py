"""Fixture locale. Un solo CORE SQLite e una sola istanza di runner."""
import hashlib
import sqlite3

SCHEMA = """
CREATE TABLE jobs(project,task,revision,expected,state,fence INTEGER DEFAULT 0,
                  deadline INTEGER DEFAULT 0,result,PRIMARY KEY(project,task,revision));
CREATE TABLE evidence(project,task,revision,fence,digest,PRIMARY KEY(project,task,revision,fence));
"""
class Core:
    def __init__(self, db):
        self.db = db
        self.paused = False

    def publish(self, key, payload):
        if not self.paused:
            with self.db:
                self.db.execute("INSERT INTO jobs(project,task,revision,expected,state) VALUES(?,?,?,?,'ready') ON CONFLICT DO NOTHING",
                                (*key, hashlib.sha256(payload).hexdigest()))

    def claim(self, now):
        if self.paused:
            return None
        with self.db:
            return self.db.execute("""UPDATE jobs SET state='leased',fence=fence+1,deadline=?
                WHERE rowid=(SELECT rowid FROM jobs WHERE state='ready' OR
                (state='leased' AND deadline<=?) ORDER BY rowid LIMIT 1)
                RETURNING project,task,revision,fence""", (now+30, now)).fetchone()

    def reconcile(self, claim, digest, now):
        with self.db:
            row = self.db.execute("""SELECT state,result,expected,deadline FROM jobs WHERE
                project=? AND task=? AND revision=? AND fence=?""", claim).fetchone()
            if not row or row[2] != digest:
                return False
            if row[0] == 'done':
                return row[1] == digest
            if row[0] != 'leased' or row[3] <= now:
                return False
            return self.db.execute("""UPDATE jobs SET state='done',result=? WHERE project=?
                AND task=? AND revision=? AND fence=? AND state='leased' AND deadline>?""",
                (digest,*claim,now)).rowcount == 1

def serve(core, ticks, payload):
    for now in ticks:
        claim = core.claim(now)
        if claim:
            digest = hashlib.sha256(payload).hexdigest()
            with core.db:
                core.db.execute("INSERT INTO evidence VALUES(?,?,?,?,?)", (*claim,digest))
            yield claim,digest
        else:
            yield None

def test():
    db = sqlite3.connect(':memory:')
    db.executescript(SCHEMA)
    core = Core(db)
    fixture = b'fixture-only'
    runner = serve(core, [0,1,2,3], fixture)
    assert next(runner) is None
    key = ('fixture','integrity',1)
    core.publish(key,fixture)
    core.publish(key,fixture)
    claim,digest = next(runner)
    assert core.reconcile(claim,digest,1)
    # Simulate lost acknowledgement: reload the recorded evidence.
    receipt = db.execute("SELECT * FROM evidence").fetchone()
    core.paused = True
    assert core.reconcile(receipt[:4],receipt[4],2)
    assert next(runner) is None
    core.paused = False
    core.publish(('fixture','successor',1),fixture)
    old,digest = next(runner)
    new = core.claim(33)
    assert new[:3] == old[:3] and new[3] > old[3]
    assert not core.reconcile(old,digest,34)
    assert not core.reconcile(new,'wrong',34)
    core.paused = True
    assert core.reconcile(new,digest,34)
    assert db.execute("SELECT COUNT(*) FROM jobs WHERE state='done'").fetchone()==(2,)
    print('PASS idle -> late job -> verified; lost ACK replay; successor; stale fence; pause; 2 terminal rows')
if __name__ == '__main__':
    test()
