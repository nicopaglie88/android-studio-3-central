import it.evoluzione.evo4.ui.prove.*
/** Passo 483 (B): checklist estesa alla novita' 801 (chat alimenti nel Diario subito visibile) — 18 voci, dichiarazioni 784-799 gia' salvate restano valide, nuova voce NON verificata. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 62) { "voci attese 16: ${RemoteNoveltiesChecklist.size}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-801-CHAT-DIARIO" }
    check(item.release == "EVO4-801") { "voce ancorata alla release 801" }
    check(item.whatToCheck.contains("Diario") && item.expected.contains("SUBITO")) { "voce 801 descrive la card chat visibile subito" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-801-CHAT-DIARIO") > ids.indexOf("NOV-799-ESTENSIONE")) { "801 dopo 799 in ordine checklist" }
    val legacy = parseRemoteNoveltiesVerified("NOV-799-ESTENSIONE\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-799-ESTENSIONE")) { "parse legacy in ordine checklist: $legacy" }
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/62")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-801-CHAT-DIARIO" }) { "nuova voce mai verificata per estensione" }
    println("RemoteNovelties483Check OK")
}
