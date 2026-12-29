import java.io.File

// Lotto 904 (E91, scheda n. 13): guardia anti-fratelli — l'obiettivo
// del Diario nasce SOLO dalla formula Atwater nella sede unica
// (DaySummaryLogic); le superfici Diario non devono piu' derivare
// testa/obiettivo dalle presunte.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val home = "app/src/main/java/it/evoluzione/evo4/ui/home"
    val diario = "app/src/main/java/it/evoluzione/evo4/ui/diario"
    val day = File("$home/DaySummaryLogic.kt").readText()
    val sum = File("$diario/DiarioSummaryLogic.kt").readText()
    val screen = File("$diario/DiarioScreen.kt").readText()
    check(day.contains("proteinGoalG * 4 + carbsGoalG * 4 + fatGoalG * 9"),
        "formula Atwater in sede unica (DaySummaryLogic.goalKcal)")
    check(sum.contains("s.goalPct") && sum.contains("s.goalKcal"),
        "testa Diario su goalPct/goalKcal")
    check(!sum.contains("s.kcalPct"), "DiarioSummaryLogic: nessun uso residuo di kcalPct (presunte)")
    check(sum.contains("Presunte (consumo previsto)"), "presunte etichettate come consumo previsto")
    check(!sum.contains("presunte di oggi (BMR"), "nota vecchia obiettivo=presunte rimossa")
    check(screen.contains("barFraction(headSummary.goalPct)"), "barra testa su goalPct")
    check(screen.contains("diarioPresunteLine(fin)"), "blocco finale: riga presunte etichettata presente")
    println("Guardia904 OK")
}
