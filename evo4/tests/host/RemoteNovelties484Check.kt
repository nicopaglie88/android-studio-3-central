import it.evoluzione.evo4.ui.prove.*
/** Passo 484 (B): checklist estesa alla novita' 802 (nuovo layout Diario) — 18 voci, dichiarazioni legacy valide, nuova voce NON verificata. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 47) { "voci attese 17: ${RemoteNoveltiesChecklist.size}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-802-DIARIO6" }
    check(item.release == "EVO4-802") { "voce ancorata alla release 802" }
    check(item.expected.contains("sei pasti") && item.expected.contains("Postworkout")) { "voce 802 descrive il nuovo Diario" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-802-DIARIO6") > ids.indexOf("NOV-801-CHAT-DIARIO")) { "802 dopo 801 in ordine checklist" }
    val legacy = parseRemoteNoveltiesVerified("NOV-801-CHAT-DIARIO\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-801-CHAT-DIARIO")) { "parse legacy in ordine checklist: $legacy" }
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-856") && st.statusText.contains("2/47")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-802-DIARIO6" }) { "nuova voce mai verificata per estensione" }
    println("RemoteNovelties484Check OK")
}
