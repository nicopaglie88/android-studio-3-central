import it.evoluzione.evo4.ui.accettazione.AcceptanceGateOutcome
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesSpec
import it.evoluzione.evo4.ui.accettazione.DeclaredGateResult
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesStore
import it.evoluzione.evo4.ui.accettazione.addDeclaredGateResult
import it.evoluzione.evo4.ui.accettazione.buildAcceptanceGatesState
import it.evoluzione.evo4.ui.accettazione.buildAcceptanceGatesUiState
import it.evoluzione.evo4.ui.accettazione.parseGateResults
import it.evoluzione.evo4.ui.accettazione.persistAcceptanceGatesData
import it.evoluzione.evo4.ui.accettazione.removeDeclaredGateResult
import it.evoluzione.evo4.ui.accettazione.serializeGateResults

private fun allPassed(): List<DeclaredGateResult> =
    AcceptanceGatesSpec.map { DeclaredGateResult(it.id, AcceptanceGateOutcome.PASSED) }

fun main() {
    check(AcceptanceGatesSpec.size == 5 && AcceptanceGatesSpec.map { it.id } ==
        listOf("ci_release", "flussi_maestro", "prove_screenshot", "collaudo_lab", "cambio_telefono")) {
        "struttura: 5 porte di accettazione in sequenza checklist P1-49" }
    check(AcceptanceGatesSpec.map { it.id }.distinct().size == 5 &&
        AcceptanceGatesSpec.all { it.prerequisite.isNotBlank() }) {
        "struttura: id univoci e prerequisito reale dichiarato per ogni porta" }

    val full = buildAcceptanceGatesState(allPassed())
    check(full.gatesDeclaredComplete && !full.realAcceptanceExecuted) {
        "scenario completo dichiarato: porte dichiarate complete ma accettazione reale mai presunta eseguita: ${full.statusText}" }
    check(full.passedGates == 5 && full.totalGates == 5 && full.declaredGates == 5 && full.blockingGateId == null &&
        full.missingGates.isEmpty() && full.gates.all { it.passed }) { "5/5 porte superate dichiarate, nessuna bloccante" }
    check(full.statusText.contains("accettazione reale NON eseguita")) {
        "scenario completo: lo stato dichiara che l'accettazione reale resta un atto esterno" }

    val mixedResults = allPassed().toMutableList()
    mixedResults.removeAll { it.gateId == "cambio_telefono" }
    mixedResults.replaceAll { if (it.gateId == "collaudo_lab") it.copy(outcome = AcceptanceGateOutcome.FAILED) else it }
    mixedResults.add(DeclaredGateResult("ci_release", AcceptanceGateOutcome.FAILED))
    mixedResults.add(DeclaredGateResult("boh", AcceptanceGateOutcome.PASSED))
    val mixed = buildAcceptanceGatesState(mixedResults)
    check(!mixed.gatesDeclaredComplete && mixed.passedGates == 3 && mixed.failedGates == 1) {
        "misto: 3 superate dichiarate, 1 fallita dichiarata mai convertita: ${mixed.statusText}" }
    check(mixed.duplicateRejected == 1 && mixed.unknownRejected == 1) { "misto: duplicato e sconosciuto rifiutati conteggiati" }
    check(mixed.missingGates == listOf("cambio_telefono")) { "misto: porta mancante elencata, mai presunta superata" }
    check(mixed.blockingGateId == "collaudo_lab") { "misto: prima porta bloccante in sequenza e' il collaudo LAB fallito dichiarato" }
    check(mixed.gates.first { it.spec.id == "ci_release" }.passed) {
        "misto: il duplicato con esito diverso NON sovrascrive la prima dichiarazione" }

    val empty = buildAcceptanceGatesState(emptyList())
    check(!empty.gatesDeclaredComplete && !empty.realAcceptanceExecuted && empty.passedGates == 0 &&
        empty.declaredGates == 0 && empty.missingGates.size == 5 && empty.blockingGateId == "ci_release") {
        "vuoto onesto: nessuna porta dichiarata, bloccante la prima in sequenza: ${empty.statusText}" }
    check(empty.statusText.contains("mai presunta")) { "vuoto: accettazione reale mai presunta" }

    val partial = buildAcceptanceGatesState(allPassed().filter { it.gateId == "ci_release" })
    check(!partial.gatesDeclaredComplete && partial.passedGates == 1 && partial.blockingGateId == "flussi_maestro") {
        "parziale onesto: solo CI dichiarata superata, bloccanti i flussi maestro mai presunti" }

    val outOfSequence = buildAcceptanceGatesState(listOf(DeclaredGateResult("cambio_telefono", AcceptanceGateOutcome.PASSED)))
    check(!outOfSequence.gatesDeclaredComplete && outOfSequence.passedGates == 1 &&
        outOfSequence.blockingGateId == "ci_release") {
        "fuori sequenza: cambio telefono dichiarato superato non rimuove il blocco della prima porta" }

    check(parseGateResults(serializeGateResults(allPassed())) == allPassed()) { "roundtrip esiti esatto" }
    check(parseGateResults("ci_release|PASSED\nboh|PASSED\ncollaudo_lab|BOH\nriga-corrotta\ncambio_telefono|FAILED") ==
        listOf(DeclaredGateResult("ci_release", AcceptanceGateOutcome.PASSED),
            DeclaredGateResult("cambio_telefono", AcceptanceGateOutcome.FAILED))) {
        "parse tollerante: sconosciuti/corrotti/esiti ignoti saltati, mai corretti ne' mappati" }
    check(parseGateResults(null).isEmpty() && parseGateResults("").isEmpty()) { "parse vuoto onesto" }

    // --- Stato schermata (passo 185) ---
    val uiFull = buildAcceptanceGatesUiState(allPassed())
    check(uiFull.gates.gatesDeclaredComplete && !uiFull.realAcceptanceExecuted && !uiFull.gates.realAcceptanceExecuted) {
        "schermata: porte dichiarate complete con accettazione reale dichiarata NON eseguita" }
    val unk = addDeclaredGateResult(emptyList(), DeclaredGateResult("boh", AcceptanceGateOutcome.PASSED))
    check(unk.reason != null && unk.results.isEmpty()) { "schermata: porta sconosciuta rifiutata senza modifiche" }
    val dupBase = listOf(DeclaredGateResult("ci_release", AcceptanceGateOutcome.PASSED))
    val dup = addDeclaredGateResult(dupBase, DeclaredGateResult("ci_release", AcceptanceGateOutcome.FAILED))
    check(dup.reason != null && dup.results == dupBase) { "schermata: duplicato rifiutato senza modifiche, prima dichiarazione che vale" }
    val remAbsent = removeDeclaredGateResult(dupBase, "collaudo_lab")
    check(remAbsent.reason != null && remAbsent.results == dupBase) { "schermata: rimozione con assente rifiutata" }
    var storedRaw: String? = null
    val fakeStore = object : AcceptanceGatesStore {
        override fun readResultsRaw(): String? = storedRaw
        override fun writeResultsRaw(raw: String) { storedRaw = raw }
    }
    val persisted = persistAcceptanceGatesData(fakeStore, allPassed())
    check(persisted.savedMessage != null && parseGateResults(fakeStore.readResultsRaw()) == allPassed()) {
        "schermata: salvataggio via store con rilettura esatta" }
    println("AcceptanceGatesScreenCheck OK: stato schermata con porte derivate dai soli esiti dichiarati e accettazione reale dichiarata NON eseguita e mai presunta, dichiarazioni con sconosciuta/duplicata rifiutate senza modifiche, rimozione con assente rifiutata, salvataggio via store con rilettura esatta")

    println("AcceptanceGatesCheck OK: porte di accettazione finale P1-49 con struttura fissa di 5 porte in sequenza ancorate a prerequisiti reali (CI/release, flussi maestro, prove screenshot, collaudo Android LAB, cambio telefono), complete dichiarate solo con 5/5 superate dichiarate e zero rifiuti, fallite dichiarate mai convertite, mancanti elencate mai presunte con prima porta bloccante in sequenza, duplicati e sconosciuti rifiutati conteggiati con prima dichiarazione che vale, accettazione reale dichiarata NON eseguita e mai presunta, roundtrip e parse tollerante")
}
