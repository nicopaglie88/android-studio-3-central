import it.evoluzione.evo4.ui.prove.*
/** Lotto 564: checklist estesa alle novita' 858 (selettore data, lotto 562) e 859 (CORPO in vista passata, lotto 563) — 53 voci 784-878, nuove voci NON verificate, dichiarazioni salvate restano valide; piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 60) { "voci attese 50: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 60) { "id univoci" }
    check(ids[ids.size - 11] == "NOV-859-CORPO-VISTA") { "novita' corpo-vista in coda: ${ids.last()}" }
    check(ids.indexOf("NOV-858-DATA-TORNA") > ids.indexOf("NOV-857-HOME-GIORNO")) { "858 dopo 857" }
    check(ids.indexOf("NOV-859-CORPO-VISTA") > ids.indexOf("NOV-858-DATA-TORNA")) { "859 dopo 858" }
    val i858 = RemoteNoveltiesChecklist.single { it.itemId == "NOV-858-DATA-TORNA" }
    check(i858.release == "EVO4-858+" && i858.expected.contains("Torna a oggi")) { "voce 858: $i858" }
    val i859 = RemoteNoveltiesChecklist.single { it.itemId == "NOV-859-CORPO-VISTA" }
    check(i859.release == "EVO4-859+" && i859.expected.contains("fino a quel giorno")) { "voce 859: $i859" }
    val legacy = parseRemoteNoveltiesVerified("NOV-857-HOME-GIORNO\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/60")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-858") || it.startsWith("NOV-859") }) { "nuove voci mai verificate per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("60 voci") }) { "piano prove a 53 voci 784-878" }
    check(allAssertions.any { it.contains("NOV-858-DATA-TORNA") && it.contains("NOV-859-CORPO-VISTA") }) { "piano prove cita le novita' 858/859" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties564Check OK")
}
