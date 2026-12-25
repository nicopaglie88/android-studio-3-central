import it.evoluzione.evo4.ui.screenshotqa.DeclaredScreenshotResult
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotOutcome
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaCasesSpec
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaFontsSpec
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaThemesSpec
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaTools
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaStore
import it.evoluzione.evo4.ui.screenshotqa.addDeclaredScreenshotResult
import it.evoluzione.evo4.ui.screenshotqa.buildScreenshotQaState
import it.evoluzione.evo4.ui.screenshotqa.buildScreenshotQaUiState
import it.evoluzione.evo4.ui.screenshotqa.persistScreenshotQaData
import it.evoluzione.evo4.ui.screenshotqa.removeDeclaredScreenshotResult
import it.evoluzione.evo4.ui.screenshotqa.setDeclaredScreenshotTool
import it.evoluzione.evo4.ui.screenshotqa.parseDeclaredScreenshotTool
import it.evoluzione.evo4.ui.screenshotqa.parseScreenshotResults
import it.evoluzione.evo4.ui.screenshotqa.serializeScreenshotResults

private fun allPassed(): List<DeclaredScreenshotResult> =
    ScreenshotQaCasesSpec.flatMap { c ->
        ScreenshotQaFontsSpec.flatMap { f ->
            ScreenshotQaThemesSpec.map { t -> DeclaredScreenshotResult(c.id, f.id, t.id, ScreenshotOutcome.PASSED) }
        }
    }

