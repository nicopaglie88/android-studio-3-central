import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/** Passo 460 (fronte 1): fascio testi fallimenti da un'unica scelta pura con un unico istante — equivalenza totale con le quattro funzioni precedenti (failureTextFresh 429, recurrenceTextFresh 427/428, lastFailureAgeTextFresh 430, restoredTextFresh 431 solo se ripristinato) a parita' di istante su ogni combinazione. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 86_400_000L
    val histories = listOf(
        GoogleHealthRawFailureHistory.EMPTY,
        GoogleHealthRawFailureHistory(failuresTotal = 1, consecutiveFailures = 1, lastFailureDetail = "timeout", lastFailureEpochMillis = now - 60_000L),
        GoogleHealthRawFailureHistory(failuresTotal = 3, consecutiveFailures = 0, lastFailureDetail = "rete", restored = true, lastFailureEpochMillis = now - 60_000L),
        GoogleHealthRawFailureHistory(failuresTotal = 2, consecutiveFailures = 2, lastFailureDetail = "timeout", restored = true, lastFailureEpochMillis = now - 8 * day),
        GoogleHealthRawFailureHistory(failuresTotal = 2, consecutiveFailures = 0, lastFailureDetail = "rete", restored = true, lastFailureEpochMillis = now - 8 * day),
        GoogleHealthRawFailureHistory(failuresTotal = 1, consecutiveFailures = 1, lastFailureDetail = null, lastFailureEpochMillis = 0L),
        GoogleHealthRawFailureHistory(failuresTotal = 1, consecutiveFailures = 1, lastFailureDetail = "timeout", lastFailureEpochMillis = now + day),
    )
    for (h in histories) for (restored in listOf(false, true)) for (t in listOf(now, now - day, now + day)) {
        val b = GoogleHealthRawFailureHistoryLogic.failureTextsFresh(h, restored, t)
        check(b.failure == GoogleHealthRawFailureHistoryLogic.failureTextFresh(h, t)) { "conteggi: equivalenza 460 (h=$h restored=$restored t=$t)" }
        check(b.recurrence == GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(h, t)) { "diagnosi: equivalenza 460 (h=$h restored=$restored t=$t)" }
        check(b.age == GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(h, t)) { "eta': equivalenza 460 (h=$h restored=$restored t=$t)" }
        val expectedRestored = if (restored) GoogleHealthRawFailureHistoryLogic.restoredTextFresh(h, t) else null
        check(b.restored == expectedRestored) { "provenienza: equivalenza 460 (h=$h restored=$restored t=$t)" }
    }
    val empty = GoogleHealthRawFailureHistoryLogic.failureTextsFresh(GoogleHealthRawFailureHistory.EMPTY, true, now)
    check(empty.failure == null && empty.recurrence == null && empty.age == null && empty.restored == null) { "nessun fallimento: nessun testo inventato" }
    val stale = GoogleHealthRawFailureHistoryLogic.failureTextsFresh(histories[3], true, now)
    check(stale.failure!!.contains("STANTI") && stale.recurrence!!.contains("STANTIA") && stale.age!!.contains("STANTIA") && stale.restored!!.contains("STANTIA")) { "stantio coerente in tutti e quattro i testi allo stesso istante" }
    println("RawFailureTextsFreshBundle460Check OK")
}
