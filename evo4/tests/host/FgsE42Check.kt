import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard
import it.evoluzione.evo4.ui.sessioni.SessionServiceLogic

/**
 * Lotto 701 (fronte E42) — il rinvio FGS «health» per prerequisito
 * mancante NON e' un crash, e ogni record crash dichiara QUANDO e'
 * avvenuto. Diagnosi da codice in FRONTI E42 / manifesto lotti
 * 701-702: (1) il Receiver scriveva in «last_crash» anche la
 * SecurityException SINTETICA del rinvio (lotto 544); (2) il percorso
 * interno del Service tentava startForeground senza guardia;
 * (3) crashRecordText non rendeva l'istante del record.
 */
private var failures = 0
private fun check(name: String, cond: Boolean) {
    if (cond) println("OK  $name") else { println("FAIL $name"); failures++ }
}

fun main() {
    // (3) Data/ora nel testo crash: istante noto -> Europe/Rome.
    val at = java.time.LocalDateTime.of(2026, 12, 27, 11, 32)
        .atZone(java.time.ZoneId.of("Europe/Rome")).toInstant().toEpochMilli()
    val rec = GoogleHealthRawCrashGuard.crashRecord(SecurityException("Starting FGS with type health"), "service-startforeground", at)
    val text = GoogleHealthRawCrashGuard.crashRecordText(rec)
    check("testo crash con data 27/12/2026", text?.contains("Crash registrato il 27/12/2026 11:32") == true)
    check("testo crash conserva tipo e messaggio", text?.contains("SecurityException") == true && text.contains("Starting FGS with type health"))

    // (1) Il rinvio si riconosce dal messaggio sintetico, solo da quello.
    check(
        "rinvio riconosciuto dalla nota sintetica",
        SessionServiceLogic.isFgsPrerequisiteDeferral(SessionServiceLogic.fgsPrerequisiteMissingNote()),
    )
    check("eccezione reale NON e' un rinvio", !SessionServiceLogic.isFgsPrerequisiteDeferral("Starting FGS with type health"))
    check("messaggio null NON e' un rinvio", !SessionServiceLogic.isFgsPrerequisiteDeferral(null))
    check("messaggio vuoto NON e' un rinvio", !SessionServiceLogic.isFgsPrerequisiteDeferral(""))

    // Nota di rinvio: dichiarata come rinvio, con data/ora.
    val note = SessionServiceLogic.fgsDeferralNote(at)
    check("nota rinvio con data", note.contains("rinviato il 27/12/2026 11:32"))
    check("nota rinvio dichiara il ritentativo", note.contains("ritentato alla prossima apertura"))

    // Guardia prerequisito invariata (lotto 544).
    check("guardia: BODY_SENSORS basta", SessionServiceLogic.canStartHealthFgs(setOf("android.permission.BODY_SENSORS")))
    check("guardia: READ_HEART_RATE basta", SessionServiceLogic.canStartHealthFgs(setOf("android.permission.health.READ_HEART_RATE")))
    check("guardia: nessun permesso = niente avvio", !SessionServiceLogic.canStartHealthFgs(emptySet()))
    check("guardia: permesso irrilevante non basta", !SessionServiceLogic.canStartHealthFgs(setOf("android.permission.POST_NOTIFICATIONS")))

    if (failures > 0) { println("FgsE42Check: $failures FAIL"); kotlin.system.exitProcess(1) }
    println("FgsE42Check: ALL OK")
}
