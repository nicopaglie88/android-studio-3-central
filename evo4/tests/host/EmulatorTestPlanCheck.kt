import it.evoluzione.evo4.ui.prove.EmulatorPreparationIds
import it.evoluzione.evo4.ui.prove.EmulatorTestPlan
import it.evoluzione.evo4.ui.prove.buildEmulatorPreparationState
import it.evoluzione.evo4.ui.prove.emulatorTestPlanText

fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Piano: 5 scenari ancorati, id stabili e unici, contenuti non vuoti.
    check(EmulatorTestPlan.size == 11, "scenari != 11")
    check(EmulatorTestPlan.map { it.id }.distinct().size == 11, "id scenari duplicati")
    check(EmulatorTestPlan.map { it.id }.toSet() == setOf("install_over", "avvio", "schermate_chiave", "widget", "screenshot_schermate", "etichette_barra", "versione_visibile", "impostazioni_riorganizzate", "analisi_mattino", "ocr_import", "ocr_etichetta_import"), "id scenari inattesi")
    val shots = EmulatorTestPlan.first { it.id == "screenshot_schermate" }
    check(shots.artifactIds.toSet() == setOf("screenshot_oggi", "screenshot_allenamento", "screenshot_diario", "screenshot_altro", "screenshot_evoluzione"), "artefatti screenshot inattesi")
    check(shots.assertions.none { it.contains("collaudo automatico di grafica") && !it.contains("mai") }, "screenshot spacciati per collaudo grafico")
    for (s in EmulatorTestPlan) {
        check(s.steps.isNotEmpty() && s.assertions.isNotEmpty() && s.artifactIds.isNotEmpty(), "scenario vuoto: ${s.id}")
    }
    check(EmulatorTestPlan.first { it.id == "widget" }.assertions.any { it.contains("EvoWidgetProvider") }, "widget senza provider")

    // Stato vuoto: nulla pronto, preparazione incompleta.
    val empty = buildEmulatorPreparationState(emptyList())
    check(!empty.readyToRun && !empty.preparationComplete, "vuoto pronto?")
    check(empty.missingIds == EmulatorPreparationIds, "vuoto: mancano tutte")
    check(empty.rejectedCount == 0, "vuoto: rifiuti?")

    // Preparazione completa (senza attivazione): completa ma NON pronta a girare.
    val prep = buildEmulatorPreparationState(listOf("logica_piano", "test_strumentati", "bozza_workflow"))
    check(prep.preparationComplete, "preparazione non completa")
    check(!prep.readyToRun, "senza attivazione non deve girare")
    check(prep.missingIds == listOf("attivazione_workflow"), "manca solo attivazione")

    // L'attivazione dichiarata dalla preparazione e' rifiutata, mai accettata.
    val cheat = buildEmulatorPreparationState(listOf("logica_piano", "test_strumentati", "bozza_workflow", "attivazione_workflow"))
    check(!cheat.readyToRun, "attivazione auto-dichiarata accettata!")
    check(cheat.rejectedCount == 1, "attivazione non conteggiata come rifiuto")
    check(cheat.declaredIds.none { it == "attivazione_workflow" }, "attivazione tra le dichiarate")

    // Sconosciuti e duplicati rifiutati e conteggiati.
    val junk = buildEmulatorPreparationState(listOf("logica_piano", "logica_piano", "altro_id"))
    check(junk.rejectedCount == 2, "rifiuti junk != 2: ${junk.rejectedCount}")
    check(junk.declaredIds == listOf("logica_piano"), "junk dichiarate")

    // Testo: dichiara preparazione e attivazione non fatta.
    val text = emulatorTestPlanText()
    check(text.contains("SOLO PREPARAZIONE"), "testo senza etichetta preparazione")
    check(text.contains("NON fatta"), "testo senza attivazione non fatta")
    check(text.contains("install_over"), "testo senza install_over")

    println("EmulatorTestPlanCheck OK")
}
