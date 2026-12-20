import it.evoluzione.evo4.ui.healthconnect.HcDataKind
import it.evoluzione.evo4.ui.healthconnect.HcGranularityPermissions
import it.evoluzione.evo4.ui.healthconnect.HcGranularityStore
import it.evoluzione.evo4.ui.healthconnect.HcSample
import it.evoluzione.evo4.ui.healthconnect.addHcSample
import it.evoluzione.evo4.ui.healthconnect.buildHcGranularityState
import it.evoluzione.evo4.ui.healthconnect.buildHcGranularityUiState
import it.evoluzione.evo4.ui.healthconnect.formatHcValue
import it.evoluzione.evo4.ui.healthconnect.parseHcGrantedPermissions
import it.evoluzione.evo4.ui.healthconnect.parseHcSamples
import it.evoluzione.evo4.ui.healthconnect.persistHcGranularityData
import it.evoluzione.evo4.ui.healthconnect.removeHcSample
import it.evoluzione.evo4.ui.healthconnect.serializeHcGrantedPermissions
import it.evoluzione.evo4.ui.healthconnect.serializeHcSamples
import it.evoluzione.evo4.ui.healthconnect.setHcKindGranted

/**
 * Verifica host Granularita' Health Connect (P1-20 da mappa
 * checklist R230): 7 tipi dichiarati con permessi propri, concessione
 * di un tipo mai estesa agli altri, kcal con due permessi entrambi
 * richiesti, campioni solo per tipi autorizzati e dentro gli
 * intervalli dichiarati, nessun dato mai zero inventato, persistenza
 * roundtrip/tollerante.
 */
