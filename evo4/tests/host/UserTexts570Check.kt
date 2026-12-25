import it.evoluzione.evo4.ui.dimagrimento.WeightPoint
import it.evoluzione.evo4.ui.dimagrimento.buildWeightLossState
import it.evoluzione.evo4.ui.formule.DeclaredCoefficient
import it.evoluzione.evo4.ui.formule.DeltaPreviewInputs
import it.evoluzione.evo4.ui.formule.buildFormulasState

/**
 * Lotto 570 (audit A11 residuo): i testi visibili di Formule e
 * Dimagrimento usano linguaggio da utente: niente formule interne
 * «NON dichiarato, mai presunto» nei testi di stato e nei motivi di
 * blocco; conteggi, anteprima e ritmo restano identici.
 */
fun main() {
    val baseline = listOf(
        DeclaredCoefficient("kcal_1000_passi", 40.0),
        DeclaredCoefficient("kcal_minuto_cardio", 8.0),
        DeclaredCoefficient("aggiustamento_fabbisogno", 0.0),
    )
    val inputs = DeltaPreviewInputs(2000.0, 1800.0, 8000, 30)

    val empty = buildFormulasState(emptyList(), emptyList(), inputs)
    check(empty.coefficients.all { it.statusText.contains("non impostati") || it.statusText.contains("non impostata") || it.statusText.contains("non impostato") }) {
        "formule vuote in linguaggio utente: ${empty.coefficients.map { it.statusText }}"
    }
    check(!empty.statusText.contains("mai presunt") && !empty.statusText.contains("NON dichiarat")) {
        "formule: nessuna formula interna nel testo visibile: ${empty.statusText}"
    }
    check(empty.previewBlockedReason!!.contains("l'anteprima richiede tutti i coefficienti")) {
        "formule: motivo di blocco in chiaro: ${empty.previewBlockedReason}"
    }

    val noInputs = buildFormulasState(baseline, baseline, null)
    check(noInputs.previewBlockedReason == "dati del giorno mancanti: nessuna anteprima") {
        "formule senza dati del giorno: ${noInputs.previewBlockedReason}"
    }

    val single = buildWeightLossState(listOf(WeightPoint("2026-12-06", 84.0, null)), emptyList(), 80.0, emptyList())
    check(single.rateReason == "ritmo non calcolabile: serve almeno un secondo peso in una data diversa") {
        "dimagrimento, singolo peso in linguaggio utente: ${single.rateReason}"
    }
    val none = buildWeightLossState(emptyList(), emptyList(), null, emptyList())
    check(none.rateReason == "ritmo non calcolabile: nessun peso valido") {
        "dimagrimento senza pesi in linguaggio utente: ${none.rateReason}"
    }
    println("UserTexts570Check OK")
}