fun main() {
    check(ScreenshotQaCasesSpec.size == 5 && ScreenshotQaCasesSpec.map { it.id }.distinct().size == 5) { "struttura: 5 casi schermata a id univoci" }
    check(ScreenshotQaFontsSpec.size == 2 && ScreenshotQaFontsSpec.map { it.scale } == listOf(1.0, 1.3)) { "struttura: due font dichiarati (normale 1.0, grande 1.3)" }
    check(ScreenshotQaThemesSpec.size == 2 && ScreenshotQaTools == listOf("paparazzi", "roborazzi")) { "struttura: due temi e soli strumenti ammessi dalla checklist" }

    val full = buildScreenshotQaState("paparazzi", allPassed())
    check(full.complete && full.toolValid && !full.toolRejected && !full.screenshotRunnerConnected) { "scenario completo: ${full.statusText}" }
    check(full.passedCombinations == 20 && full.totalCombinations == 20 && full.declaredCombinations == 20 && full.cases.all { it.complete }) { "20/20 combinazioni superate dichiarate" }

    val roborazzi = buildScreenshotQaState(" Roborazzi ", allPassed())
    check(roborazzi.complete && roborazzi.tool == "roborazzi") { "strumento roborazzi dichiarato ammesso" }

    val noTool = buildScreenshotQaState(null, allPassed())
    check(!noTool.complete && !noTool.toolValid && !noTool.toolRejected && noTool.passedCombinations == 20) { "senza strumento dichiarato la copertura NON e' completa, mai presunta: ${noTool.statusText}" }

    val badTool = buildScreenshotQaState("screenshot_manual", allPassed())
    check(!badTool.complete && badTool.toolRejected && badTool.statusText.contains("non riconosciuto")) { "strumento sconosciuto rifiutato, mai mappato su uno ammesso" }

    val mixedResults = allPassed().toMutableList()
    mixedResults.removeAll { it.caseId == "home" && it.fontId == "font_grande" && it.themeId == "scuro" }
    mixedResults.replaceAll { if (it.caseId == "seduta" && it.fontId == "font_normale" && it.themeId == "chiaro") it.copy(outcome = ScreenshotOutcome.FAILED) else it }
    mixedResults.add(DeclaredScreenshotResult("home", "font_normale", "chiaro", ScreenshotOutcome.FAILED))
    mixedResults.add(DeclaredScreenshotResult("boh", "font_normale", "chiaro", ScreenshotOutcome.PASSED))
    mixedResults.add(DeclaredScreenshotResult("login", "font_enorme", "chiaro", ScreenshotOutcome.PASSED))
    val mixed = buildScreenshotQaState("paparazzi", mixedResults)
    check(!mixed.complete && mixed.passedCombinations == 18 && mixed.failedCombinations == 1) { "misto: 18 superate, 1 fallita dichiarata mai convertita: ${mixed.statusText}" }
    check(mixed.duplicateRejected == 1 && mixed.unknownRejected == 2) { "misto: duplicato e sconosciuti rifiutati conteggiati" }
    check(mixed.cases.first { it.spec.id == "home" }.missingCombinations == listOf("font_grande/scuro")) { "misto: combinazione mancante elencata, mai presunta superata" }
    check(mixed.cases.first { it.spec.id == "home" }.passedCombinations == 3) { "misto: il duplicato con esito diverso NON sovrascrive la prima dichiarazione" }

    val empty = buildScreenshotQaState(null, emptyList())
    check(!empty.complete && empty.passedCombinations == 0 && empty.declaredCombinations == 0 && empty.cases.all { it.missingCombinations.size == 4 }) { "vuoto onesto: ${empty.statusText}" }
    check(empty.statusText.contains("strumento non indicato")) { "vuoto: strumento mai presunto" }

    check(parseScreenshotResults(serializeScreenshotResults(allPassed())) == allPassed()) { "roundtrip risultati esatto" }
    check(parseScreenshotResults("home|font_normale|chiaro|PASSED\nboh|font_normale|chiaro|PASSED\nhome|font_enorme|chiaro|PASSED\nhome|font_normale|chiaro|BOH\nriga-corrotta\nhome|font_normale|scuro|FAILED") ==
        listOf(DeclaredScreenshotResult("home", "font_normale", "chiaro", ScreenshotOutcome.PASSED),
            DeclaredScreenshotResult("home", "font_normale", "scuro", ScreenshotOutcome.FAILED))) {
        "parse tollerante: sconosciuti/corrotti/esiti ignoti saltati, mai corretti ne' mappati" }
    check(parseScreenshotResults(null).isEmpty() && parseScreenshotResults("").isEmpty()) { "parse vuoto onesto" }
    check(parseDeclaredScreenshotTool(" paparazzi ") == "paparazzi" && parseDeclaredScreenshotTool("") == null && parseDeclaredScreenshotTool(null) == null) { "strumento: vuoto = NON dichiarato, mai presunto" }

    // --- Passo 179: stato schermata, operazioni dichiarate e store ---
    val uiFull = buildScreenshotQaUiState("paparazzi", allPassed())
    check(uiFull.qa.complete && !uiFull.screenshotRunnerConnected && uiFull.savedMessage == null) { "schermata: stato derivato dai soli dati dichiarati, runner reale dichiarato non collegato" }

    val sepTool = setDeclaredScreenshotTool("paparazzi", "robo|razzi")
    check(sepTool.tool == "paparazzi" && sepTool.reason != null) { "schermata: strumento con separatore rifiutato senza modifiche, mai riscritto" }
    val okTool = setDeclaredScreenshotTool(null, " Roborazzi ")
    check(okTool.tool == "Roborazzi" && okTool.reason == null) { "schermata: strumento dichiarato com'e' (normalizzazione e validazione nella build)" }
    val emptyTool = setDeclaredScreenshotTool("paparazzi", "  ")
    check(emptyTool.tool == null && emptyTool.reason == null) { "schermata: strumento vuoto = NON dichiarato, mai presunto" }

    val one = DeclaredScreenshotResult("home", "font_normale", "chiaro", ScreenshotOutcome.PASSED)
    val added = addDeclaredScreenshotResult(emptyList(), one)
    check(added.results == listOf(one) && added.reason == null) { "schermata: primo risultato dichiarato" }
    val dup = addDeclaredScreenshotResult(added.results, one.copy(outcome = ScreenshotOutcome.FAILED))
    check(dup.results == added.results && dup.reason != null) { "schermata: duplicato rifiutato senza modifiche, prima dichiarazione che vale" }
    val unk = addDeclaredScreenshotResult(added.results, DeclaredScreenshotResult("boh", "font_normale", "chiaro", ScreenshotOutcome.PASSED))
    check(unk.results == added.results && unk.reason != null) { "schermata: schermata sconosciuta rifiutata senza modifiche, mai mappata" }
    val unkFont = addDeclaredScreenshotResult(added.results, DeclaredScreenshotResult("home", "font_enorme", "chiaro", ScreenshotOutcome.PASSED))
    check(unkFont.results == added.results && unkFont.reason != null) { "schermata: font sconosciuto rifiutato senza modifiche" }
    val removed = removeDeclaredScreenshotResult(added.results, "home", "font_normale", "chiaro")
    check(removed.results.isEmpty() && removed.reason == null) { "schermata: rimozione di combinazione dichiarata" }
    val removeAbsent = removeDeclaredScreenshotResult(added.results, "login", "font_normale", "chiaro")
    check(removeAbsent.results == added.results && removeAbsent.reason != null) { "schermata: rimozione con assente rifiutata senza modifiche" }

    val mem = object : ScreenshotQaStore {
        var tool: String? = null; var results: String? = null
        override fun readToolRaw(): String? = tool
        override fun writeToolRaw(raw: String) { tool = raw }
        override fun readResultsRaw(): String? = results
        override fun writeResultsRaw(raw: String) { results = raw }
    }
    val persisted = persistScreenshotQaData(mem, "paparazzi", allPassed())
    check(persisted.qa.complete && persisted.savedMessage != null) { "schermata: salvataggio via store con stato completo" }
    val reloaded = buildScreenshotQaUiState(parseDeclaredScreenshotTool(mem.readToolRaw()), parseScreenshotResults(mem.readResultsRaw()))
    check(reloaded.qa.complete && reloaded.declaredResults == allPassed() && reloaded.declaredTool == "paparazzi") { "schermata: rilettura esatta via store" }

    println("ScreenshotQaScreenCheck OK: stato schermata con copertura derivata dai soli risultati dichiarati e runner reale dichiarato non collegato, strumento con separatore rifiutato senza modifiche, risultati con sconosciuto/duplicato rifiutati senza modifiche, rimozione con assente rifiutata, salvataggio via store con rilettura esatta")

    println("ScreenshotQaCheck OK: struttura 5 casi x 2 font x 2 temi = 20 combinazioni, copertura completa solo con strumento ammesso dichiarato (paparazzi/roborazzi) e 20/20 superate dichiarate, fallite mai convertite, mancanti mai presunte superate, sconosciuti/duplicati rifiutati conteggiati con prima dichiarazione che vale, strumento sconosciuto mai mappato, runner reale dichiarato non collegato, vuoto onesto, roundtrip e parse tollerante")
}
