import it.evoluzione.evo4.data.googlehealth.*

/** Passo 428 (fronte 1): cronologia fallimenti stantia ma risolta dichiarata come tale. */
fun main() {
    val now = 1_800_000_000_000L
    val day = 24L * 60 * 60 * 1000
    fun hist(epoch: Long, consec: Int) =
        GoogleHealthRawFailureHistory(4, consec, "timeout rete", restored = true, lastFailureEpochMillis = epoch)
    // Stantia + risolta (0 consecutivi): STALE_RESOLVED, mai STALE semplice ne' blocco
    val resolved = GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(now, 0), now + 8 * day)
    check(resolved == GoogleHealthRawFailureHistoryLogic.STALE_RESOLVED_TEXT) { "stantia risolta = STALE_RESOLVED: $resolved" }
    check(resolved?.contains("RISOLTA") == true && resolved.contains("nessun blocco in corso")) { "risolta dichiara risoluzione" }
    // Stantia + sequenza aperta: STALE_TEXT del passo 427 invariato
    check(GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(now, 3), now + 8 * day)
        == GoogleHealthRawFailureHistoryLogic.STALE_TEXT) { "stantia aperta = STALE_TEXT 427" }
    // Fresca + risolta: diagnosi ordinaria «alle spalle» del passo 398, mai stantia
    val fresh = GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(now, 0), now + 2 * day)
    check(fresh?.contains("fallimenti alle spalle") == true) { "fresca risolta = diagnosi ordinaria: $fresh" }
    // Fresca + aperta: blocco ricorrente ordinario invariato
    check(GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(now, 4), now + 2 * day)
        ?.contains("BLOCCO RICORRENTE") == true) { "fresca aperta = blocco ricorrente" }
    // Istante ignoto + risolta: mai stantio inventato, diagnosi ordinaria
    check(GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(0, 0), now + 30 * day)
        ?.contains("fallimenti alle spalle") == true) { "ignoto risolta = ordinaria, mai stantia" }
    // Vuota = null
    check(GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(GoogleHealthRawFailureHistory.EMPTY, now) == null) { "vuota = null" }
    println("RawFailureHistoryResolved428Check OK")
}
