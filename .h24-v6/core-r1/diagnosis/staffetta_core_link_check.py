"""End-to-end check: real archive and process; all decisions and queue in an isolated copy."""
import json
import sqlite3
import sys
import tempfile
from pathlib import Path
from staffetta_core_link import KEY, PROJECT, STEP, REV, start_once

HERE = Path(__file__).resolve().parent
archive = Path(sys.argv[1]).resolve()

with tempfile.TemporaryDirectory(prefix="staffetta-ev104-") as root:
    with sqlite3.connect(Path(root) / "copy.sqlite") as db:
        db.execute("PRAGMA foreign_keys=ON")
        db.executescript("""
          CREATE TABLE isolation_marker(kind TEXT NOT NULL);
          INSERT INTO isolation_marker VALUES('STAFFETTA_EV104_COPY_ONLY');
          CREATE TABLE project_registry(id TEXT PRIMARY KEY);
          CREATE TABLE h24_executor_events(event_id TEXT PRIMARY KEY);
          CREATE TABLE h24_handoff_request(request_key TEXT PRIMARY KEY, source_ref TEXT,project_id TEXT,
            task TEXT,revision INTEGER,decision_id INTEGER,status TEXT,outcome TEXT, conflict INTEGER);
          CREATE TABLE h24_supervision_routes(project_id TEXT PRIMARY KEY,enabled INTEGER,mode TEXT,policy_revision INTEGER,
            exec_modes TEXT,onboarding_revision INTEGER,source_ref TEXT,mandate_ref TEXT,spec_ref TEXT,read_handoff INTEGER);
        """)
        db.executescript((HERE.parent/"schema-extract.sql").read_text())
        db.executescript((HERE.parent/"reference-r1.sql").read_text())
        db.execute("INSERT INTO project_registry VALUES (?)",(PROJECT,))
        db.execute("INSERT INTO h24_project_policy VALUES (?,'active',3,0)",(PROJECT,))
        db.execute("INSERT INTO h24_supervision_routes VALUES (?,1,'active',3,'isolated_cloud',5,'fixture/8','fixture-mandate','fixture-spec',1)",(PROJECT,))
        db.execute("INSERT INTO h24_ready_step_v1 VALUES (?,?,?,5,3,'fixture/8','fixture-mandate','fixture-spec','artifact','pinned-source','report','no-live-data',1,'candidate',NULL,NULL,0)",(PROJECT,STEP,REV))
        db.execute("INSERT INTO h24_handoff_request VALUES (?,'fixture/8',?,?,?,NULL,'pending',NULL,0)",(KEY,PROJECT,STEP,REV))
        db.commit()
        assert start_once(db, archive, Path(root), "fixture-pending") is None
        db.execute("UPDATE h24_handoff_request SET status='decided',outcome='PROSEGUI',decision_id=42 WHERE request_key=?",(KEY,))
        db.execute("UPDATE h24_supervision_routes SET mode='paused'")
        db.commit()
        assert start_once(db, archive, Path(root), "fixture-paused") is None
        db.execute("UPDATE h24_supervision_routes SET mode='active'")
        db.commit()
        result = start_once(db, archive, Path(root), "fixture-isolated-acceptance")
        assert result and result["native"].startswith("isolated-process:")
        rows = db.execute("SELECT state,exec_ref,proof_ref FROM h24_step_dispatch_v1").fetchall()
        assert rows == [("completed", result["native"], result["proof"])], rows
        assert db.execute("SELECT state FROM h24_ready_step_v1 WHERE step_id=?",(STEP,)).fetchone() == ("verified",)
        assert start_once(db, archive, Path(root), "fixture-duplicate") is None
        print(json.dumps(result,sort_keys=True))
        print("PASS pending/paused refused, one process, independent proof accepted, duplicate refused; isolated copy only")
