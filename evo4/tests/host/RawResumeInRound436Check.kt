import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 436 (fronte 1): ripristino dentro il giro allineato alle regole dell'apertura (425/426). */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    val shortText = "Ripresa grezzi breve COMPLETATA: 2 pagine"
    val historyText = "Ripresa grezzi storico COMPLETATA: 9 pagine"

    // Entrambi freschi: vince lo storico (precedenza 424), con eta' dichiarata.
    val both = GoogleHealthRawResumeOutcomeRestore.restoredInRound(shortText, now - hour, historyText, now - 2 * hour, now)
    check(both != null && both.startsWith(historyText) && both.contains("2 ore fa")) { "entrambi freschi: $both" }
    // Slot del giro (breve) STANTIO + storico fresco: vince il fresco, NON lo stantio generico.
    val staleShort = GoogleHealthRawResumeOutcomeRestore.restoredInRound(shortText, now - 8 * day, historyText, now - hour, now)
    check(staleShort != null && staleShort.startsWith(historyText) && !staleShort.contains("STANTIO")) { "breve stantio + storico fresco: $staleShort" }
    // Storico STANTIO + breve fresco: vince il breve fresco.
    val staleHistory = GoogleHealthRawResumeOutcomeRestore.restoredInRound(shortText, now - hour, historyText, now - 8 * day, now)
    check(staleHistory != null && staleHistory.startsWith(shortText) && !staleHistory.contains("STANTIO")) { "storico stantio + breve fresco: $staleHistory" }
    // Entrambi stanti: STANTIO dichiarato.
    val bothStale = GoogleHealthRawResumeOutcomeRestore.restoredInRound(shortText, now - 8 * day, historyText, now - 9 * day, now)
    check(bothStale == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "entrambi stanti: $bothStale" }
    // Un solo stantio, nessun fresco: STANTIO dichiarato.
    val onlyStale = GoogleHealthRawResumeOutcomeRestore.restoredInRound(shortText, now - 8 * day, null, 0, now)
    check(onlyStale == GoogleHealthRawResumeOutcomeRestore.STALE_TEXT) { "solo stantio: $onlyStale" }
    // Slot del giro senza record: l'esito fresco dell'altro slot si vede.
    val otherOnly = GoogleHealthRawResumeOutcomeRestore.restoredInRound(null, 0, historyText, now - 3 * hour, now)
    check(otherOnly != null && otherOnly.startsWith(historyText) && otherOnly.contains("3 ore fa")) { "solo altro slot fresco: $otherOnly" }
    // Nessun record: nessun esito, mai inventato.
    check(GoogleHealthRawResumeOutcomeRestore.restoredInRound(null, 0, null, 0, now) == null) { "vuoto = null" }
    // Istante ignoto (pre-425): esito mostrato senza eta', mai stantio inventato.
    val unknown = GoogleHealthRawResumeOutcomeRestore.restoredInRound(shortText, 0, null, 0, now)
    check(unknown == shortText) { "istante ignoto: $unknown" }
    println("RawResumeInRound436Check OK")
}
