import it.evoluzione.evo4.data.health.HealthConnectPlan
import it.evoluzione.evo4.data.health.HcAvailability
import it.evoluzione.evo4.data.health.SleepStageSegment

/**
 * Verifica host piano Health Connect (passo 27): permessi reali connect-client
 * 1.1.0, mappa disponibilità dagli stati SDK verificati, finestra di lettura,
 * aggregazione fasi sonno (durata = sole fasi di sonno, veglia separata,
 * OUT_OF_BED/UNKNOWN in nessun totale, vuoto = null mai zero).
 */
fun main() {
    // Permessi: 12, sola lettura, prefisso reale, includono i campi mappati chiave.
    val perms = HealthConnectPlan.READ_PERMISSIONS
    check(perms.size == 12 && perms.all { it.startsWith("android.permission.health.READ_") }) { "permessi: $perms" }
    check("android.permission.health.READ_STEPS" in perms && "android.permission.health.READ_SLEEP" in perms && "android.permission.health.READ_WEIGHT" in perms) { "permessi chiave presenti" }
    check(HealthConnectPlan.missingPermissions(perms).isEmpty()) { "tutti concessi = nessun mancante" }
    check(HealthConnectPlan.missingPermissions(setOf("android.permission.health.READ_STEPS")).size == 11) { "mancanti calcolati" }

    // Disponibilità dagli stati SDK reali (1/2/3 verificati con javap sulla 1.1.0).
    check(HealthConnectPlan.availabilityFromSdkStatus(3) == HcAvailability.AVAILABLE) { "SDK_AVAILABLE" }
    check(HealthConnectPlan.availabilityFromSdkStatus(2) == HcAvailability.UPDATE_REQUIRED) { "UPDATE_REQUIRED" }
    check(HealthConnectPlan.availabilityFromSdkStatus(1) == HcAvailability.UNAVAILABLE) { "UNAVAILABLE" }
    check(HealthConnectPlan.availabilityFromSdkStatus(99) == HcAvailability.UNAVAILABLE) { "stato ignoto onesto" }

    // Finestra: 7 giorni che terminano alla data inclusa, cavallo d'anno, rifiuti onesti.
    val win = HealthConnectPlan.windowDates("2027-01-02", 7)
    check(win.first() == "2026-12-27" && win.last() == "2027-01-02" && win.size == 7) { "finestra 7g: $win" }
    check(HealthConnectPlan.windowDates("02/01/2027").isEmpty()) { "data non ISO rifiutata" }
    check(HealthConnectPlan.windowDates("2027-01-02", 0).isEmpty() && HealthConnectPlan.windowDates("2027-01-02", 32).isEmpty()) { "finestra fuori range rifiutata" }

    // Sonno reale-tipo: 60 deep + 180 light + 90 REM + 40 veglia = durata 330, fasi separate.
    val sleep = HealthConnectPlan.aggregateSleep(listOf(
        SleepStageSegment(HealthConnectPlan.STAGE_DEEP, 60),
        SleepStageSegment(HealthConnectPlan.STAGE_LIGHT, 180),
        SleepStageSegment(HealthConnectPlan.STAGE_REM, 90),
        SleepStageSegment(HealthConnectPlan.STAGE_AWAKE, 25),
        SleepStageSegment(HealthConnectPlan.STAGE_AWAKE_IN_BED, 15),
        SleepStageSegment(HealthConnectPlan.STAGE_OUT_OF_BED, 30),
        SleepStageSegment(HealthConnectPlan.STAGE_UNKNOWN, 10),
    ))
    check(sleep.durationMin == 330L && sleep.deepMin == 60L && sleep.lightMin == 180L && sleep.remMin == 90L && sleep.awakeMin == 40L) { "fasi sonno: $sleep" }

    // Solo SLEEPING generico: durata presente, fasi null (non inventate).
    val generic = HealthConnectPlan.aggregateSleep(listOf(SleepStageSegment(HealthConnectPlan.STAGE_SLEEPING, 370)))
    check(generic.durationMin == 370L && generic.deepMin == null && generic.lightMin == null && generic.remMin == null && generic.awakeMin == null) { "generico onesto: $generic" }

    // Vuoto / soli segmenti non validi: tutto null, mai zero.
    val empty = HealthConnectPlan.aggregateSleep(emptyList())
    check(empty.durationMin == null && empty.awakeMin == null) { "vuoto null: $empty" }
    val junk = HealthConnectPlan.aggregateSleep(listOf(SleepStageSegment(HealthConnectPlan.STAGE_DEEP, 0), SleepStageSegment(HealthConnectPlan.STAGE_OUT_OF_BED, 45)))
    check(junk.durationMin == null && junk.deepMin == null) { "segmenti invalidi ignorati: $junk" }

    // Medie oneste.
    check(HealthConnectPlan.meanRounded(listOf(58L, 59L)) == 58L || HealthConnectPlan.meanRounded(listOf(58L, 59L)) == 59L) { "media arrotondata" }
    check(HealthConnectPlan.meanRounded(emptyList()) == null && HealthConnectPlan.mean(emptyList()) == null) { "medie vuote null" }
    check(HealthConnectPlan.mean(listOf(97.0, 99.0)) == 98.0) { "media SpO2" }

    println("HealthConnectPlanCheck OK: 12 permessi sola lettura 1.1.0, disponibilita' da stati SDK reali, finestra 7g con cavallo d'anno e rifiuti, sonno 330 (60/180/90) veglia 40 separata, generico 370 senza fasi inventate, vuoto mai zero")
}
