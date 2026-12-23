import it.evoluzione.evo4.ui.prove.DeclaredEvidence
import it.evoluzione.evo4.ui.prove.DeclaredPrerequisite
import it.evoluzione.evo4.ui.prove.DeviceTestPlan
import it.evoluzione.evo4.ui.prove.DeviceTestSessionPhase
import it.evoluzione.evo4.ui.prove.buildDeviceTestSessionState

fun main() {
    val empty = buildDeviceTestSessionState(emptyList(), emptyList())
    check(empty.planItems == 6 && empty.readyItems == 0 && empty.testedCount == 0 &&
        !empty.sessionDeclaredComplete && empty.items.all { it.phase == DeviceTestSessionPhase.NON_PRONTA } &&
        empty.statusText.contains("voci collaudate 0")) {
        "sessione vuota: nessuna voce pronta, 0 collaudate, mai completa: ${empty.statusText}" }

    val allPrereqs = DeviceTestPlan.flatMap { p -> p.prerequisiteIds.map { DeclaredPrerequisite(p.itemId, it) } }
    val readyNoEvidence = buildDeviceTestSessionState(allPrereqs, emptyList())
    check(readyNoEvidence.readyItems == 6 && readyNoEvidence.itemsWithCompleteDeclaredEvidence == 0 &&
        readyNoEvidence.items.all { it.phase == DeviceTestSessionPhase.PRONTA_SENZA_PROVE_COMPLETE } &&
        !readyNoEvidence.sessionDeclaredComplete) {
        "pronte senza prove: fase intermedia per tutte, mai completa: ${readyNoEvidence.statusText}" }

    // INC-01 richiede tipi dispositivo+build: una sola prova build non copre dispositivo.
    val partial = buildDeviceTestSessionState(allPrereqs, listOf(DeclaredEvidence("INC-01", "build", "evo4-656")))
    val inc01 = partial.items.first { it.itemId == "INC-01" }
    check(inc01.phase == DeviceTestSessionPhase.PRONTA_SENZA_PROVE_COMPLETE &&
        inc01.coveredEvidenceKindIds == listOf("build") && inc01.missingEvidenceKindIds == listOf("dispositivo")) {
        "copertura per tipo: build non copre dispositivo, mai mappata: ${inc01.statusText}" }

    val fullEvidence = DeviceTestPlan.flatMap { p ->
        p.requiredEvidenceKindIds.map { DeclaredEvidence(p.itemId, it, "rif-${p.itemId}-$it") }
    }
    val complete = buildDeviceTestSessionState(allPrereqs, fullEvidence)
    check(complete.sessionDeclaredComplete && complete.itemsWithCompleteDeclaredEvidence == 6 &&
        complete.testedCount == 0 && complete.evidenceRejectedTotal == 0 &&
        complete.statusText.contains("voci collaudate 0")) {
        "sessione dichiarata completa ma 0 collaudate: ${complete.statusText}" }

    val withRejected = buildDeviceTestSessionState(allPrereqs,
        fullEvidence + DeclaredEvidence("INC-02", "build", "legacy") + DeclaredEvidence("INC-03", "tipo_inventato", "x"))
    check(!withRejected.sessionDeclaredComplete && withRejected.evidenceRejectedTotal == 2) {
        "rifiuti (voce legacy + tipo sconosciuto) impediscono la completezza dichiarata: ${withRejected.statusText}" }

    val dupPrereq = buildDeviceTestSessionState(allPrereqs + DeclaredPrerequisite("INC-01", "apk_su_drive"), fullEvidence)
    check(!dupPrereq.sessionDeclaredComplete && dupPrereq.evidenceRejectedTotal == 1) {
        "prerequisito duplicato contato tra i rifiuti della sessione" }

    println("DeviceTestSessionCheck OK")
}
