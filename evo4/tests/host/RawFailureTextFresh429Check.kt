import it.evoluzione.evo4.data.googlehealth.*

/** Passo 429 (fronte 1): il testo conteggi fallimenti grezzi dichiara lo stantio. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    fun hist(epoch: Long, consec: Int) =
        GoogleHealthRawFailureHistory(4, consec, "timeout rete", restored = true, lastFailureEpochMillis = epoch)
    // Stantia + aperta: suffisso STANTI, base invariata in testa
    val staleOpen = GoogleHealthRawFailureHistoryLogic.failureTextFresh(hist(now, 3), now + 8 * day)
    check(staleOpen?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_COUNTS_SUFFIX) == true) { "stantia aperta = suffisso STANTI: $staleOpen" }
    check(staleOpen?.startsWith("giri grezzi falliti") == true) { "base conteggi invariata" }
    // Stantia + risolta: suffisso STANTI e RISOLTI
    val staleResolved = GoogleHealthRawFailureHistoryLogic.failureTextFresh(hist(now, 0), now + 8 * day)
    check(staleResolved?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_RESOLVED_COUNTS_SUFFIX) == true) { "stantia risolta = suffisso RISOLTI: $staleResolved" }
    // Fresca: testo ordinario passo 397, nessun suffisso
    val fresh = GoogleHealthRawFailureHistoryLogic.failureTextFresh(hist(now, 3), now + 2 * day)
    check(fresh == GoogleHealthRawFailureHistoryLogic.failureText(hist(now, 3))) { "fresca = failureText invariato" }
    // Istante ignoto: mai stantio inventato
    check(GoogleHealthRawFailureHistoryLogic.failureTextFresh(hist(0, 3), now + 30 * day)
        == GoogleHealthRawFailureHistoryLogic.failureText(hist(0, 3))) { "ignoto = invariato, mai stantio" }
    // Vuota = null
    check(GoogleHealthRawFailureHistoryLogic.failureTextFresh(GoogleHealthRawFailureHistory.EMPTY, now) == null) { "vuota = null" }
    println("RawFailureTextFresh429Check OK")
}
