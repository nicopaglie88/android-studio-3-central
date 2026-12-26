import it.evoluzione.evo4.ui.prove.*
/** Lotto 561: checklist estesa alla novita' 857 (lotto 560, Home: solo CORPO usa l'ultimo valore, le altre sezioni mostrano solo il giorno in vista) — 53 voci 784-878, nuova voce NON verificata, dichiarazioni salvate restano valide; piano prove aggiornato. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 62) { "voci attese 48: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 62) { "id univoci" }
    check(ids[ids.size - 15] == "NOV-857-HOME-GIORNO") { "novita' home-giorno in coda: ${ids.last()}" }
    check(ids.indexOf("NOV-857-HOME-GIORNO") > ids.indexOf("NOV-856-CORPO-NEON")) { "857 dopo 856" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-857-HOME-GIORNO" }
    check(item.release == "EVO4-857+") { "release preparata: ${item.release}" }
    check(item.expected.contains("giorno in vista") || item.expected.contains("giorno senza allenamento")) { "atteso giorno in vista: ${item.expected}" }
    val legacy = parseRemoteNoveltiesVerified("NOV-856-CORPO-NEON\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/62")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-857") }) { "nuova voce mai verificata per estensione" }
    val allAssertions = EmulatorTestPlan.flatMap { it.assertions }
    check(allAssertions.any { it.contains("784-878") && it.contains("62 voci") }) { "piano prove a 53 voci 784-878" }
    check(allAssertions.any { it.contains("NOV-857-HOME-GIORNO") }) { "piano prove cita la novita' 857" }
    check(buildEmulatorPlanCoverage().complete) { "copertura piano completa" }
    println("RemoteNovelties561Check OK")
}
