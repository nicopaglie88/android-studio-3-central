import it.evoluzione.evo4.ui.evoluzione.*

fun checkF(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    checkF(liveFreshness(0).level == LiveFreshnessLevel.VERDE, "0 s verde")
    checkF(liveFreshness(10).level == LiveFreshnessLevel.VERDE, "10 s verde (soglia sonda)")
    checkF(liveFreshness(11).level == LiveFreshnessLevel.GIALLO, "11 s giallo")
    checkF(liveFreshness(30).level == LiveFreshnessLevel.GIALLO, "30 s giallo (soglia sonda)")
    checkF(liveFreshness(31).level == LiveFreshnessLevel.ROSSO, "31 s rosso")
    checkF(liveFreshness(3600).level == LiveFreshnessLevel.ROSSO, "1 h rosso")
    checkF(liveFreshness(null).level == LiveFreshnessLevel.ND, "eta' ignota n.d.")
    checkF(liveFreshness(-5).level == LiveFreshnessLevel.ND, "eta' incoerente n.d.")
    checkF("dato di 5 s fa (verde)" == liveFreshness(5).text, "testo verde: ${liveFreshness(5).text}")
    checkF("n.d." in liveFreshness(null).text, "testo n.d. dichiarato")
    println("LiveFreshness408Check OK")
}
