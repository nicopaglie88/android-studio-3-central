// Isolated SQLite acceptance candidate. Not a deployed endpoint or a Windows service.
// The caller must pass the authenticated server-side runner identity, never an identity from request JSON.
export const schema = `
CREATE TABLE projects (project TEXT PRIMARY KEY, policy_revision INTEGER NOT NULL,
  mode TEXT NOT NULL CHECK(mode IN ('active','paused','manual_only')));
CREATE TABLE capabilities (runner TEXT NOT NULL,project TEXT NOT NULL,operation TEXT NOT NULL,
  PRIMARY KEY(runner,project,operation));
CREATE TABLE jobs (project TEXT NOT NULL,task TEXT NOT NULL,revision INTEGER NOT NULL,
  policy_revision INTEGER NOT NULL,operation TEXT NOT NULL,decision TEXT NOT NULL,priority INTEGER NOT NULL,
  state TEXT NOT NULL DEFAULT 'ready' CHECK(state IN ('ready','claimed','done')),
  runner TEXT,fence INTEGER NOT NULL DEFAULT 0,claim_at INTEGER,
  PRIMARY KEY(project,task,revision));
CREATE UNIQUE INDEX one_project_claim ON jobs(project) WHERE state='claimed';
CREATE UNIQUE INDEX one_runner_claim ON jobs(runner) WHERE state='claimed';
`;
const claimSql = `
UPDATE jobs SET state='claimed',runner=?,fence=fence+1,claim_at=?
WHERE state='ready' AND rowid=(
 SELECT j.rowid FROM jobs j
 JOIN projects p ON j.project=p.project AND p.policy_revision=j.policy_revision AND p.mode='active'
 JOIN capabilities c ON j.project=c.project AND j.operation=c.operation AND c.runner=?
 WHERE j.state='ready' AND j.decision='PROSEGUI'
   AND NOT EXISTS(SELECT 1 FROM jobs x WHERE x.state='claimed' AND (x.runner=c.runner OR x.project=j.project))
 ORDER BY j.priority ASC,j.rowid ASC LIMIT 1
)
RETURNING project,task,revision,operation,fence`;
export function claimNext(db, authenticatedRunner, now) {
  if(typeof authenticatedRunner!=='string'||!authenticatedRunner||!Number.isSafeInteger(now)) return null;
  return db.prepare(claimSql).get(authenticatedRunner,now,authenticatedRunner) ?? null;
}
// Scope intentionally limited to the claim acceptance fixture. In integration, only the CORE's
// verified closure/outbox may do this transition. Age alone never frees a claim or replays work.
export function finish(db, authenticatedRunner, verifiedClaim) {
  const {project,task,revision,fence}=verifiedClaim;
  return db.prepare(`UPDATE jobs SET state='done' WHERE runner=? AND project=? AND task=?
    AND revision=? AND fence=? AND state='claimed'`).run(authenticatedRunner,project,task,revision,fence).changes===1;
}
