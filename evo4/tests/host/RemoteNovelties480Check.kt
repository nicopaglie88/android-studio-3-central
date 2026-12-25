import it.evoluzione.evo4.ui.prove.*
/** Passo 480 (B): checklist estesa alla novita' 797 — 13 voci, dichiarazioni 784-794 gia' salvate restano valide, nuova voce NON verificata. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 50) { "voci attese 13: ${RemoteNoveltiesChecklist.size}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-797-AGGIORNA" }
    check(item.release == "EVO4-797") { "voce ancorata alla release 797" }
    val legacy = parseRemoteNoveltiesVerified("NOV-794-DIARIO\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-794-DIARIO")) { "parse legacy in ordine checklist: $legacy" }
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-859") && st.statusText.contains("2/50")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-797-AGGIORNA" }) { "nuova voce mai verificata per estensione" }
    println("RemoteNovelties480Check OK")
}
