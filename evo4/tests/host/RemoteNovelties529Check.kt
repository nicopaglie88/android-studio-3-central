import it.evoluzione.evo4.ui.prove.*
/** Lotti 529/530: checklist estesa alle novita' 826/835 e scelta giorno (527/528) — 44 voci, nuove voci NON verificate; piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 57) { "voci attese 31: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 57) { "id univoci" }
    check(ids.indexOf("NOV-826-RINNOVO") > ids.indexOf("NOV-825-HOME-AUTOSYNC")) { "826 dopo 825" }
    check(ids.indexOf("NOV-835-PDF-VERI") > ids.indexOf("NOV-835-DATA-HOME")) { "ordine 835" }
    check(ids.indexOf("NOV-835-TEORICA") > ids.indexOf("NOV-835-PDF-VERI")) { "teorica dopo PDF veri (estesa dal lotto 537)" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-826-RINNOVO" }.expected.contains("rinnovo automatico")) { "atteso rinnovo" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-826-MONITORAGGIO" }.expected.contains("attivo da solo")) { "atteso monitoraggio" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-826-LED-VALORE" }.expected.contains("mai verde")) { "atteso LED N/D" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-835-DATA-HOME" }.expected.contains("mostra OGGI")) { "atteso data Home" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-835-PDF-VERI" }.expected.contains("4 giornate e 30 esercizi")) { "atteso PDF veri" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-835-TEORICA" }.expected.contains("giornata scelta")) { "atteso teorica scelta" }
    val legacy = parseRemoteNoveltiesVerified("NOV-812-HC\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/57")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-826") || it.startsWith("NOV-835") }) { "nuove voci mai verificate per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("57 voci") }) { "piano prove aggiornato a 44 voci 784-878" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties529Check OK")
}
