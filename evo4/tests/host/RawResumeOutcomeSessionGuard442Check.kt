import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 442 (fronte 1): ripristino dentro il giro con guardia di sessione — il persistito non resuscita un esito superato. */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    val shortText = "Ripresa grezzi breve COMPLETATA: 2 pagine"
    val historyText = "Ripresa grezzi storico COMPLETATA: 9 pagine"

    // Sessione TOCCATA: fascio tutto null, anche con record persistiti freschi su entrambi gli slot.
    val touched = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(true, shortText, now - hour, historyText, now - 2 * hour, now)
    check(touched.primary == null && touched.secondary == null && touched.staleHistoryNote == null) { "sessione toccata = fascio null: $touched" }
    // Sessione toccata + breve fresco e storico stantio: nemmeno la nota di stantio resuscita.
    val touchedStale = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(true, shortText, now - hour, historyText, now - 8 * day, now)
    check(touchedStale.primary == null && touchedStale.secondary == null && touchedStale.staleHistoryNote == null) { "sessione toccata stantio = fascio null: $touchedStale" }
    // Sessione NON toccata, entrambi freschi: primario = storico con eta', secondario = breve etichettato (regole 436/437).
    val fresh = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(false, shortText, now - hour, historyText, now - 2 * hour, now)
    check(fresh.primary != null && fresh.primary.startsWith(historyText) && fresh.primary.contains("2 ore fa")) { "primario fresco: ${fresh.primary}" }
    check(fresh.secondary != null && fresh.secondary.startsWith("Esito slot breve: $shortText")) { "secondario fresco: ${fresh.secondary}" }
    check(fresh.staleHistoryNote == null) { "nota con storico fresco = null" }
    // Sessione non toccata, breve fresco + storico STANTIO: primario = breve, nota di stantio dello storico dichiarata.
    val staleHist = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(false, shortText, now - hour, historyText, now - 8 * day, now)
    check(staleHist.primary != null && staleHist.primary.startsWith(shortText)) { "primario breve fresco: ${staleHist.primary}" }
    check(staleHist.staleHistoryNote == GoogleHealthRawResumeOutcomeRestore.STALE_HISTORY_TEXT) { "nota stantio storico: ${staleHist.staleHistoryNote}" }
    check(staleHist.secondary == null) { "secondario con storico stantio = null" }
    // Sessione non toccata, nessun record: fascio null, mai esiti inventati.
    val empty = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(false, null, 0, null, 0, now)
    check(empty.primary == null && empty.secondary == null && empty.staleHistoryNote == null) { "vuoto = fascio null" }
    // Sessione non toccata, entrambi stanti: primario = STANTIO dichiarato, nessun secondario/nota duplicati.
    val bothStale = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(false, shortText, now - 8 * day, historyText, now - 9 * day, now)
    check(bothStale.primary == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT && bothStale.secondary == null && bothStale.staleHistoryNote == null) { "entrambi stanti: $bothStale" }
    println("RawResumeOutcomeSessionGuard442Check OK")
}
