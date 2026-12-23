import it.evoluzione.evo4.data.googlehealth.*

/** Passo 431 (fronte 1): il testo di provenienza da ripristino dello storico fallimenti grezzi dichiara lo stantio. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    fun hist(epoch: Long, consec: Int, restored: Boolean = true) =
        GoogleHealthRawFailureHistory(4, consec, "timeout rete", restored = restored, lastFailureEpochMillis = epoch)
    val staleOpen = GoogleHealthRawFailureHistoryLogic.restoredTextFresh(hist(now, 3), now + 8 * day)
    check(staleOpen?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_RESTORED_SUFFIX) == true) { "stantia aperta = suffisso STANTIA: $staleOpen" }
    check(staleOpen?.startsWith("provenienza storico fallimenti grezzi: ripristinato da sessioni precedenti") == true) { "base provenienza invariata: $staleOpen" }
    val staleResolved = GoogleHealthRawFailureHistoryLogic.restoredTextFresh(hist(now, 0), now + 8 * day)
    check(staleResolved?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_RESOLVED_RESTORED_SUFFIX) == true) { "stantia risolta = suffisso RISOLTA: $staleResolved" }
    val fresh = GoogleHealthRawFailureHistoryLogic.restoredTextFresh(hist(now, 3), now + 2 * day)
    check(fresh == GoogleHealthRawFailureHistoryLogic.restoredText(hist(now, 3))) { "fresca = provenienza invariata" }
    check(GoogleHealthRawFailureHistoryLogic.restoredTextFresh(hist(now, 1), now + 7 * day)
        ?.endsWith(GoogleHealthRawFailureHistoryLogic.STALE_RESTORED_SUFFIX) == true) { "7 giorni esatti = stantia" }
    check(GoogleHealthRawFailureHistoryLogic.restoredTextFresh(hist(0, 3), now + 30 * day) == GoogleHealthRawFailureHistoryLogic.restoredText(hist(0, 3))) { "ignoto = provenienza invariata, mai stantio inventato" }
    check(GoogleHealthRawFailureHistoryLogic.restoredTextFresh(hist(now, 3), now - 1) == GoogleHealthRawFailureHistoryLogic.restoredText(hist(now, 3))) { "orologio indietro = provenienza invariata" }
    check(GoogleHealthRawFailureHistoryLogic.restoredTextFresh(hist(now, 3, restored = false), now + 30 * day) == null) { "non ripristinato = null" }
    check(GoogleHealthRawFailureHistoryLogic.restoredTextFresh(GoogleHealthRawFailureHistory.EMPTY, now) == null) { "vuota = null" }
    println("RawFailureRestoredFresh431Check OK")
}
