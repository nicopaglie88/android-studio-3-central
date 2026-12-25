import it.evoluzione.evo4.ui.prove.*

/** Lotto 588: checklist estesa alle novita' 872 (pacchetto Dashboard, lotti 582-584) e 873 (foto etichetta in chat, lotti 585/586; celle Dashboard toccabili, lotto 587) — 53 voci 784-873, nuove voci NON verificate, dichiarazioni salvate restano valide; piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 53) { "voci attese 53: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 53) { "id univoci" }
    check(ids.last() == "NOV-873-DASHBOARD-TAP") { "novita' tap in coda: ${ids.last()}" }
    check(ids.indexOf("NOV-872-DASHBOARD") > ids.indexOf("NOV-859-CORPO-VISTA")) { "872 dopo 859" }
    check(ids.indexOf("NOV-873-ETICHETTA") > ids.indexOf("NOV-872-DASHBOARD")) { "873 etichetta dopo 872" }
    check(ids.indexOf("NOV-873-DASHBOARD-TAP") > ids.indexOf("NOV-873-ETICHETTA")) { "873 tap dopo etichetta" }
    val i872 = RemoteNoveltiesChecklist.single { it.itemId == "NOV-872-DASHBOARD" }
    check(i872.release == "EVO4-872" && i872.expected.contains("UNA facciata")) { "voce 872: $i872" }
    val iEt = RemoteNoveltiesChecklist.single { it.itemId == "NOV-873-ETICHETTA" }
    check(iEt.release == "EVO4-873+" && iEt.expected.contains("mai il testo grezzo")) { "voce etichetta: $iEt" }
    val iTap = RemoteNoveltiesChecklist.single { it.itemId == "NOV-873-DASHBOARD-TAP" }
    check(iTap.release == "EVO4-873+" && iTap.expected.contains("Misura")) { "voce tap: $iTap" }
    val legacy = parseRemoteNoveltiesVerified("NOV-859-CORPO-VISTA\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-873") && st.statusText.contains("2/53")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-872") || it.startsWith("NOV-873") }) { "nuove voci mai verificate per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-873") && it.contains("53 voci") }) { "piano prove a 53 voci 784-873" }
    check(allAssertions.any { it.contains("NOV-872-DASHBOARD") && it.contains("NOV-873-ETICHETTA") && it.contains("NOV-873-DASHBOARD-TAP") }) { "piano prove cita le novita' 872/873" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties588Check OK")
}
