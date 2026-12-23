import it.evoluzione.evo4.data.remote.*

/** Passo 413: decisione di rinnovo in risposta a un 401 (un solo tentativo, solo 401, solo con refresh token). */
fun main() {
    val now = 1_800_000_000_000L
    val valid = SupabaseAuthSession("TOK", "REF", "a@b.co", now + 3_600_000L)
    val expired = SupabaseAuthSession("OLD", "REF", "a@b.co", now - 1_000L)
    val noRefresh = SupabaseAuthSession("OLD", null, "a@b.co", now - 1_000L)
    check(shouldRefreshAfterHttpFailure(401, expired, false)) { "401 scaduta con refresh: rinnovo" }
    check(shouldRefreshAfterHttpFailure(401, valid, false)) { "401 anche con token localmente valido: il server ha rifiutato, rinnovo" }
    check(!shouldRefreshAfterHttpFailure(401, expired, true)) { "secondo 401 dopo rinnovo: mai un secondo rinnovo" }
    check(!shouldRefreshAfterHttpFailure(403, expired, false)) { "403 policy/RLS: nessun rinnovo" }
    check(!shouldRefreshAfterHttpFailure(500, expired, false)) { "5xx: nessun rinnovo" }
    check(!shouldRefreshAfterHttpFailure(null, expired, false)) { "stato ignoto/rete: nessun rinnovo" }
    check(!shouldRefreshAfterHttpFailure(401, noRefresh, false)) { "senza refresh token: nessun rinnovo" }
    check(!shouldRefreshAfterHttpFailure(401, null, false)) { "senza sessione: nessun rinnovo" }
    check(!shouldRefreshAfterHttpFailure(401, SupabaseAuthSession("O", "  ", "a@b.co", now - 1), false)) { "refresh vuoto: nessun rinnovo" }
    println("AuthRefresh401413Check OK")
}
