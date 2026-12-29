import java.io.File

// Lotto 903 (E90/T6-34): guardia anti-fratelli sulla formattazione
// oraria da epoca — nessuna sede del pacchetto sessioni deve piu'
// formattare epoch-secondi in UTC (% 86400); la sede unica e' hhmmRome
// (Europe/Rome) in ManualSquaresLogic, usata anche da SessionsViewLogic.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val base = "app/src/main/java/it/evoluzione/evo4/ui/sessioni"
    val squares = File("$base/ManualSquaresLogic.kt").readText()
    val view = File("$base/SessionsViewLogic.kt").readText()
    val manual = File("$base/ManualSessionLogic.kt").readText()
    check(!squares.contains("86400"), "ManualSquaresLogic: nessun % 86400 (UTC) residuo")
    check(!view.contains("86400"), "SessionsViewLogic: nessun % 86400 (UTC) residuo")
    check(squares.contains("fun hhmmRome(sec: Long)"), "sede unica hhmmRome presente")
    check(squares.contains("ZoneId.of(\"Europe/Rome\")"), "hhmmRome usa Europe/Rome")
    check(view.contains("hhmmRome("), "SessionsViewLogic delega a hhmmRome")
    check(!view.contains("fun hhmm("), "SessionsViewLogic: formattatore locale rimosso")
    check(squares.contains("Passi e velocità"), "riepilogo: riga passi/velocita' presente")
    check(manual.contains("autoDistanceMeters = best.distanceMeters"), "merge COMBACIA porta i valori della fonte")
    println("Guardia903 OK")
}
