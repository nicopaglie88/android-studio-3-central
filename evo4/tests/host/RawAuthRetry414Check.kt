import it.evoluzione.evo4.data.googlehealth.*
import it.evoluzione.evo4.data.remote.SupabaseAuthSession

/** Passo 414 (A): rinnovo su 401 dentro il giro grezzi — un solo rinnovo, una sola riprova, mai presunzioni. */
fun main() {
    val config = GoogleHealthRawReadConfig(apiKey = "KEY", accessToken = "OLD")
    val session = SupabaseAuthSession("OLD", "REF", "n@example.it", Long.MAX_VALUE)
    fun failure(status: Int?) = GoogleHealthRawReadResult(
        state = if (status == null) GoogleHealthRawReadState.NETWORK_ERROR else GoogleHealthRawReadState.ACCESS_DENIED_RLS,
        failure = GoogleHealthRawReadFailure(
            if (status == null) GoogleHealthRawReadState.NETWORK_ERROR else GoogleHealthRawReadState.ACCESS_DENIED_RLS,
            status, "fallimento $status"),
        build = null, pagesUsed = 0, truncated = false, summary = "fallimento $status")
    val ok = GoogleHealthRawReadResult(GoogleHealthRawReadState.OK, null, null, 1, false, "ok")

    // 401 -> rinnovo -> riprova col token nuovo -> OK; read chiamata 2 volte, seconda con NEW.
    var tokens = mutableListOf<String>(); var refreshCalls = 0
    val r1 = GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { cfg -> tokens += cfg.accessToken; if (cfg.accessToken == "NEW") ok else failure(401) },
        config = config, session = session,
        refresh = { refreshCalls++; "NEW" })
    check(r1.state == GoogleHealthRawReadState.OK && tokens == listOf("OLD", "NEW") && refreshCalls == 1) {
        "401 con rinnovo e riprova col token nuovo attesi: ${r1.state} $tokens rinnovi=$refreshCalls" }

    // 401 -> rinnovo -> secondo 401: fallimento dichiarato, rinnovo chiamato UNA sola volta.
    tokens = mutableListOf(); refreshCalls = 0
    val r2 = GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { cfg -> tokens += cfg.accessToken; failure(401) },
        config = config, session = session,
        refresh = { refreshCalls++; "NEW" })
    check(r2.failure?.httpStatus == 401 && tokens.size == 2 && refreshCalls == 1) {
        "secondo 401 = fallimento dichiarato senza ciclo: tentativi=${tokens.size} rinnovi=$refreshCalls" }

    // 403: nessun rinnovo, nessuna riprova.
    var reads403 = 0; refreshCalls = 0
    val r3 = GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { reads403++; failure(403) },
        config = config, session = session,
        refresh = { refreshCalls++; "NEW" })
    check(r3.failure?.httpStatus == 403 && reads403 == 1 && refreshCalls == 0) { "403 senza rinnovo atteso" }

    // Errore di rete (status nullo): nessun rinnovo.
    refreshCalls = 0
    val r4 = GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { failure(null) }, config = config, session = session,
        refresh = { refreshCalls++; "NEW" })
    check(r4.state == GoogleHealthRawReadState.NETWORK_ERROR && refreshCalls == 0) { "rete senza rinnovo atteso" }

    // Senza refresh token / senza sessione: nessun rinnovo tentato.
    refreshCalls = 0
    GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { failure(401) }, config = config,
        session = SupabaseAuthSession("OLD", null, "n@example.it", Long.MAX_VALUE),
        refresh = { refreshCalls++; "NEW" })
    GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { failure(401) }, config = config, session = null,
        refresh = { refreshCalls++; "NEW" })
    check(refreshCalls == 0) { "senza refresh token nessun rinnovo tentato" }

    // Rinnovo fallito (null) o token identico: esito originale, nessuna riprova.
    var reads5 = 0
    val r5 = GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { reads5++; failure(401) }, config = config, session = session,
        refresh = { null })
    check(r5.failure?.httpStatus == 401 && reads5 == 1) { "rinnovo fallito = esito originale senza riprova" }
    var reads6 = 0
    GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { reads6++; failure(401) }, config = config, session = session,
        refresh = { "OLD" })
    check(reads6 == 1) { "token identico = nessuna riprova con lo stesso token" }

    // Rinnovo in eccezione: esito originale dichiarato.
    var reads7 = 0
    val r7 = GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { reads7++; failure(401) }, config = config, session = session,
        refresh = { throw RuntimeException("rete giu'") })
    check(r7.failure?.httpStatus == 401 && reads7 == 1) { "eccezione nel rinnovo = esito originale" }

    // Giro OK al primo colpo: nessun rinnovo.
    refreshCalls = 0
    val r8 = GoogleHealthRawAuthRetry.readWithSingleAuthRefresh(
        read = { ok }, config = config, session = session,
        refresh = { refreshCalls++; "NEW" })
    check(r8.state == GoogleHealthRawReadState.OK && refreshCalls == 0) { "giro OK senza rinnovo" }

    println("RawAuthRetry414Check OK")
}
