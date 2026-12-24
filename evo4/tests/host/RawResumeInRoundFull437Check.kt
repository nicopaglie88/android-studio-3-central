import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 437 (fronte 1): esito secondario e nota stantio storico anche dentro il giro. */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    val shortText = "Ripresa grezzi breve COMPLETATA: 2 pagine"
    val historyText = "Ripresa grezzi storico COMPLETATA: 9 pagine"

    // Entrambi freschi: secondario = breve etichettato con eta'.
    val sec = GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeInRound(shortText, now - hour, historyText, now - 2 * hour, now)
    check(sec != null && sec.startsWith("Esito slot breve: $shortText") && sec.contains("1 ora fa")) { "secondario entrambi freschi: $sec" }
    // Breve STANTIO + storico fresco: secondario = STANTIO dichiarato per lo slot breve.
    val secStale = GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeInRound(shortText, now - 8 * day, historyText, now - hour, now)
    check(secStale == GoogleHealthRawResumeOutcomeRestore.STALE_SHORT_TEXT) { "secondario breve stantio: $secStale" }
    // Breve fresco + storico STANTIO: nessun secondario (il breve e' il primario).
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeInRound(shortText, now - hour, historyText, now - 8 * day, now) == null) { "secondario con storico stantio = null" }
    // Entrambi stanti: nessun secondario (stantio gia' nel primario).
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeInRound(shortText, now - 8 * day, historyText, now - 9 * day, now) == null) { "secondario entrambi stanti = null" }
    // Un solo slot: nessun secondario, mai duplicato.
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeInRound(shortText, now - hour, null, 0, now) == null) { "secondario un solo slot = null" }
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeInRound(null, 0, null, 0, now) == null) { "secondario vuoto = null" }
    // Istante ignoto: secondario senza eta', mai inventata.
    val secUnknown = GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeInRound(shortText, 0, historyText, 0, now)
    check(secUnknown == "Esito slot breve: $shortText") { "secondario istante ignoto: $secUnknown" }

    // Nota stantio storico: breve fresco + storico STANTIO = nota.
    val note = GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteInRound(shortText, now - hour, historyText, now - 8 * day, now)
    check(note == GoogleHealthRawResumeOutcomeRestore.STALE_HISTORY_TEXT) { "nota stantio storico: $note" }
    // Storico fresco: nessuna nota.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteInRound(shortText, now - hour, historyText, now - 2 * hour, now) == null) { "nota storico fresco = null" }
    // Entrambi stanti: nessuna nota (gia' nel primario).
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteInRound(shortText, now - 8 * day, historyText, now - 9 * day, now) == null) { "nota entrambi stanti = null" }
    // Solo storico stantio, breve assente: nessuna nota.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteInRound(null, 0, historyText, now - 8 * day, now) == null) { "nota solo storico = null" }
    // Istante ignoto dello storico: mai stantio inventato.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteInRound(shortText, now - hour, historyText, 0, now) == null) { "nota istante ignoto = null" }
    println("RawResumeInRoundFull437Check OK")
}
