import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 453 (fronte 1): compagni esito dentro il giro indipendenti dal primario — i compagni del fascio 442 esistono anche quando il primario e' presente; guardia di sessione 442; equivalenza totale coi compagni del fascio su ogni combinazione. */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    val shortText = "Ripresa grezzi breve COMPLETATA: 2 pagine"
    val historyText = "Ripresa grezzi storico COMPLETATA: 9 pagine"

    // Entrambi freschi: il fascio ha primario E secondario — i compagni 453
    // tornano il secondario anche in presenza del primario (il difetto corretto:
    // prima i compagni erano ostaggio della guardia sul primario).
    val bundleFresh = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(false, shortText, now - hour, historyText, now - 2 * hour, now)
    check(bundleFresh.primary != null) { "fascio entrambi freschi: primario presente" }
    val compFresh = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsInRound(false, shortText, now - hour, historyText, now - 2 * hour, now)
    check(compFresh.secondary != null && compFresh.secondary.startsWith("Esito slot breve: $shortText")) { "compagni con primario presente: secondario dichiarato: ${compFresh.secondary}" }
    check(compFresh.staleHistoryNote == null) { "compagni entrambi freschi: nota stantio null" }

    // Breve fresco + storico STANTIO: nota di stantio presente, secondario null.
    val compStale = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsInRound(false, shortText, now - hour, historyText, now - 8 * day, now)
    check(compStale.staleHistoryNote == GoogleHealthRawResumeOutcomeRestore.STALE_HISTORY_TEXT) { "compagni storico stantio: nota dichiarata" }
    check(compStale.secondary == null) { "compagni storico stantio: secondario null (il breve e' il primario)" }

    // Sessione toccata (guardia 442): nessun compagno resuscita.
    val compTouched = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsInRound(true, shortText, now - hour, historyText, now - 2 * hour, now)
    check(compTouched.secondary == null && compTouched.staleHistoryNote == null) { "sessione toccata: compagni null" }

    // Equivalenza totale coi compagni del fascio 442 su ogni combinazione di record/eta'/sessione.
    val texts = listOf<String?>(null, shortText)
    val historyTexts = listOf<String?>(null, historyText)
    val ages = listOf(0L, hour, 8 * day)
    for (st in texts) for (ht in historyTexts) for (sa in ages) for (ha in ages) for (touched in listOf(false, true)) {
        val b = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(touched, st, if (st == null) 0 else now - sa, ht, if (ht == null) 0 else now - ha, now)
        val c = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsInRound(touched, st, if (st == null) 0 else now - sa, ht, if (ht == null) 0 else now - ha, now)
        check(c.secondary == b.secondary && c.staleHistoryNote == b.staleHistoryNote) { "equivalenza fascio: st=$st ht=$ht sa=$sa ha=$ha touched=$touched" }
    }
    println("RawResumeOutcomeCompanions453Check OK")
}
