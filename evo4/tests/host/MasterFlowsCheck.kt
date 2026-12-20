import it.evoluzione.evo4.ui.flussimaestro.DeclaredFlowStepResult
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowOutcome
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsSpec
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsStore
import it.evoluzione.evo4.ui.flussimaestro.addDeclaredFlowStepResult
import it.evoluzione.evo4.ui.flussimaestro.buildMasterFlowsState
import it.evoluzione.evo4.ui.flussimaestro.buildMasterFlowsUiState
import it.evoluzione.evo4.ui.flussimaestro.persistMasterFlowsData
import it.evoluzione.evo4.ui.flussimaestro.removeDeclaredFlowStepResult
import it.evoluzione.evo4.ui.flussimaestro.parseFlowStepResults
import it.evoluzione.evo4.ui.flussimaestro.serializeFlowStepResults

private fun allPassed(): List<DeclaredFlowStepResult> =
    MasterFlowsSpec.flatMap { f -> f.steps.map { s -> DeclaredFlowStepResult(f.id, s.id, MasterFlowOutcome.PASSED) } }

fun main() {
    check(MasterFlowsSpec.size == 5 && MasterFlowsSpec.map { it.id } == listOf("login", "home", "storici", "pasto", "seduta")) { "struttura: 5 flussi maestro in sequenza checklist P1-48" }
    check(MasterFlowsSpec.all { it.steps.size == 4 } && MasterFlowsSpec.flatMap { f -> f.steps.map { "${f.id}/${it.id}" } }.distinct().size == 20) { "struttura: 4 passi per flusso, 20 passi a id univoci" }

    val full = buildMasterFlowsState(allPassed())
    check(full.complete && !full.flowRunnerConnected) { "scenario completo: ${full.statusText}" }
    check(full.passedSteps == 20 && full.totalSteps == 20 && full.declaredSteps == 20 && full.flows.all { it.complete }) { "20/20 passi superati dichiarati" }

    val mixedResults = allPassed().toMutableList()
    mixedResults.removeAll { it.flowId == "home" && it.stepId == "navigazione" }
    mixedResults.replaceAll { if (it.flowId == "seduta" && it.stepId == "chiusura") it.copy(outcome = MasterFlowOutcome.FAILED) else it }
    mixedResults.add(DeclaredFlowStepResult("home", "apertura", MasterFlowOutcome.FAILED))
    mixedResults.add(DeclaredFlowStepResult("boh", "apertura", MasterFlowOutcome.PASSED))
    mixedResults.add(DeclaredFlowStepResult("login", "passo_inventato", MasterFlowOutcome.PASSED))
    val mixed = buildMasterFlowsState(mixedResults)
    check(!mixed.complete && mixed.passedSteps == 18 && mixed.failedSteps == 1) { "misto: 18 superati, 1 fallito dichiarato mai convertito: ${mixed.statusText}" }
    check(mixed.duplicateRejected == 1 && mixed.unknownRejected == 2) { "misto: duplicato e sconosciuti rifiutati conteggiati" }
    check(mixed.flows.first { it.spec.id == "home" }.missingSteps == listOf("navigazione")) { "misto: passo mancante elencato, mai presunto superato" }
    check(mixed.flows.first { it.spec.id == "home" }.passedSteps == 3) { "misto: il duplicato con esito diverso NON sovrascrive la prima dichiarazione" }

    val empty = buildMasterFlowsState(emptyList())
    check(!empty.complete && empty.passedSteps == 0 && empty.declaredSteps == 0 && empty.flows.all { it.missingSteps.size == 4 }) { "vuoto onesto: ${empty.statusText}" }
    check(empty.statusText.contains("NON collegata")) { "vuoto: esecuzione reale mai presunta collegata" }

    val partial = buildMasterFlowsState(allPassed().filter { it.flowId == "login" })
    check(!partial.complete && partial.flows.first { it.spec.id == "login" }.complete && partial.passedSteps == 4) { "parziale onesto: solo login completo dichiarato, gli altri mai presunti" }

    check(parseFlowStepResults(serializeFlowStepResults(allPassed())) == allPassed()) { "roundtrip esiti esatto" }
    check(parseFlowStepResults("home|apertura|PASSED\nboh|apertura|PASSED\nhome|inventato|PASSED\nhome|apertura|BOH\nriga-corrotta\nhome|navigazione|FAILED") ==
        listOf(DeclaredFlowStepResult("home", "apertura", MasterFlowOutcome.PASSED),
            DeclaredFlowStepResult("home", "navigazione", MasterFlowOutcome.FAILED))) {
        "parse tollerante: sconosciuti/corrotti/esiti ignoti saltati, mai corretti ne' mappati" }
    check(parseFlowStepResults(null).isEmpty() && parseFlowStepResults("").isEmpty()) { "parse vuoto onesto" }

    // --- Passo 181: stato schermata, operazioni dichiarate e store ---
    val uiFull = buildMasterFlowsUiState(allPassed())
    check(uiFull.flows.complete && !uiFull.flowRunnerConnected && uiFull.savedMessage == null) { "schermata: stato derivato dai soli esiti dichiarati, esecuzione reale dichiarata non collegata" }

    val one = DeclaredFlowStepResult("home", "apertura", MasterFlowOutcome.PASSED)
    val added = addDeclaredFlowStepResult(emptyList(), one)
    check(added.results == listOf(one) && added.reason == null) { "schermata: primo esito dichiarato" }
    val dup = addDeclaredFlowStepResult(added.results, one.copy(outcome = MasterFlowOutcome.FAILED))
    check(dup.results == added.results && dup.reason != null) { "schermata: duplicato rifiutato senza modifiche, prima dichiarazione che vale" }
    val unkFlow = addDeclaredFlowStepResult(added.results, DeclaredFlowStepResult("boh", "apertura", MasterFlowOutcome.PASSED))
    check(unkFlow.results == added.results && unkFlow.reason != null) { "schermata: flusso sconosciuto rifiutato senza modifiche, mai mappato" }
    val unkStep = addDeclaredFlowStepResult(added.results, DeclaredFlowStepResult("home", "passo_inventato", MasterFlowOutcome.PASSED))
    check(unkStep.results == added.results && unkStep.reason != null) { "schermata: passo sconosciuto rifiutato senza modifiche, mai mappato" }
    val removed = removeDeclaredFlowStepResult(added.results, "home", "apertura")
    check(removed.results.isEmpty() && removed.reason == null) { "schermata: rimozione di passo dichiarato" }
    val removeAbsent = removeDeclaredFlowStepResult(added.results, "login", "sessione")
    check(removeAbsent.results == added.results && removeAbsent.reason != null) { "schermata: rimozione con assente rifiutata senza modifiche" }

    val mem = object : MasterFlowsStore {
        var results: String? = null
        override fun readResultsRaw(): String? = results
        override fun writeResultsRaw(raw: String) { results = raw }
    }
    val persisted = persistMasterFlowsData(mem, allPassed())
    check(persisted.flows.complete && persisted.savedMessage != null) { "schermata: salvataggio via store con stato completo" }
    val reloaded = buildMasterFlowsUiState(parseFlowStepResults(mem.readResultsRaw()))
    check(reloaded.flows.complete && reloaded.declaredResults == allPassed()) { "schermata: rilettura esatta via store" }

    println("MasterFlowsScreenCheck OK: stato schermata con flussi derivati dai soli esiti dichiarati ed esecuzione reale dichiarata non collegata, esiti con sconosciuto/duplicato rifiutati senza modifiche, rimozione con assente rifiutata, salvataggio via store con rilettura esatta")

    println("MasterFlowsCheck OK: flussi maestro P1-48 con struttura fissa 5 flussi x 4 passi ancorata alle schermate reali, completo solo con 20/20 passi dichiarati superati e zero rifiuti, falliti dichiarati mai convertiti, mancanti elencati mai presunti, duplicati e sconosciuti rifiutati conteggiati con prima dichiarazione che vale, esecuzione reale dichiarata non collegata, roundtrip e parse tollerante")
}
