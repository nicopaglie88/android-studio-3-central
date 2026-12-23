import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic

/**
 * Verifica host passo 405 (A, fronte 1): le fasce di eta' dell'ultimo
 * fallimento grezzi (passo 404) usano il singolare corretto. Prima del
 * 405, 60-119 minuti davano «1 ore fa» e 24-47 ore «1 giorni fa»:
 * testo sbagliato nella fascia piu' comune di un blocco recente.
 */
fun main() {
    val t0 = 1_700_000_000_000L
    val dated = GoogleHealthRawFailureHistoryLogic.recordFailure(GoogleHealthRawFailureHistory.EMPTY, "timeout", t0)
    fun age(deltaMs: Long) = GoogleHealthRawFailureHistoryLogic.lastFailureAgeText(dated, t0 + deltaMs)
    check(age(60 * 60_000)?.contains("1 ora fa") == true) { "60 min: 1 ora fa: ${age(60 * 60_000)}" }
    check(age(119 * 60_000)?.contains("1 ora fa") == true) { "119 min: 1 ora fa" }
    check(age(2 * 3_600_000)?.contains("2 ore fa") == true) { "2 h: plurale ore" }
    check(age(24 * 3_600_000)?.contains("1 giorno fa") == true) { "24 h: 1 giorno fa: ${age(24 * 3_600_000)}" }
    check(age(47 * 3_600_000)?.contains("1 giorno fa") == true) { "47 h: 1 giorno fa" }
    check(age(2 * 86_400_000)?.contains("2 giorni fa") == true) { "2 g: plurale giorni" }
    check(age(30 * 60_000)?.contains("meno di un'ora fa") == true) { "30 min invariato" }
    println("RawFailureAgeSingular405Check OK")
}
