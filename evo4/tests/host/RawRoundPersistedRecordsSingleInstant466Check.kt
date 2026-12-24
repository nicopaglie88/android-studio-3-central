import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeAge
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore

/** Passo 466 (fronte 1): I RECORD PERSISTITI DELLO STESSO GIRO PORTANO LO STESSO ISTANTE UNICO DEL GIRO — record di ripresa (serialize/exportRecord), record esito (serializeOutcome) e storico fallimenti (recordFailure) dello stesso giro, scritti con l'unico roundNowEpochMillis campionato dal chiamante prima del giro, portano lo stesso istante di salvataggio e al ripristino sono giudicati insieme freschi o insieme stantii sul confine dei 7 giorni; mai ripresa fresca con esito stantio, o viceversa. */
fun main() {
    val dates = listOf("2026-12-17", "2026-12-18")
    val t0 = 1_766_000_000_000L
    val day = 24L * 60 * 60 * 1000
    val partial = GoogleHealthRawReadResult(
        state = GoogleHealthRawReadState.NETWORK_ERROR,
        failure = null, build = null, pagesUsed = 1, truncated = false,
        summary = "Lettura grezzi PARZIALE di prova", partial = true, failedPage = 2,
    )
    val ok = GoogleHealthRawReadResult(GoogleHealthRawReadState.OK, null, null, 3, false, "ok", false, null)
    // I tre record dello stesso giro, scritti con lo stesso istante unico del giro.
    val resumeRaw = GoogleHealthRawResumeStore.serialize(partial, dates, t0)!!
    val outcomeRaw = GoogleHealthRawResumeOutcomeStore.serializeOutcome(partial, ok, t0)!!
    val empty = GoogleHealthRawFailureHistory(
        failuresTotal = 0, consecutiveFailures = 0,
        lastFailureDetail = null, restored = true, lastFailureEpochMillis = 0,
    )
    val history = GoogleHealthRawFailureHistoryLogic.recordFailure(empty, "timeout", t0)
    val resumeRec = GoogleHealthRawResumeStore.parse(resumeRaw)!!
    val outcomeRec = GoogleHealthRawResumeOutcomeStore.parseOutcomeRecord(outcomeRaw)!!
    check(resumeRec.createdEpochMillis == t0) { "record ripresa: istante del giro atteso $t0, trovato ${resumeRec.createdEpochMillis}" }
    check(outcomeRec.createdEpochMillis == t0) { "record esito: istante del giro atteso $t0, trovato ${outcomeRec.createdEpochMillis}" }
    check(history.lastFailureEpochMillis == t0) { "storico fallimenti: istante del giro atteso $t0, trovato ${history.lastFailureEpochMillis}" }
    check(resumeRec.createdEpochMillis == outcomeRec.createdEpochMillis && outcomeRec.createdEpochMillis == history.lastFailureEpochMillis) { "i tre record dello stesso giro devono portare lo stesso istante" }
    for (t in listOf(t0, t0 + day, t0 + 2 * day, t0 + 7 * day - 1, t0 + 7 * day, t0 + 7 * day + 1, t0 + 8 * day, t0 + 30 * day)) {
        val stale = t - t0 >= 7 * day
        val resumeStale = GoogleHealthRawResumeAge.isStale(resumeRec.createdEpochMillis, t)
        val outcomeStale = GoogleHealthRawResumeAge.isStale(outcomeRec.createdEpochMillis, t)
        check(resumeStale == stale && outcomeStale == stale) { "giudizio di stantio coerente allo stesso istante (t=$t): ripresa=$resumeStale esito=$outcomeStale atteso=$stale" }
        val holder = GoogleHealthRawResumeHolder()
        val restored = holder.restoreFrom(resumeRaw, t)
        check(restored == !stale) { "custode ripristinato coerente col giudizio di stantio (t=$t): restored=$restored atteso=${!stale}" }
        val failures = GoogleHealthRawFailureHistoryLogic.failureTextsFresh(history, true, t)
        val failureStale = failures.age != null && failures.age.contains("STANT")
        check(failureStale == stale) { "testo eta' fallimenti coerente col giudizio di stantio (t=$t): stale=$failureStale atteso=$stale (${failures.age})" }
    }
    println("RawRoundPersistedRecordsSingleInstant466Check OK")
}
