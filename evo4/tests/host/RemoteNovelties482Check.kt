import it.evoluzione.evo4.ui.prove.*
/** Passo 482 (A): checklist estesa alla novita' 799 — 15 voci, dichiarazioni 784-798 gia' salvate restano valide, nuova voce NON verificata. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 15) { "voci attese 15: ${RemoteNoveltiesChecklist.size}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-799-ESTENSIONE" }
    check(item.release == "EVO4-799") { "voce ancorata alla release 799" }
    check(item.title.contains("15 voci") && item.whatToCheck.contains("Checklist verifica remota")) { "voce 799 descrive l'estensione della checklist" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-799-ESTENSIONE") > ids.indexOf("NOV-798-AGGIORNA-HOME")) { "799 dopo 798 in ordine checklist" }
    val legacy = parseRemoteNoveltiesVerified("NOV-798-AGGIORNA-HOME\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-798-AGGIORNA-HOME")) { "parse legacy in ordine checklist: $legacy" }
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-799") && st.statusText.contains("2/15")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-799-ESTENSIONE" }) { "nuova voce mai verificata per estensione" }
    println("RemoteNovelties482Check OK")
}
