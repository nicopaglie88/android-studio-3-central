import java.io.File

// Lotto 907 (E92): guardia — la forma breve vive SOLO nella logica pura
// e la schermata continua a consumarla; nessuna dicitura lunga costruita
// in DashboardScreen.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val home = "app/src/main/java/it/evoluzione/evo4/ui/home"
    val logic = File("$home/DashboardLogic.kt").readText()
    val screen = File("$home/DashboardScreen.kt").readText()
    check(logic.contains("fun weightVariationShortText"), "forma breve peso nella logica")
    check(logic.contains("kg · 7 gg"), "dicitura breve «· 7 gg» nella logica")
    check(logic.contains("\"ob. "), "dicitura breve «ob.» nella logica")
    check(logic.contains("TILE_CONTEXT_MAX_CHARS"), "tetto di lunghezza dichiarato nella logica")
    check(screen.contains("DashboardTilesLogic.weightContextText"), "schermata usa weightContextText")
    check(screen.contains("DashboardTilesLogic.stepsContextText"), "schermata usa stepsContextText")
    check(!screen.contains("in 7 giorni") && !screen.contains("\"obiettivo"), "schermata senza diciture lunghe costruite in vista")
    println("Guardia907 OK")
}
