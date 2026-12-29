import java.io.File

// Lotto 902 (E89/T6-33): guardia sulla derivazione della durata seduta
// nella linea Oggi — deve passare dalla sessionDurationMinutes condivisa
// col dettaglio; la differenza dei minuti-del-giorno troncati non deve
// piu' alimentare nessuna durata in OggiLineaLogic.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val src = File("app/src/main/java/it/evoluzione/evo4/ui/home/OggiLineaLogic.kt").readText()
    check(src.contains("sessionDurationMinutes(s.startedAt, s.endedAt)"), "durata dalla derivazione unica del dettaglio")
    check(!src.contains("endMin - startMin"), "differenza dei floor rimossa")
    check(!src.contains("val endMin"), "endMin non piu' calcolato in OggiLineaLogic")
    println("Guardia902 OK")
}
