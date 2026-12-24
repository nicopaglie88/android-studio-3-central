import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 435 (fronte 1): nota di stantio dello slot storico solo con breve fresco e storico stantio. */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    val shortText = "Ripresa grezzi breve COMPLETATA: 2 pagine"
    val historyText = "Ripresa grezzi storico COMPLETATA: 9 pagine"

    // Breve fresco + storico stantio = nota dichiarata, mai l'esito vecchio nel testo.
    val note = GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, shortText, now - 2 * hour, historyText, now - 8 * day, now)
    check(note != null && note.contains("Esito slot storico") && note.contains("STANTIO") && !note.contains("9 pagine")) { "nota stantio storico: $note" }
    // Entrambi freschi = nessuna nota.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, shortText, now - hour, historyText, now - 2 * hour, now) == null) { "entrambi freschi = null" }
    // Entrambi stanti = nessuna nota: lo dichiara gia' il primario (425).
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, shortText, now - 8 * day, historyText, now - 9 * day, now) == null) { "entrambi stanti = null" }
    // Solo storico stantio (breve assente) = nessuna nota: vale il primario STALE_TEXT.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, null, 0, historyText, now - 8 * day, now) == null) { "solo storico stantio = null" }
    // Solo breve fresco = nessuna nota.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, shortText, now, null, 0, now) == null) { "solo breve = null" }
    // Nessun esito = nessuna nota.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, null, 0, null, 0, now) == null) { "vuoto = null" }
    // Sessione toccata = nessuna nota.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(true, shortText, now, historyText, now - 8 * day, now) == null) { "sessione toccata = null" }
    // Istante storico ignoto (pre-425) = mai stantio inventato.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, shortText, now - hour, historyText, 0, now) == null) { "istante ignoto = null" }
    // Soglia esatta: 6 giorni = fresco, nessuna nota.
    check(GoogleHealthRawResumeOutcomeRestore.staleHistoryNoteAtOpen(false, shortText, now - hour, historyText, now - 6 * day, now) == null) { "6 giorni = fresco" }
    println("RawResumeStaleHistory435Check OK")
}
