PRAGMA foreign_keys=ON;
CREATE TABLE h24_project_policy(project_id TEXT PRIMARY KEY,mode TEXT,policy_revision INTEGER);
CREATE TABLE h24_v6_project_gate(project_id TEXT PRIMARY KEY,mode TEXT);
CREATE TABLE h24_ready_step_v1(project_id TEXT,step_id TEXT,plan_revision INTEGER,policy_revision INTEGER,proof_ref TEXT,state TEXT,updated_at INTEGER,PRIMARY KEY(project_id,step_id,plan_revision));
CREATE TABLE h24_handoff_request(project_id TEXT,request_key TEXT PRIMARY KEY,task TEXT,revision INTEGER,
 decision_id INTEGER,status TEXT,outcome TEXT,conflict INTEGER);
CREATE TABLE h24_step_dispatch_v1 (
 project_id TEXT NOT NULL, step_id TEXT NOT NULL, plan_revision INTEGER NOT NULL,
 request_key TEXT NOT NULL REFERENCES h24_handoff_request(request_key), decision_id INTEGER NOT NULL,
 policy_revision INTEGER NOT NULL, origin TEXT NOT NULL CHECK(origin IN ('manual','scheduled','native_callback')),
 cause_ref TEXT NOT NULL CHECK(length(trim(cause_ref))>0), claim_ref TEXT NOT NULL UNIQUE,
 state TEXT NOT NULL CHECK(state IN ('reserved','running','uncertain','completed','failed','blocked')),
 reserved_at INTEGER NOT NULL DEFAULT (unixepoch()), started_at INTEGER, finished_at INTEGER, exec_ref TEXT UNIQUE, proof_ref TEXT, reason TEXT,
 PRIMARY KEY(project_id,step_id,plan_revision),
 FOREIGN KEY(project_id,step_id,plan_revision) REFERENCES h24_ready_step_v1(project_id,step_id,plan_revision),
 CHECK((state NOT IN ('running','completed')) OR (started_at IS NOT NULL AND length(trim(coalesce(exec_ref,'')))>0)),
 CHECK(state<>'completed' OR (finished_at IS NOT NULL AND length(trim(coalesce(proof_ref,'')))>0)),
 CHECK(state NOT IN ('blocked','failed','uncertain') OR length(trim(coalesce(reason,'')))>0)
);
