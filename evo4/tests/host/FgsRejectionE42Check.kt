import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic

/**
 * Lotto 731 (fronte E42, indurimento) — il rifiuto DI SISTEMA dello
 * startForeground «health» e' un RINVIO gestito, mai un crash.
 * Sul campo (964, verifica a vista 2026-12-27): «Crash registrato
 * il 27/12/2026 15:42: SecurityException … Starting FGS with type
 * health … targetSDK=36 requires permissions …» — il lotto 701
 * riclassificava col RICONTROLLO locale dei permessi, che diverge
 * dal controllo di sistema. Qui si prova la classificazione sul
 * MESSAGGIO del rifiuto e la nota che lo conserva.
 */
private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (cond) println("OK  $name") else { println("FAIL $name"); failures++ }
}

fun main() {
    val realMessage = "Starting FGS with type health callerApp=ProcessRecord{it.evoluzione.evo4} " +
        "requires permissions: allOf=false [android.permission.FOREGROUND_SERVICE_HEALTH] " +
        "anyOf=true [android.permission.health.READ_HEART_RATE] targetSDK=36"
    check("messaggio di sistema reale = rifiuto FGS", SessionServiceLogic.isFgsSystemRejection(realMessage))
    check("nota sintetica prerequisito NON e' rifiuto di sistema",
        !SessionServiceLogic.isFgsSystemRejection(SessionServiceLogic.fgsPrerequisiteMissingNote()))
    check("eccezione generica NON e' rifiuto FGS", !SessionServiceLogic.isFgsSystemRejection("boom"))
    check("null NON e' rifiuto FGS", !SessionServiceLogic.isFgsSystemRejection(null))
    check("vuoto NON e' rifiuto FGS", !SessionServiceLogic.isFgsSystemRejection(""))

    val at = java.time.LocalDateTime.of(2026, 12, 27, 15, 42)
        .atZone(java.time.ZoneId.of("Europe/Rome")).toInstant().toEpochMilli()
    val note = SessionServiceLogic.fgsSystemRejectionNote(at, realMessage)
    check("nota rifiuto con data/ora del campo", note.contains("rinviato il 27/12/2026 15:42"))
    check("nota rifiuto conserva il messaggio di sistema", note.contains("Starting FGS with type health"))
    check("nota rifiuto dichiara il ritentativo", note.contains("ritentato alla prossima apertura"))
    check("nota rifiuto NON dice crash", !note.contains("Crash", ignoreCase = true))

    val longMessage = "Starting FGS with type health " + "x".repeat(600)
    val longNote = SessionServiceLogic.fgsSystemRejectionNote(at, longMessage)
    check("messaggio lungo troncato (nota <= 420 caratteri)", longNote.length <= 420)

    if (failures > 0) { println("FgsRejectionE42Check: $failures FAIL"); kotlin.system.exitProcess(1) }
    println("FgsRejectionE42Check: ALL OK")
}
