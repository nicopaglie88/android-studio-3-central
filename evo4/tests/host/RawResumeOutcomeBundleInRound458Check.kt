import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore

/** Passo 458 (fronte 1): fascio esito dentro il giro da un'unica scelta pura con un unico istante — equivalenza totale con outcomeBundleInRound (442) + outcomeCompanionsInRound (453) a parita' di istante su ogni combinazione; casi chiave dichiarati. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val fresh = now - day
    val stale = now - 8 * day

    val both = GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(false, "esito breve", fresh, "esito storico", fresh, now)
    check(both.primary != null && both.primary.startsWith("esito storico")) { "primario storico con entrambi freschi: ${both.primary}" }
    check(both.secondary != null && both.secondary.startsWith("Esito slot breve:")) { "secondario con entrambi freschi: ${both.secondary}" }
    check(both.staleHistoryNote == null) { "storico fresco = nessuna nota stantio" }
    val staleHist = GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(false, "esito breve", fresh, "esito storico", stale, now)
    check(staleHist.primary != null && staleHist.primary.startsWith("esito breve")) { "primario breve con storico stantio: ${staleHist.primary}" }
    check(staleHist.staleHistoryNote == GoogleHealthRawResumeOutcomeRestore.STALE_HISTORY_TEXT) { "nota stantio storico: ${staleHist.staleHistoryNote}" }
    val touched = GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(true, "esito breve", fresh, "esito storico", fresh, now)
    check(touched.primary == null && touched.secondary == null && touched.staleHistoryNote == null) { "sessione toccata = fascio null (442)" }
    check(GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(false, null, 0, null, 0, now).let { it.primary == null && it.secondary == null && it.staleHistoryNote == null }) { "vuoto = null" }

    val texts = listOf<String?>(null, "esito A", "esito B")
    val epochs = listOf(0L, fresh, stale)
    for (st in texts) for (ht in texts) for (se in epochs) for (he in epochs) for (touchedFlag in listOf(false, true)) for (t in listOf(now, now + 3 * day)) {
        val via = GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(touchedFlag, st, se, ht, he, t)
        val bundle = GoogleHealthRawResumeOutcomeRestore.outcomeBundleInRound(touchedFlag, st, se, ht, he, t)
        val comp = GoogleHealthRawResumeOutcomeRestore.outcomeCompanionsInRound(touchedFlag, st, se, ht, he, t)
        check(via.primary == bundle.primary && via.secondary == comp.secondary && via.staleHistoryNote == comp.staleHistoryNote) { "equivalenza fascio 458: st=$st ht=$ht se=$se he=$he touched=$touchedFlag t=$t" }
    }
    println("RawResumeOutcomeBundleInRound458Check OK")
}
