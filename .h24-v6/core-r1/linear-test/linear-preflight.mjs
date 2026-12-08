// H24 V6.1 candidate only. No handlers, timers, D1 writes or GraphQL mutations.
// Run only from the isolated TEST host after securely binding a read-only EUF key.
const HOST = "https://api.linear.app/graphql";
export const TARGET = Object.freeze({
  workspace: "44433e55-cf70-4be0-b442-0c7824b3d310",
  team: "5b316195-b49c-4494-9374-1d4c8d922ba2",
  agent: "bc6e772b-cb60-49c2-ac38-d46895a96f2f",
});
const QUERY = `query H24LinearTestIdentity($team: String!, $agent: String!) {
  organization { id }
  viewer { id }
  team(id: $team) { id private }
  user(id: $agent) { id active }
}`;
export async function inspectLinearTest(env, transport = globalThis.fetch) {
  const block = reason => ({status:"blocked", reason, dispatch:"not_attempted"});
  if (env?.H24_LINEAR_MODE !== "TEST" || env?.H24_LINEAR_TEST_READ_ENABLED !== "yes")
    return block("test_read_disabled");
  const key = env.H24_LINEAR_TEST_READ_KEY;
  if (typeof key !== "string" || !key || /\\s/.test(key))
    return block("dedicated_read_key_missing");
  let response;
  try {
    response = await transport(HOST, {
      method:"POST", redirect:"error", signal:AbortSignal.timeout(8000),
      headers:{authorization:key,"content-type":"application/json"},
      body:JSON.stringify({query:QUERY,variables:{team:TARGET.team,agent:TARGET.agent}})
    });
  } catch {
    return block("transport_failed");
  }
  if (!response.ok) return block("linear_http_" + response.status);
  let payload;
  try { payload = await response.json(); } catch { return block("invalid_response"); }
  if (Array.isArray(payload?.errors) && payload.errors.length)
    return block("graphql_read_rejected");
  const d = payload?.data;
  if (d?.organization?.id !== TARGET.workspace || d?.team?.id !== TARGET.team
      || d?.user?.id !== TARGET.agent || d?.user?.active !== true || !d?.viewer?.id)
    return block("target_or_agent_not_verified");
  return {status:"target_visible", team:TARGET.team, agent:TARGET.agent,
    dispatch:"not_attempted", scopeVerified:false, quotaVerified:false};
}
