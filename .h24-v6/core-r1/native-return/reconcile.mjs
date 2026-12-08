/**
 * H24 V6 native completion candidate. Not a webhook and not a dispatcher.
 *
 * The future host adapter may invoke this only for an authenticated platform
 * callback, after reading the authoritative dispatch row and its stored
 * binding to the native thread/turn, and independently checking any artifact.
 * User text, email body and arbitrary JSON are never a trusted event source.
 *
 * No timers, network, D1 writes or start calls. The returned receipt/transition
 * is a proposal: apply it with an atomic receipt + ledger CAS in the existing
 * CORE register, then re-read the successor's policy and claim before launch.
 * Do not use a suggested successor action as permission or as proof of start.
 */

const TERMINAL = new Set(["completed", "failed", "cancelled", "interrupted"]);
const OPEN = new Set(["running", "uncertain"]);
const cleanId = value => typeof value === "string" &&
  /^[A-Za-z0-9][A-Za-z0-9._:-]{0,191}$/.test(value);

export function reconcileNativeReturn(snapshot, nowMs) {
  const x = snapshot ?? {};
  const {platformEvent: e, nativeBinding: b, recorded: r, verifiedProof: p,
    supervisor: s, policy, seenReceipt, quota, successor} = x;
  const no = (reason, disposition = "ignore") =>
    ({disposition, reason, successor: "none", productionEffects: false});
  if (!e || !b || !r || !s || !Number.isSafeInteger(nowMs))
    return no("missing_authoritative_snapshot");
  if (e.kind !== "childTurnTerminal" || !TERMINAL.has(e.status) ||
      ![e.eventId, e.childThreadId, e.childTurnId, s.turnId, r.claimRef].every(cleanId))
    return no("not_a_correlatable_terminal_event");
  if (
    b.childThreadId !== e.childThreadId || b.childTurnId !== e.childTurnId ||
    b.claimRef !== r.claimRef || b.project !== r.project || b.task !== r.task ||
    b.revision !== r.revision || b.execRef !== r.execRef
  ) return no("event_not_bound_to_registered_attempt");
  if (!Number.isSafeInteger(e.completedAtMs) || !Number.isSafeInteger(b.startedAtMs) ||
      e.completedAtMs < b.startedAtMs || e.completedAtMs > nowMs)
    return no("terminal_time_not_verified", "quarantine");

  // Length-prefixed identity is naturally supplied by JSON encoding; it is
  // per immutable native attempt, not per delivery notification.
  const receiptKey = JSON.stringify([e.childThreadId, e.childTurnId, r.claimRef]);
  if (seenReceipt != null) {
    return seenReceipt.key === receiptKey && seenReceipt.status === e.status &&
      (seenReceipt.proofSha256 ?? null) === (p?.sha256 ?? null)
      ? no("duplicate_terminal_receipt")
      : no("conflicting_terminal_receipt", "quarantine");
  }
  if (!OPEN.has(r.state)) return no("ledger_not_open_for_terminal_transition");

  const common = {
    productionEffects: false,
    receiptKey,
    status: e.status,
    expected: {claimRef: r.claimRef, state: r.state, execRef: r.execRef,
      project: r.project, task: r.task, revision: r.revision},
  };
  if (e.status !== "completed")
    return {...common, disposition: "reconcile_terminal_without_success",
      reason: "terminal_failure_is_not_verified_work", successor: "none"};
  if (
    p?.valid !== true || !cleanId(p.artifactId) ||
    !/^[a-f0-9]{64}$/.test(p.sha256 ?? "") ||
    p.claimRef !== r.claimRef || p.revision !== r.revision ||
    p.execRef !== r.execRef || p.childTurnId !== e.childTurnId
  ) return {...common, disposition: "quarantine",
    reason: "independent_proof_missing_or_mismatched", successor: "none"};

  // A paused or superseded project may still retain its historical result.
  let stop = null;
  if (policy?.mode !== "active" || policy?.revision !== r.policyRevision ||
      policy?.currentTaskRevision !== r.revision) stop = "paused_or_superseded";
  else if (s.causeEventId !== e.eventId || s.turnId === b.launchSupervisorTurnId ||
      s.startedBy !== "native_terminal_callback") stop = "distinct_native_wake_not_proven";
  else if (quota?.includedVerified !== true || quota?.zeroExtra !== true ||
      !Number.isSafeInteger(quota.validUntilMs) || quota.validUntilMs <= nowMs)
    stop = "quota_or_zero_extra_not_verified";
  else if (successor?.approved !== true || successor?.eligible !== true ||
      successor?.sameClaim === true || !cleanId(successor?.requestId))
    stop = "no_eligible_successor";

  return {...common, disposition: "record_verified_historical_result",
    proofSha256: p.sha256, artifactId: p.artifactId,
    reason: stop ?? "needs_authoritative_recheck_after_result_commit",
    successor: stop ? "none" : "recheck_and_claim_once_after_commit",
    ...(stop ? {} : {successorRequestId: successor.requestId})};
}
