import it.evoluzione.evo4.data.googlehealth.*

/** Passo 427 (fronte 1): scadenza onesta della cronologia fallimenti grezzi. */
fun main() {
    val now = 1_800_000_000_000L
    val hour = 60L * 60 * 1000
    val day = 24L * hour
    fun hist(epoch: Long, total: Int = 4, consec: Int = 4) =
        GoogleHealthRawFailureHistory(total, consec, "timeout rete", restored = true, lastFailureEpochMillis = epoch)
    // Fresca: non stantia, diagnosi ordinaria (blocco ricorrente)
    check(!GoogleHealthRawFailureHistoryLogic.isStaleFailureHistory(hist(now), now + 3 * day)) { "fresca non stantia" }
    check(GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(now), now + 3 * day)
        ?.contains("BLOCCO RICORRENTE") == true) { "fresca = diagnosi ordinaria" }
    // Stantia a 7 giorni esatti e oltre: STANTIA dichiarata, mai blocco in corso
    check(GoogleHealthRawFailureHistoryLogic.isStaleFailureHistory(hist(now), now + 7 * day)) { "stantia a 7 giorni" }
    val stale = GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(now), now + 8 * day)
    check(stale == GoogleHealthRawFailureHistoryLogic.STALE_TEXT) { "stantia = STALE_TEXT: $stale" }
    check(stale?.contains("BLOCCO RICORRENTE dichiarato —") != true) { "stantia mai blocco in corso" }
    // Mai stantio inventato: istante ignoto (pre-404), orologio indietro/assente, vuota
    check(!GoogleHealthRawFailureHistoryLogic.isStaleFailureHistory(hist(0), now + 30 * day)) { "ignoto mai stantio" }
    check(GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(hist(0), now + 30 * day)
        ?.contains("BLOCCO RICORRENTE") == true) { "ignoto = diagnosi ordinaria" }
    check(!GoogleHealthRawFailureHistoryLogic.isStaleFailureHistory(hist(now), now - hour)) { "orologio indietro mai stantio" }
    check(!GoogleHealthRawFailureHistoryLogic.isStaleFailureHistory(hist(now), 0)) { "orologio assente mai stantio" }
    check(GoogleHealthRawFailureHistoryLogic.recurrenceTextFresh(GoogleHealthRawFailureHistory.EMPTY, now) == null) { "vuota = null" }
    // Conteggi restano fatto storico: failureText invariato anche se stantia
    check(GoogleHealthRawFailureHistoryLogic.failureText(hist(now))?.contains("giri grezzi falliti") == true) { "conteggi storici invariati" }
    println("RawFailureHistoryStale427Check OK")
}
