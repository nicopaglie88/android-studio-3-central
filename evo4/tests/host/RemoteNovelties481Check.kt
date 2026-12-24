import it.evoluzione.evo4.ui.prove.*
/** Passo 481 (A): checklist estesa alla novita' 798 — 14 voci, dichiarazioni 784-797 gia' salvate restano valide, nuova voce NON verificata. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 14) { "voci attese 14: ${RemoteNoveltiesChecklist.size}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-798-AGGIORNA-HOME" }
    check(item.release == "EVO4-798") { "voce ancorata alla release 798" }
    check(item.title.contains("Home") && item.whatToCheck.contains("Sync non collegata")) { "voce 798 descrive la riga Aggiorna in Home" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-798-AGGIORNA-HOME") > ids.indexOf("NOV-797-AGGIORNA")) { "798 dopo 797 in ordine checklist" }
    val legacy = parseRemoteNoveltiesVerified("NOV-797-AGGIORNA\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-797-AGGIORNA")) { "parse legacy in ordine checklist: $legacy" }
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-798") && st.statusText.contains("2/14")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-798-AGGIORNA-HOME" }) { "nuova voce mai verificata per estensione" }
    println("RemoteNovelties481Check OK")
}
