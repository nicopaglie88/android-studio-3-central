import it.evoluzione.evo4.data.health.HcDayAggregate
import it.evoluzione.evo4.data.health.HealthConnectImport
import it.evoluzione.evo4.data.health.HealthConnectMapping
import it.evoluzione.evo4.data.health.HealthConnectOrigin
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.data.health.HcAvailability

/**
 * Verifica host origine Health Connect (passo 235): la fonte Zepp del peso
 * segue SOLO l'origine reale nei metadati HC (pacchetto app che ha scritto
 * la pesata): app Zepp/Zepp Life -> source «zepp»; origine ignota, altra app
 * o Mi Fitness -> «health_connect». Gli altri campi restano sempre
 * «health_connect»; il riepilogo import dichiara l'attribuzione Zepp.
 */
fun main() {
    check(HealthConnectOrigin.isZepp("com.huami.watch.hmwatchmanager")) { "app Zepp riconosciuta" }
    check(HealthConnectOrigin.isZepp("com.xiaomi.hm.health")) { "Zepp Life riconosciuta" }
    check(!HealthConnectOrigin.isZepp("com.xiaomi.wearable")) { "Mi Fitness non e' Zepp" }
    check(!HealthConnectOrigin.isZepp("com.google.android.apps.fitness")) { "Google Fit non e' Zepp" }
    check(!HealthConnectOrigin.isZepp(null) && !HealthConnectOrigin.isZepp("") && !HealthConnectOrigin.isZepp("  ")) { "origine assente mai Zepp" }
    check(HealthConnectOrigin.weightSource("com.xiaomi.hm.health") == "zepp") { "weightSource Zepp" }
    check(HealthConnectOrigin.weightSource(null) == "health_connect") { "weightSource ignota = HC" }
    check(HealthConnectOrigin.labelFor("com.huami.watch.hmwatchmanager").startsWith("Zepp")) { "etichetta Zepp" }
    check(HealthConnectOrigin.labelFor(null).contains("non dichiarata")) { "etichetta origine assente onesta" }
    val zeppDay = HealthConnectMapping.mapDay(
        HcDayAggregate(recordDate = "2026-12-18", steps = 1_000L, weightKg = 82.4, weightOriginPackage = "com.xiaomi.hm.health")
    )
    val byCode = zeppDay.records.associateBy { it.parameterCode }
    check(byCode["weight_kg"]?.source == "zepp" && byCode["weight_kg"]?.valueNumeric == 82.4) { "peso Zepp distinto: ${byCode["weight_kg"]}" }
    check(byCode["steps"]?.source == "health_connect") { "passi restano HC: ${byCode["steps"]}" }
    val unknownDay = HealthConnectMapping.mapDay(
        HcDayAggregate(recordDate = "2026-12-18", weightKg = 82.4)
    )
    check(unknownDay.records.single().source == "health_connect") { "origine ignota = HC: $unknownDay" }
    val otherDay = HealthConnectMapping.mapDay(
        HcDayAggregate(recordDate = "2026-12-18", weightKg = 82.4, weightOriginPackage = "com.xiaomi.wearable")
    )
    check(otherDay.records.single().source == "health_connect") { "Mi Fitness = HC: $otherDay" }
    val applied = ApplyResult(inserted = 2, updated = 0, skipped = 0)
    val withZepp = HealthConnectImport.summarize(HcAvailability.AVAILABLE, emptySet(), zeppDay, applied)
    check(withZepp.contains("Zepp") && withZepp.contains("origine verificata")) { "riepilogo dichiara Zepp: $withZepp" }
    val withoutZepp = HealthConnectImport.summarize(HcAvailability.AVAILABLE, emptySet(), unknownDay, applied)
    check(!withoutZepp.contains("Zepp")) { "riepilogo senza Zepp non la cita: $withoutZepp" }
    println("HealthConnectOriginCheck OK")
}
