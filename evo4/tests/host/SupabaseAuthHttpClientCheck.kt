import it.evoluzione.evo4.data.remote.*

fun chkC(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val now = 1_800_000_000_000L
    chkC(supabaseAuthBaseUrl("https://x.supabase.co/rest/v1") == "https://x.supabase.co", "base auth da rest")
    chkC(supabaseAuthBaseUrl("https://x.supabase.co/") == "https://x.supabase.co", "base auth invariata")

    // Senza chiave: nessuna richiesta eseguita, NOT_ATTEMPTED dichiarato.
    var calls = 0
    val unconf = SupabaseAuthHttpClient("https://x.supabase.co", " ", SupabaseAuthPoster { calls++; 200 to "{}" })
    val r0 = unconf.signIn("a@b.co", "pw", now)
    chkC(r0 is SupabaseSignInResult.Failure && r0.kind == SupabaseSignInFailure.NOT_ATTEMPTED, "senza chiave non NOT_ATTEMPTED: $r0")
    chkC(calls == 0, "richiesta partita senza chiave")

    // Pre-controllo rifiutato: nessuna richiesta.
    val client = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster { req ->
        calls++
        chkC(req.url == "https://x.supabase.co/auth/v1/token?grant_type=password", "url client: ${req.url}")
        200 to "{\"access_token\":\"TOK\",\"expires_in\":3600}"
    })
    val r1 = client.signIn("non-email", "pw", now)
    chkC(r1 is SupabaseSignInResult.Failure && r1.kind == SupabaseSignInFailure.NOT_ATTEMPTED, "pre-controllo non NOT_ATTEMPTED: $r1")
    chkC(calls == 0, "richiesta partita con input rifiutato")

    // Giro OK: sessione valida dal poster falso.
    val r2 = client.signIn("a@b.co", "pw", now)
    chkC(r2 is SupabaseSignInResult.Success, "giro ok non successo: $r2")
    chkC((r2 as SupabaseSignInResult.Success).session.accessToken == "TOK", "token giro")
    chkC(calls == 1, "poster non chiamato una volta")

    // Errore rete (status nullo) ed errore credenziali classificati dalla logica pura.
    val net = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster { null to null })
    val r3 = net.signIn("a@b.co", "pw", now)
    chkC(r3 is SupabaseSignInResult.Failure && r3.kind == SupabaseSignInFailure.HTTP_ERROR, "rete non HTTP_ERROR: $r3")
    val bad = SupabaseAuthHttpClient("https://x.supabase.co", "KEY", SupabaseAuthPoster { 400 to "{\"error_description\":\"Invalid login credentials\"}" })
    val r4 = bad.signIn("a@b.co", "pw", now)
    chkC(r4 is SupabaseSignInResult.Failure && r4.kind == SupabaseSignInFailure.INVALID_CREDENTIALS, "400 non credenziali: $r4")

    println("SupabaseAuthHttpClientCheck OK")
}
