import it.evoluzione.evo4.ui.prove.DeclaredPrerequisite
import it.evoluzione.evo4.ui.prove.DeviceTestPlan
import it.evoluzione.evo4.ui.prove.DeviceTestPlanItemIds
import it.evoluzione.evo4.ui.prove.buildDeviceTestReadinessState
import it.evoluzione.evo4.ui.prove.deviceTestPlanItem
import it.evoluzione.evo4.ui.prove.parseDeclaredPrerequisites
import it.evoluzione.evo4.ui.prove.serializeDeclaredPrerequisites

fun main() {
    check(DeviceTestPlanItemIds == listOf("INC-01", "INC-03", "INC-04", "INC-09", "INC-10", "INC-12")) {
        "piano: solo le 6 voci da collaudare su build/dispositivo, legacy fuori piano" }
    check(DeviceTestPlan.all { !it.executableInAutomaticRuns && it.automaticRunBlockReason.contains("concordat") }) {
        "piano: nessuna voce eseguibile nei run automatici, Samsung solo concordato" }
    check(DeviceTestPlan.all { it.prerequisiteIds.isNotEmpty() && it.steps.isNotEmpty() &&
        it.passCriteria.isNotEmpty() && it.requiredEvidenceKindIds.isNotEmpty() }) {
        "piano: ogni voce dichiara prerequisiti, passi, criteri e tipi prova richiesti" }
    check(deviceTestPlanItem("INC-02") == null && deviceTestPlanItem("INC-09")?.area == "Evoluzione/Fonti") {
        "piano: voce legacy rifiutata a null, INC-09 nell'area della mappa" }

    val empty = buildDeviceTestReadinessState(emptyList())
    check(empty.readyItems == 0 && empty.testedCount == 0 && !empty.sessionDeclaredReady &&
        empty.items.all { !it.ready }) { "vuoto onesto: nulla pronto, nulla collaudato: ${empty.statusText}" }

    val all = DeviceTestPlan.flatMap { p -> p.prerequisiteIds.map { DeclaredPrerequisite(p.itemId, it) } }
    val full = buildDeviceTestReadinessState(all)
    check(full.readyItems == 6 && full.sessionDeclaredReady && full.testedCount == 0 &&
        full.items.all { it.statusText.contains("NON ancora collaudata") }) {
        "tutti i prerequisiti dichiarati: sessione dichiarata pronta ma 0 voci collaudate: ${full.statusText}" }

    val partial = buildDeviceTestReadinessState(
        listOf(DeclaredPrerequisite("INC-01", "release_firma_fissa")))
    val inc01 = partial.items.first { it.itemId == "INC-01" }
    check(!inc01.ready && inc01.missingPrerequisites == listOf("apk_su_drive", "dispositivo_concordato") &&
        !partial.sessionDeclaredReady) { "parziale: mancanti elencati, mai presunta pronta: ${inc01.statusText}" }

    val rejected = buildDeviceTestReadinessState(listOf(
        DeclaredPrerequisite("INC-02", "dispositivo_concordato"),
        DeclaredPrerequisite("INC-01", "prerequisito_inventato"),
        DeclaredPrerequisite("INC-01", "apk_su_drive"),
        DeclaredPrerequisite("INC-01", "apk_su_drive"),
    ))
    check(rejected.unknownItemRejected == 1 && rejected.unknownPrerequisiteRejected == 1 &&
        rejected.duplicateRejected == 1 && !rejected.sessionDeclaredReady) {
        "rifiuti contati: voce fuori piano, prerequisito fuori piano, duplicato: ${rejected.statusText}" }

    val roundTrip = parseDeclaredPrerequisites(serializeDeclaredPrerequisites(all))
    check(roundTrip == all) { "persistenza: giro serializza/leggi identico" }
    check(parseDeclaredPrerequisites("riga-corrotta\nINC-01|\n|apk_su_drive").isEmpty() &&
        parseDeclaredPrerequisites(null).isEmpty()) { "persistenza tollerante: righe corrotte saltate, mai corrette" }

    println("DeviceTestPlanCheck OK: piano di collaudo su dispositivo per INC-01/03/04/09/10/12 (prerequisiti, passi, criteri, prove richieste; legacy fuori piano; nessuna voce eseguibile nei run automatici), prontezza dai soli prerequisiti dichiarati con mancanti elencati e rifiuti contati, prontezza mai scambiata per collaudo (0 voci collaudate per costruzione)")
}
