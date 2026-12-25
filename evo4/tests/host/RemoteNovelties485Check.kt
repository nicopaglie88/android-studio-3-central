import it.evoluzione.evo4.ui.prove.*
/** Passo 485 (B): checklist estesa alla novita' 804 (ingressi Diario a un tap) — 18 voci, dichiarazioni legacy valide, nuova voce NON verificata. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 37) { "voci attese 18: ${RemoteNoveltiesChecklist.size}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-804-DIARIO-INPUT" }
    check(item.release == "EVO4-804") { "voce ancorata alla release 803" }
    check(item.expected.contains("UN TAP") && item.expected.contains("Microfono")) { "voce 803 descrive gli ingressi a un tap" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-804-DIARIO-INPUT") > ids.indexOf("NOV-802-DIARIO6")) { "803 dopo 802 in ordine checklist" }
    val legacy = parseRemoteNoveltiesVerified("NOV-802-DIARIO6\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-802-DIARIO6")) { "parse legacy in ordine checklist: $legacy" }
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-840") && st.statusText.contains("2/37")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-804-DIARIO-INPUT" }) { "nuova voce mai verificata per estensione" }
    println("RemoteNovelties485Check OK")
}
