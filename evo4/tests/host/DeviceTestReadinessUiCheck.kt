import it.evoluzione.evo4.ui.prove.DeclaredPrerequisite
import it.evoluzione.evo4.ui.prove.DeviceTestPlan
import it.evoluzione.evo4.ui.prove.DeviceTestReadinessStore
import it.evoluzione.evo4.ui.prove.addDeclaredPrerequisite
import it.evoluzione.evo4.ui.prove.buildDeviceTestReadinessUiState
import it.evoluzione.evo4.ui.prove.parseDeclaredPrerequisites
import it.evoluzione.evo4.ui.prove.persistDeviceTestReadinessData
import it.evoluzione.evo4.ui.prove.removeDeclaredPrerequisite

fun main() {
    val emptyUi = buildDeviceTestReadinessUiState(emptyList())
    check(emptyUi.plan.size == 6 && emptyUi.testedCount == 0 && emptyUi.readiness.readyItems == 0 &&
        emptyUi.statusText.contains("voci collaudate 0")) {
        "schermata: piano di 6 voci, prontezza vuota onesta, 0 collaudate: ${emptyUi.statusText}" }

    var declared = emptyList<DeclaredPrerequisite>()
    val addOk = addDeclaredPrerequisite(declared, "INC-01", "release_firma_fissa")
    check(addOk.reason == null && addOk.declared == listOf(DeclaredPrerequisite("INC-01", "release_firma_fissa"))) {
        "aggiungi: prerequisito del piano accettato" }
    declared = addOk.declared

    val addUnknownItem = addDeclaredPrerequisite(declared, "INC-02", "dispositivo_concordato")
    check(addUnknownItem.reason != null && addUnknownItem.declared == declared) {
        "aggiungi: voce legacy fuori piano rifiutata senza modifiche" }
    val addUnknownPrereq = addDeclaredPrerequisite(declared, "INC-01", "prerequisito_inventato")
    check(addUnknownPrereq.reason != null && addUnknownPrereq.declared == declared) {
        "aggiungi: prerequisito fuori dal piano della voce rifiutato, mai mappato" }
    val addDup = addDeclaredPrerequisite(declared, "INC-01", "release_firma_fissa")
    check(addDup.reason != null && addDup.declared == declared) {
        "aggiungi: duplicato esatto rifiutato, vale la prima dichiarazione" }

    val removeAbsent = removeDeclaredPrerequisite(declared, "INC-01", "apk_su_drive")
    check(removeAbsent.reason != null && removeAbsent.declared == declared) {
        "rimuovi: prerequisito assente rifiutato senza modifiche" }
    val removeOk = removeDeclaredPrerequisite(declared, "INC-01", "release_firma_fissa")
    check(removeOk.reason == null && removeOk.declared.isEmpty()) { "rimuovi: prerequisito presente rimosso" }

    val all = DeviceTestPlan.flatMap { p -> p.prerequisiteIds.map { DeclaredPrerequisite(p.itemId, it) } }
    var stored: String? = null
    val store = object : DeviceTestReadinessStore {
        override fun readDeclaredRaw(): String? = stored
        override fun writeDeclaredRaw(raw: String) { stored = raw }
    }
    val persisted = persistDeviceTestReadinessData(store, all, "salvato")
    check(persisted.readiness.sessionDeclaredReady && persisted.testedCount == 0 &&
        persisted.savedMessage == "salvato" && parseDeclaredPrerequisites(stored) == all) {
        "persistenza: giro store identico, sessione dichiarata pronta ma 0 voci collaudate" }

    println("DeviceTestReadinessUiCheck OK")
}
