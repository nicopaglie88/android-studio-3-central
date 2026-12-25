import it.evoluzione.evo4.ui.statosync.*

/**
 * Lotto 578 — audit A11 residuo, strato LOGICA di Stato sync: i testi
 * di stato mostrati in schermata (statusText per fonte, diagnostica
 * errore e testo complessivo) sono in linguaggio utente, senza le
 * formule interne «mai presunto / NON dichiarato, mai inventato» e
 * senza riferimenti al motore. Conteggi, esiti e complete invariati.
 */
fun main() {
    val banned = listOf("mai presunto", "mai presunta", "NON dichiarato", "MAI dichiarato",
        "mai inventato", "mai inventata", "motore di sync reale", "change_log")
    val events = listOf(
        DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 900_000L, records = 12),
        DeclaredSyncEvent("health_connect", SyncOutcome.FAILURE, 950_000L, errorMessage = "rete assente"),
        DeclaredSyncEvent("google_health", SyncOutcome.SUCCESS, 800_000L),
        DeclaredSyncEvent("google_health", SyncOutcome.FAILURE, 850_000L, errorCode = "E1", errorMessage = "timeout"),
    )
    val st = buildUnifiedSyncState(events, 1_000_000L)
    val allTexts = st.sources.map { it.statusText } + listOf(st.statusText, st.latestError!!.statusText)
    allTexts.forEach { t -> banned.forEach { b -> check(!t.contains(b)) { "testo sync contiene ancora «$b»: $t" } } }
    check(st.sources.first { it.spec.id == "zepp_health_connect" }.statusText.contains("nessun evento di sincronizzazione registrato")) { "fonte senza eventi: dicitura utente" }
    check(st.sources.first { it.spec.id == "google_health" }.statusText.contains("errore piu' recente alle 850000")) { "fonte con errore piu' recente: dicitura utente" }
    check(st.sources.first { it.spec.id == "supabase" }.statusText.contains("ultimo aggiornamento riuscito alle 900000")) { "fonte con successo: dicitura utente" }
    check(st.latestError!!.statusText.contains("codice non indicato") && st.latestError!!.statusText.contains("dettagli dell'errore incompleti")) { "diagnostica incompleta detta in chiaro" }
    check(st.statusText.contains("nessun aggiornamento riuscito finora") == false) { "testo complessivo coerente" }
    check(st.statusText.contains("alcune fonti non risultano aggiornate")) { "completezza detta in chiaro" }
    check(st.statusText.contains("non avvia sincronizzazioni")) { "limite della pagina detto in chiaro" }
    val empty = buildUnifiedSyncState(emptyList(), 1_000_000L)
    check(empty.statusText.contains("nessun aggiornamento riuscito finora")) { "vuoto: dicitura utente" }
    check(empty.totalSuccesses == 0 && !empty.complete) { "vuoto: conteggi ed esito invariati" }
    check(st.totalSuccesses == 2 && st.totalFailures == 2) { "conteggi invariati dopo la pulizia testi" }
    println("UserTexts578Check OK: testi di stato della logica Stato sync in linguaggio utente, conteggi ed esiti invariati")
}
