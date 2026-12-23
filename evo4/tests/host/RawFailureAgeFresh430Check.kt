import it.evoluzione.evo4.data.googlehealth.*

/** Passo 430 (fronte 1): il testo eta' dell'ultimo fallimento grezzi dichiara lo stantio. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    fun hist(epoch: Long, consec: Int) =
        GoogleHealthRawFailureHistory(4, consec, "timeout rete", restored = true, lastFailureEpochMillis = epoch)
    // Stantia + aperta: suffisso eta' STANTIA, base eta' invariata in testa
    val staleOpen = GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(hist(now, 3), now + 8 * day)
    check(staleOpen?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_AGE_SUFFIX) == true) { "stantia aperta = suffisso STANTIA: $staleOpen" }
    check(staleOpen?.startsWith("ultimo fallimento grezzi dichiarato: 8 giorni fa") == true) { "base eta' invariata: $staleOpen" }
    // Stantia + risolta: suffisso eta' STANTIA e RISOLTA
    val staleResolved = GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(hist(now, 0), now + 8 * day)
    check(staleResolved?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_RESOLVED_AGE_SUFFIX) == true) { "stantia risolta = suffisso RISOLTA: $staleResolved" }
    // Fresca: testo eta' ordinario passi 404/405, nessun suffisso
    val fresh = GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(hist(now, 3), now + 2 * day)
    check(fresh == GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(hist(now, 3), now + 2 * day)) { "fresca = eta' invariata" }
    check(fresh?.contains("2 giorni fa") == true) { "fresca: fascia giorni corretta" }
    // Soglia esatta: a 7 giorni e' gia' stantia (stessa soglia passi 420/425/427)
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(hist(now, 1), now + 7 * day)
        ?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_AGE_SUFFIX) == true) { "7 giorni esatti = stantia" }
    // Istante ignoto: nessuna eta' e mai stantio inventato
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(hist(0, 3), now + 30 * day) == null) { "ignoto = nessuna eta'" }
    // Orologio incoerente: nessuna eta'
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(hist(now, 3), now - 1) == null) { "orologio indietro = nessuna eta'" }
    // Vuota = null
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeTextFresh(GoogleHealthRawFailureHistory.EMPTY, now) == null) { "vuota = null" }
    println("RawFailureAgeFresh430Check OK")
}