fun main() {
    check(HcDataKind.entries.size == 7) { "7 tipi dichiarati: ${HcDataKind.entries.size}" }
    check(HcGranularityPermissions.size == 8) { "8 permessi distinti (kcal ne dichiara 2): $HcGranularityPermissions" }
    check(HcDataKind.CALORIES.permissions.size == 2 && HcDataKind.EXERCISE.permissions.single().endsWith("READ_EXERCISE")) { "permessi dichiarati kcal/esercizio" }

    val granted = setOf(
        "android.permission.health.READ_SLEEP",
        "android.permission.health.READ_HEART_RATE",
        "android.permission.health.READ_WEIGHT",
        "android.permission.health.READ_ACTIVE_CALORIES_BURNED",
    )
    val samples = listOf(
        HcSample(HcDataKind.SLEEP, "2026-12-19", 420.0),
        HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0),
        HcSample(HcDataKind.HEART_RATE, "2026-12-20", 62.0),
        HcSample(HcDataKind.HRV, "2026-12-20", 55.0), // non autorizzato: rifiutato
        HcSample(HcDataKind.WEIGHT, "2026-12-20", 80.5),
        HcSample(HcDataKind.CALORIES, "2026-12-20", 2100.0), // manca READ_TOTAL: rifiutato
        HcSample(HcDataKind.HEART_RATE, "2026-02-30", 60.0), // data irreale: rifiutato
        HcSample(HcDataKind.HEART_RATE, "2026-12-20", 999.0), // fuori intervallo: rifiutato
    )
    val s = buildHcGranularityState(granted, samples)
    check(s.kinds.size == 7 && s.grantedKinds == 3) { "tipi autorizzati solo dai propri permessi: ${s.grantedKinds}" }
    check(s.rejectedSamples == 4) { "rifiutati conteggiati: ${s.rejectedSamples}" }
    val sleep = s.kinds.first { it.kind == HcDataKind.SLEEP }
    check(sleep.granted && sleep.validCount == 2 && sleep.latestValue == 450.0 && sleep.latestDate == "2026-12-20" && sleep.meanValue == 435.0) { "sonno derivato dai soli validi: $sleep" }
    val hrv = s.kinds.first { it.kind == HcDataKind.HRV }
    check(!hrv.granted && hrv.validCount == 0 && hrv.latestValue == null && hrv.statusText.contains("non autorizzato")) { "HRV non autorizzato, valore fornito mai usato: $hrv" }
    val kcal = s.kinds.first { it.kind == HcDataKind.CALORIES }
    check(!kcal.granted && kcal.missingPermissions == setOf("android.permission.health.READ_TOTAL_CALORIES_BURNED")) { "kcal: un permesso su due non basta, dichiarato: $kcal" }
    val spo2 = s.kinds.first { it.kind == HcDataKind.SPO2 }
    check(!spo2.granted && spo2.latestValue == null) { "SpO2 senza permesso: nessun valore" }
    check(s.statusText.contains("3 tipi autorizzati su 7")) { "stato onesto: ${s.statusText}" }

    // Tipo autorizzato senza campioni: nessun dato dichiarato, mai zero
    val none = buildHcGranularityState(granted, emptyList())
    val w = none.kinds.first { it.kind == HcDataKind.WEIGHT }
    check(w.granted && w.validCount == 0 && w.latestValue == null && w.meanValue == null && w.statusText.contains("mai zero inventato")) { "autorizzato senza dati onesto: $w" }
    val zero = buildHcGranularityState(emptySet(), samples)
    check(zero.grantedKinds == 0 && zero.rejectedSamples == samples.size && zero.statusText.contains("nessun tipo autorizzato")) { "nessun permesso: tutto rifiutato dichiarato: ${zero.statusText}" }

    // Tutti concessi: esercizio valido, stessa data vince l'ultima occorrenza
    val all = buildHcGranularityState(HcGranularityPermissions.toSet(), listOf(
        HcSample(HcDataKind.EXERCISE, "2026-12-20", 30.0),
        HcSample(HcDataKind.EXERCISE, "2026-12-20", 45.0),
    ))
    val ex = all.kinds.first { it.kind == HcDataKind.EXERCISE }
    check(all.grantedKinds == 7 && ex.validCount == 2 && ex.latestValue == 45.0) { "esercizio autorizzato, ultima occorrenza stessa data: $ex" }

    // Persistenza roundtrip e tollerante
    val src = listOf(HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0), HcSample(HcDataKind.SPO2, "2026-12-20", 98.0))
    check(parseHcSamples(serializeHcSamples(src)) == src) { "roundtrip campioni" }
    val tolerant = parseHcSamples("riga-corrotta\nSLEEP|2026-12-20|450.0\nTIPO|2026-12-20|1\nSLEEP|2026-02-30|10\nSPO2|2026-12-20|30")
    check(tolerant.size == 1 && tolerant[0].kind == HcDataKind.SLEEP) { "parse tollerante: $tolerant" }
    check(parseHcSamples(null).isEmpty() && parseHcSamples("").isEmpty()) { "parse vuoti onesti" }

    println("HcGranularityCheck OK: 7 tipi con permessi propri e concessione mai estesa ad altri tipi, kcal con entrambi i permessi richiesti dichiarati, campioni solo per tipi autorizzati e negli intervalli dichiarati con rifiuti conteggiati, nessun dato mai zero inventato, persistenza roundtrip/tollerante")

    // Stato schermata (passo 124): operazioni dichiarate e salvataggio via store
    val g1 = setHcKindGranted(emptySet(), HcDataKind.SLEEP, true)
    check(g1 == setOf("android.permission.health.READ_SLEEP")) { "concessione dichiarata solo del tipo: $g1" }
    val gKcal = setHcKindGranted(g1, HcDataKind.CALORIES, true)
    check(HcDataKind.CALORIES.isGranted(gKcal) && gKcal.size == 3) { "kcal concessa solo con entrambi i permessi insieme: $gKcal" }
    check(setHcKindGranted(gKcal, HcDataKind.CALORIES, false) == g1) { "revoca dichiarata rimuove entrambi i permessi kcal" }
    val a1 = addHcSample(g1, emptyList(), HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0))
    check(a1.reason == null && !a1.replacedSameKindDay && a1.samples.size == 1) { "aggiunta campione autorizzato: $a1" }
    val a2 = addHcSample(g1, a1.samples, HcSample(HcDataKind.SLEEP, "2026-12-20", 460.0))
    check(a2.reason == null && a2.replacedSameKindDay && a2.samples.size == 1 && a2.samples.first().value == 460.0) { "stesso tipo+data sostituisce dichiarato: $a2" }
    check(addHcSample(g1, a1.samples, HcSample(HcDataKind.HRV, "2026-12-20", 55.0)).reason!!.contains("non autorizzato")) { "campione tipo non autorizzato rifiutato" }
    check(addHcSample(g1, a1.samples, HcSample(HcDataKind.SLEEP, "2026-02-30", 400.0)).reason!!.contains("non valida")) { "data irreale rifiutata" }
    check(addHcSample(g1, a1.samples, HcSample(HcDataKind.SLEEP, "2026-12-20", 2000.0)).reason!!.contains("fuori dall'intervallo")) { "valore fuori intervallo rifiutato" }
    check(addHcSample(g1, a1.samples, HcSample(HcDataKind.SLEEP, "2026-12-20", Double.NaN)).reason!!.contains("fuori dall'intervallo")) { "valore non finito rifiutato" }
    val r1 = removeHcSample(a1.samples, HcDataKind.SLEEP, "2026-12-20")
    check(r1.reason == null && r1.samples.isEmpty()) { "rimozione campione: $r1" }
    check(removeHcSample(a1.samples, HcDataKind.SLEEP, "2026-01-01").reason!!.contains("Nessun campione")) { "rimozione assente rifiutata" }
    check(formatHcValue(450.0) == "450" && formatHcValue(80.5) == "80,5" && formatHcValue(98.25) == "98,25") { "formato valore italiano: ${formatHcValue(80.5)}" }
    check(parseHcGrantedPermissions(serializeHcGrantedPermissions(gKcal)) == gKcal) { "permessi dichiarati roundtrip" }
    check(parseHcGrantedPermissions("android.permission.health.READ_SLEEP\nPERMESSO_INVENTATO\nandroid.permission.health.READ_SLEEP") == g1) { "permessi parse tollerante: solo noti, senza duplicati" }
    check(parseHcGrantedPermissions(null).isEmpty() && parseHcGrantedPermissions("").isEmpty()) { "permessi vuoti onesti" }

    class MemStore : HcGranularityStore {
        var samplesRaw: String? = null
        var permissionsRaw: String? = null
        override fun readSamplesRaw(): String? = samplesRaw
        override fun writeSamplesRaw(raw: String) { samplesRaw = raw }
        override fun readPermissionsRaw(): String? = permissionsRaw
        override fun writePermissionsRaw(raw: String) { permissionsRaw = raw }
    }
    val store = MemStore()
    val ui = persistHcGranularityData(store, g1, a1.samples, "salvato")
    check(ui.savedMessage == "salvato" && !ui.systemPermissionsVerified && ui.granularity.grantedKinds == 1) { "stato schermata derivato, verifica di sistema dichiarata non collegata: $ui" }
    check(parseHcSamples(store.samplesRaw) == a1.samples && parseHcGrantedPermissions(store.permissionsRaw) == g1) { "rilettura esatta da store" }
    val emptyUi = buildHcGranularityUiState(emptySet(), emptyList())
    check(emptyUi.granularity.grantedKinds == 0 && emptyUi.statusText.contains("nessun tipo autorizzato")) { "stato schermata vuoto onesto" }

    println("HcGranularityCheck OK: stato schermata con granularita' derivata e verifica di sistema dichiarata non collegata, concessione dichiarata per tipo con kcal a due permessi insieme, aggiunta con sostituzione stesso tipo+data dichiarata e rifiuti, salvataggio via store con rilettura esatta di campioni e permessi dichiarati")
}
