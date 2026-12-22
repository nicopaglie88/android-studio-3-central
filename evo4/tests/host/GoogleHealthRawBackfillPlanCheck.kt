import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawBackfillPlanner
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport

/**
 * Verifica host piano completamento grezzi (passo 252): completo
 * solo a copertura piena del piano, assenti e fuori finestra
 * distinti, solo-archivio mai nel piano, piano dichiarato mai
 * eseguito, archivio vuoto = tutti assenti.
 */
fun main() {
    val date = "2026-12-18"
    val rowsJson = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"total-calories","point_key":"rollup:2026-12-18","payload":{"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"totalCalories":{"countSum":"2500"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val build = GoogleHealthRawImport.build(rowsJson, listOf(date))
    val plan = GoogleHealthRawBackfillPlanner.plan(build)
    check(!plan.isComplete) { "parziale mai completo" }
    check(plan.presentTypes == listOf("steps")) { "presenti: ${plan.presentTypes}" }
    check(plan.missingTypes == listOf("distance", "floors", "sleep", "daily-resting-heart-rate",
        "weight", "daily-oxygen-saturation", "daily-heart-rate-variability")) { "assenti in ordine di piano: ${plan.missingTypes}" }
    check(plan.outOfWindowTypes.isEmpty()) { "nessun fuori finestra qui" }
    check("total-calories" !in plan.typesToRefetch) { "solo-archivio mai nel piano" }
    val text = GoogleHealthRawBackfillPlanner.planText(build)
    check(text.contains("piano dichiarato, non eseguito")) { "piano mai spacciato per eseguito: $text" }
    check(text.contains("assenti: distance")) { "testo assenti: $text" }

    // Fuori finestra: stesse righe, giorno diverso richiesto.
    val other = GoogleHealthRawImport.build(rowsJson, listOf("2026-12-19"))
    val otherPlan = GoogleHealthRawBackfillPlanner.plan(other)
    check(otherPlan.outOfWindowTypes == listOf("steps")) { "fuori finestra distinto: ${otherPlan.outOfWindowTypes}" }
    check("steps" in otherPlan.typesToRefetch && "steps" !in otherPlan.missingTypes) {
        "fuori finestra da rileggere, non assente" }

    // Vuoto: tutti assenti, nessuno presente, mai completo.
    val emptyPlan = GoogleHealthRawBackfillPlanner.plan(GoogleHealthRawImport.build("[]", listOf(date)))
    check(!emptyPlan.isComplete && emptyPlan.presentTypes.isEmpty() && emptyPlan.missingTypes.size == 8) {
        "vuoto: 8 assenti, mai completo" }

    println("GoogleHealthRawBackfillPlanCheck OK: completo solo a copertura piena, assenti/fuori finestra distinti in ordine di piano, solo-archivio escluso, piano dichiarato non eseguito, vuoto mai completo")
}
