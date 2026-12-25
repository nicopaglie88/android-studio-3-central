import it.evoluzione.evo4.ui.prove.*

/** Lotto 588: checklist estesa alle novita' 872 (pacchetto Dashboard, lotti 582-584) e 873 (foto etichetta in chat, lotti 585/586; celle Dashboard toccabili, lotto 587) — 53 voci 784-878, nuove voci NON verificate, dichiarazioni salvate restano valide; piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 60) { "voci attese 57: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 60) { "id univoci" }
    check(ids.contains("NOV-880-KCAL-TOTALI-HC")) { "novita kcal totali HC presente: ${ids.last()}" }
    check(ids.indexOf("NOV-872-DASHBOARD") > ids.indexOf("NOV-859-CORPO-VISTA")) { "872 dopo 859" }
    check(ids.indexOf("NOV-873-ETICHETTA") > ids.indexOf("NOV-872-DASHBOARD")) { "873 etichetta dopo 872" }
    check(ids.indexOf("NOV-873-DASHBOARD-TAP") > ids.indexOf("NOV-873-ETICHETTA")) { "873 tap dopo etichetta" }
    check(ids.indexOf("NOV-878-BLE-DIRETTO") > ids.indexOf("NOV-876-DASHBOARD-DINAMICA")) { "878 BLE dopo 876" }
    val i872 = RemoteNoveltiesChecklist.single { it.itemId == "NOV-872-DASHBOARD" }
    check(i872.release == "EVO4-872" && i872.expected.contains("UNA facciata")) { "voce 872: $i872" }
    val iEt = RemoteNoveltiesChecklist.single { it.itemId == "NOV-873-ETICHETTA" }
    check(iEt.release == "EVO4-873+" && iEt.expected.contains("mai il testo grezzo")) { "voce etichetta: $iEt" }
    val iTap = RemoteNoveltiesChecklist.single { it.itemId == "NOV-873-DASHBOARD-TAP" }
    check(iTap.release == "EVO4-873+" && iTap.expected.contains("Misura")) { "voce tap: $iTap" }
    val legacy = parseRemoteNoveltiesVerified("NOV-859-CORPO-VISTA\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/60")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-872") || it.startsWith("NOV-873") || it.startsWith("NOV-878") || it.startsWith("NOV-879") }) { "nuove voci mai verificate per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("60 voci") }) { "piano prove a 60 voci 784-878" }
    check(allAssertions.any { it.contains("NOV-872-DASHBOARD") && it.contains("NOV-873-ETICHETTA") && it.contains("NOV-873-DASHBOARD-TAP") && it.contains("NOV-878-BLE-DIRETTO") }) { "piano prove cita le novita' 872/873" }
    check(allAssertions.any { it.contains("NOV-879-SESSIONE") && it.contains("NOV-879-AGGIORNAMENTO") }) { "piano prove cita le novita' 879" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties588Check OK")
}
