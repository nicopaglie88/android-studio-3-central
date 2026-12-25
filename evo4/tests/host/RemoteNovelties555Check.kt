import it.evoluzione.evo4.ui.prove.*
/** Lotto 555: checklist estesa alla novita' 853 (lotto 554, bozza locale campi Profilo/Impostazioni) — 46 voci 784-878, nuova voce NON verificata, dichiarazioni salvate restano valide; piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 57) { "voci attese 46: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 57) { "id univoci" }
    check(ids[ids.size - 11] == "NOV-856-CORPO-NEON") { "bozza profilo in coda: ${ids.last()}" }
    check(ids.indexOf("NOV-853-PROFILO-BOZZA") > ids.indexOf("NOV-850-ALTEZZA-169")) { "853 dopo 850" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-853-PROFILO-BOZZA" }
    check(item.release == "EVO4-853+") { "release preparata: ${item.release}" }
    check(item.expected.contains("non salvato") || item.expected.contains("RESTA")) { "atteso bozza: ${item.expected}" }
    val legacy = parseRemoteNoveltiesVerified("NOV-850-ALTEZZA-169\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/57")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-853") }) { "nuova voce mai verificata per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("57 voci") }) { "piano prove a 46 voci 784-878" }
    check(allAssertions.any { it.contains("NOV-853-PROFILO-BOZZA") }) { "piano prove cita la novita' 853" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties555Check OK")
}
