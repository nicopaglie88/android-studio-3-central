import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 434 (fronte 1): esito secondario slot breve all'apertura, solo con esiti su entrambi gli slot. */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    val shortText = "Ripresa grezzi breve COMPLETATA: 2 pagine"
    val historyText = "Ripresa grezzi storico COMPLETATA: 9 pagine"

    // Entrambi freschi = esito secondario breve etichettato, con eta' dello slot breve.
    val both = GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, shortText, now - 3 * hour, historyText, now - hour, now)
    check(both != null && both.startsWith("Esito slot breve:") && both.contains("COMPLETATA: 2 pagine") && both.contains("3 ore fa") && !both.contains("9 pagine")) { "secondario breve: $both" }
    // Istante breve ignoto (pre-425) = testo senza eta', mai inventata.
    val noAge = GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, shortText, 0, historyText, now - hour, now)
    check(noAge == "Esito slot breve: $shortText") { "secondario senza eta': $noAge" }
    // Solo breve = nessun secondario (e' gia' il primario 424).
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, shortText, now, null, 0, now) == null) { "solo breve = null" }
    // Solo storico = nessun secondario.
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, null, 0, historyText, now, now) == null) { "solo storico = null" }
    // Nessun esito = nessun secondario.
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, null, 0, null, 0, now) == null) { "vuoto = null" }
    // Sessione toccata = nessun secondario.
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(true, shortText, now, historyText, now, now) == null) { "sessione toccata = null" }
    // Breve stantio + storico fresco = stantio dello slot breve dichiarato, mai l'esito vecchio come attuale.
    val stale = GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, shortText, now - 8 * day, historyText, now - hour, now)
    check(stale != null && stale.contains("Esito slot breve") && stale.contains("STANTIO") && !stale.contains("COMPLETATA")) { "stantio breve dichiarato: $stale" }
    // Breve fresco + storico stantio = nessun secondario: il primario (425) e' gia' il breve, mai un duplicato.
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, shortText, now - 2 * hour, historyText, now - 9 * day, now) == null) { "breve primario = nessun duplicato" }
    // Entrambi stanti = nessun secondario: lo stantio e' gia' dichiarato dal primario (425).
    check(GoogleHealthRawResumeOutcomeRestore.secondaryOutcomeAtOpen(false, shortText, now - 8 * day, historyText, now - 9 * day, now) == null) { "entrambi stanti = null" }
    println("RawResumeOutcomeSecondary434Check OK")
}
