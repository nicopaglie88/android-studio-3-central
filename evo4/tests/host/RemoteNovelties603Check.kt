import it.evoluzione.evo4.ui.prove.*

/** Lotto 603: checklist verifica remota estesa a 60 voci con NOV-880-KCAL-TOTALI-HC (lotto 602); la nuova voce parte NON verificata, le dichiarazioni salvate restano valide, piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 62) { "voci attese 58: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 62) { "id univoci" }
    check(ids.contains("NOV-880-KCAL-TOTALI-HC")) { "kcal totali HC presente: ${ids.last()}" }
    check(ids.indexOf("NOV-880-KCAL-TOTALI-HC") > ids.indexOf("NOV-879-AGGIORNAMENTO")) { "880 dopo 879" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-880-KCAL-TOTALI-HC" }
    check(item.release == "EVO4-881+" && item.expected.contains("Health Connect") && item.expected.contains("riserva")) {
        "voce 880: $item"
    }
    val legacy = parseRemoteNoveltiesVerified("NOV-859-CORPO-VISTA\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("2/62")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-880-KCAL-TOTALI-HC" }) { "voce 880 mai verificata per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("62 voci") }) { "piano prove a 60 voci" }
    check(allAssertions.any { it.contains("NOV-880-KCAL-TOTALI-HC") }) { "piano prove cita NOV-880" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties603Check OK")
}
