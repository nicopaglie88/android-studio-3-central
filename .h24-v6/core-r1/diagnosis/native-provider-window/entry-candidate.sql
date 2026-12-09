-- Apply to isolated CORE TEST only. Do not clear an entry to make it retryable.
CREATE TABLE h24_v6_codex_entry_candidate(
 claim_ref TEXT PRIMARY KEY NOT NULL REFERENCES h24_step_dispatch_v1(claim_ref),
 nonce TEXT NOT NULL UNIQUE CHECK(length(nonce)=32 AND nonce NOT GLOB '*[^a-f0-9]*'),
 base_sha TEXT NOT NULL CHECK(length(base_sha)=40 AND base_sha NOT GLOB '*[^a-f0-9]*'),
 environment TEXT NOT NULL CHECK(length(trim(environment)) BETWEEN 1 AND 128),
 branch TEXT NOT NULL CHECK(length(trim(branch)) BETWEEN 1 AND 200),
 entered_at INTEGER NOT NULL, expires_at INTEGER NOT NULL CHECK(expires_at>entered_at AND expires_at<=entered_at+120)
);
CREATE TRIGGER h24_v6_codex_entry_fence_candidate AFTER INSERT ON h24_v6_codex_entry_candidate
BEGIN
 UPDATE h24_step_dispatch_v1 SET state='uncertain',reason='codex_entry_committed' WHERE claim_ref=NEW.claim_ref AND state='reserved';
 SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'H24_UNFENCED_CODEX_ENTRY') END;
END;
