"""Isolated CORE-to-executor acceptance. Uses the existing H24 ledger schema."""
from __future__ import annotations

import hashlib
import json
import secrets
import sqlite3
import subprocess
import sys
import time
from pathlib import Path

BASE = Path(__file__).resolve().parent
sys.path.insert(0, str(BASE))
from staffetta_ev104 import JOB, encode, inspect
PROJECT, STEP, REV = JOB
KEY = f"{PROJECT}/{STEP}/{REV}"


def start_once(db: sqlite3.Connection, archive: Path, product_dir: Path, causal: str) -> dict | None:
    marker = db.execute("SELECT kind FROM isolation_marker").fetchone()
    if marker != ("STAFFETTA_EV104_COPY_ONLY",):
        raise ValueError("This runner accepts only the isolated ledger")
    ref = f"staffetta-ev104:{secrets.token_hex(12)}"
    now = int(time.time())
    with db:
        row = db.execute("""
          INSERT INTO h24_step_dispatch_v1(project_id,step_id,plan_revision,request_key,decision_id,policy_revision,origin,cause_ref,claim_ref,state,reserved_at)
          SELECT q.project_id,q.step_id,q.plan_revision,h.request_key,h.decision_id,q.policy_revision,'scheduled',?,?, 'reserved',?
          FROM h24_ready_queue_v1 q JOIN h24_handoff_request h ON h.project_id=q.project_id AND h.source_ref=q.source_ref
          WHERE q.project_id=? AND q.step_id=? AND q.plan_revision=? AND q.queue_status='CANDIDATE_PRECHECK'
            AND h.request_key=? AND h.task=q.step_id AND h.revision=q.plan_revision AND h.status='decided'
            AND h.outcome='PROSEGUI' AND h.conflict=0
            AND NOT EXISTS(SELECT 1 FROM h24_step_dispatch_v1 s WHERE s.project_id=q.project_id
              AND ((s.step_id=q.step_id AND s.plan_revision=q.plan_revision) OR s.state IN('reserved','running','uncertain')))
            AND NOT EXISTS(SELECT 1 FROM h24_handoff_request newer WHERE newer.project_id=h.project_id AND newer.task=h.task AND newer.revision>h.revision)
          RETURNING claim_ref
        """, (causal, ref, now, PROJECT, STEP, REV, KEY)).fetchone()
    if row != (ref,):
        return None

    product = product_dir / f"{ref.replace(':', '-')}.json"
    child = None
    try:
        # Fixed child and fixed archive. It cannot perform any operation before an explicit GO.
        child = subprocess.Popen([sys.executable, "-I", str(Path(__file__).resolve()), "--child",
                                  str(archive), str(product), ref], stdin=subprocess.PIPE, text=True)
        started = int(time.time())
        native = f"isolated-process:{child.pid}:{ref.split(':')[1]}"
        with db:
            running = db.execute("""
             UPDATE h24_step_dispatch_v1 SET state='running',started_at=?,exec_ref=?
             WHERE claim_ref=? AND state='reserved' AND EXISTS (
               SELECT 1 FROM h24_ready_queue_v1 q JOIN h24_handoff_request h
                 ON h.project_id=q.project_id AND h.source_ref=q.source_ref
               WHERE q.project_id=h24_step_dispatch_v1.project_id AND q.step_id=h24_step_dispatch_v1.step_id
                 AND q.plan_revision=h24_step_dispatch_v1.plan_revision AND q.policy_revision=h24_step_dispatch_v1.policy_revision
                 AND q.queue_status='CANDIDATE_PRECHECK' AND h.request_key=h24_step_dispatch_v1.request_key
                 AND h.decision_id=h24_step_dispatch_v1.decision_id AND h.status='decided' AND h.outcome='PROSEGUI'
                 AND h.conflict=0 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request newer
                   WHERE newer.project_id=h.project_id AND newer.task=h.task AND newer.revision>h.revision)
              ) RETURNING exec_ref
            """, (started, native, ref)).fetchone()
        if running != (native,):
            child.communicate(input="", timeout=10)
            with db:
                db.execute("UPDATE h24_step_dispatch_v1 SET state='blocked',reason='prerequisite_changed' WHERE claim_ref=? AND state='reserved'", (ref,))
            return None
        child.communicate(input="GO\n", timeout=30)
        if child.returncode != 0:
            raise RuntimeError("Executor exit not proven")
        # A separate verifying process re-derives the exact bytes from the pinned input.
        verifier = subprocess.run(
            [sys.executable, "-I", str(BASE / "staffetta_ev104.py"), "verify", "--source", str(archive),
             "--result", str(product), "--project", PROJECT, "--task", STEP, "--revision", str(REV), "--attempt", ref],
            check=True, capture_output=True, text=True, timeout=30)
        if product.is_symlink() or product.stat().st_size > 8192:
            raise RuntimeError("Product outside limits")
        digest = hashlib.sha256(product.read_bytes()).hexdigest()
        if f"VERIFY_PASS SHA256={digest} bytes={product.stat().st_size}" != verifier.stdout.strip():
            raise RuntimeError("Product checksum differs from independent verifier")
        finished = int(time.time())
        proof = f"sha256:{digest}"
        with db:
            closed = db.execute("""
              UPDATE h24_step_dispatch_v1 SET state='completed',finished_at=?,proof_ref=?
              WHERE claim_ref=? AND exec_ref=? AND state='running' RETURNING proof_ref
            """, (finished, proof, ref, native)).fetchone()
            if closed != (proof,):
                raise RuntimeError("Closure not correlated")
            # Pause or revision changes may preserve historical proof, not promote the queue row.
            db.execute("""
              UPDATE h24_ready_step_v1 SET state='verified',proof_ref=?,updated_at=?
              WHERE project_id=? AND step_id=? AND plan_revision=? AND state='candidate'
                AND EXISTS (SELECT 1 FROM h24_ready_queue_v1 q
                  WHERE q.project_id=h24_ready_step_v1.project_id AND q.step_id=h24_ready_step_v1.step_id
                    AND q.plan_revision=h24_ready_step_v1.plan_revision AND q.queue_status='CANDIDATE_PRECHECK')
                AND EXISTS (SELECT 1 FROM h24_handoff_request h JOIN h24_step_dispatch_v1 s USING(request_key)
                  WHERE s.claim_ref=? AND s.decision_id=h.decision_id AND h.status='decided' AND h.outcome='PROSEGUI'
                    AND h.conflict=0 AND NOT EXISTS(SELECT 1 FROM h24_handoff_request newer
                      WHERE newer.project_id=h.project_id AND newer.task=h.task AND newer.revision>h.revision))
            """, (proof, finished, PROJECT, STEP, REV, ref))
        return {"claim": ref, "native": native, "proof": proof, "bytes": product.stat().st_size,
                "mode": "isolated_source_acceptance", "started": started, "finished": finished}
    except Exception:
        if child is not None and child.poll() is None:
            child.kill()
            child.wait(timeout=10)
        with db:
            db.execute("""UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='reconcile_before_retry'
                          WHERE claim_ref=? AND state IN ('reserved','running')""", (ref,))
        raise


def child_entry() -> int:
    if len(sys.argv) != 5 or sys.argv[1] != "--child" or sys.stdin.readline(4) != "GO\n":
        return 2
    source, product, ref = sys.argv[2:]
    payload = encode(inspect(Path(source), JOB, ref))
    with Path(product).open("xb") as f:
        f.write(payload)
    return 0


if __name__ == "__main__":
    raise SystemExit(child_entry())
