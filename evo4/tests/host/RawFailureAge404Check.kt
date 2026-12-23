import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/**
 * Verifica host passo 404 (A, fronte 1): l'eta' dell'ultimo fallimento
 * grezzi si dichiara solo da un istante reale registrato. Prima del
 * 404 uno storico ripristinato non diceva quanto fosse vecchio
 * l'ultimo fallimento. Istante assente (formato 399-403 o giro senza
 * orologio) = nessuna eta', mai inventata; serializzazione a 4 campi
 * solo con istante noto, parse tollerante.
 */
fun main() {
    val t0 = 1_700_000_000_000L
    // Giro senza orologio: istante resta ignoto, nessuna eta'.
    var noClock = GoogleHealthRawFailureHistoryLogic.recordFailure(GoogleHealthRawFailureHistory.EMPTY, "timeout")
    check(noClock.lastFailureEpochMillis == 0L) { "senza orologio: istante ignoto" }
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(noClock, t0) == null) { "senza istante: nessuna eta'" }
    check(GoogleHealthRawFailureHistoryLogic.serializeFailureHistory(noClock).split("|").size == 3) { "senza istante: formato a 3 campi invariato" }

    // Giro con orologio reale: fasce oneste.
    var dated = GoogleHealthRawFailureHistoryLogic.recordFailure(GoogleHealthRawFailureHistory.EMPTY, "timeout", t0)
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(dated, t0 + 30 * 60_000)?.contains("meno di un'ora fa") == true) { "30 min: meno di un'ora" }
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(dated, t0 + 5 * 3_600_000)?.contains("5 ore fa") == true) { "5 h: ore" }
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(dated, t0 + 3 * 86_400_000)?.contains("3 giorni fa") == true) { "3 g: giorni" }
    // Orologio incoerente (now prima dell'istante) o assente: nessuna eta'.
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(dated, t0 - 1) == null) { "now incoerente: nessuna eta'" }
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(dated, 0) == null) { "now assente: nessuna eta'" }
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(GoogleHealthRawFailureHistory.EMPTY, t0) == null) { "vuoto: nessuna eta'" }
    // Un giro OK conserva l'istante dell'ultimo fallimento.
    val afterOk = GoogleHealthRawFailureHistoryLogic.recordSuccess(dated)
    check(afterOk.lastFailureEpochMillis == t0) { "OK: istante conservato" }

    // Round-trip a 4 campi: istante e ripristino conservati.
    val ser = GoogleHealthRawFailureHistoryLogic.serializeFailureHistory(dated)
    check(ser.split("|").size == 4) { "con istante: 4 campi: $ser" }
    val back = GoogleHealthRawFailureHistoryLogic.parseFailureHistory(ser)
    check(back.restored && back.lastFailureEpochMillis == t0 && back.failuresTotal == 1) { "round-trip 4 campi: $back" }
    // Formato legacy a 3 campi (399-403): istante ignoto, storico valido.
    val legacy = GoogleHealthRawFailureHistoryLogic.parseFailureHistory("2|1|timeout")
    check(legacy.failuresTotal == 2 && legacy.lastFailureEpochMillis == 0L) { "legacy 3 campi: istante ignoto" }
    check(GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(legacy, t0) == null) { "legacy: nessuna eta'" }
    // Quarto campo guasto: istante ignoto, storico NON scartato.
    val badEpoch = GoogleHealthRawFailureHistoryLogic.parseFailureHistory("2|1|timeout|abc")
    check(badEpoch.failuresTotal == 2 && badEpoch.lastFailureEpochMillis == 0L) { "4o campo guasto: tollerato" }

    println("RawFailureAge404Check OK")
}
