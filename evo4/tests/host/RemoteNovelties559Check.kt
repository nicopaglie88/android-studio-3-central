import it.evoluzione.evo4.ui.prove.*
/** Lotto 559: checklist estesa alla novita' 856 (lotto 558, CORPO da Neon con sessione rinnovata a ogni lettura) — 53 voci 784-873, nuova voce NON verificata, dichiarazioni salvate restano valide; piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 53) { "voci attese 47: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 53) { "id univoci" }
    check(ids[ids.size - 7] == "NOV-856-CORPO-NEON") { "novita' corpo in coda: ${ids.last()}" }
    check(ids.indexOf("NOV-856-CORPO-NEON") > ids.indexOf("NOV-853-PROFILO-BOZZA")) { "856 dopo 853" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-856-CORPO-NEON" }
    check(item.release == "EVO4-856+") { "release preparata: ${item.release}" }
    check(item.expected.contains("sessione")) { "atteso sessione a ogni giro: ${item.expected}" }
    val legacy = parseRemoteNoveltiesVerified("NOV-853-PROFILO-BOZZA\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-873") && st.statusText.contains("2/53")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-856") }) { "nuova voce mai verificata per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-873") && it.contains("53 voci") }) { "piano prove a 53 voci 784-873" }
    check(allAssertions.any { it.contains("NOV-856-CORPO-NEON") }) { "piano prove cita la novita' 856" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties559Check OK")
}
