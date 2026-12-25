import it.evoluzione.evo4.ui.prove.*
/** Passo 492: checklist estesa alla novita' 812 (permessi Health Connect) — 19 voci, dichiarazioni legacy valide, nuova voce NON verificata. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 45) { "voci attese 19: ${RemoteNoveltiesChecklist.size}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-812-HC" }
    check(item.release == "EVO4-812" && item.title.contains("Health Connect")) { "voce 812 errata: $item" }
    check(item.expected.contains("COMPARE")) { "atteso 812 senza schermata di sistema: ${item.expected}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-812-HC") > ids.indexOf("NOV-804-DIARIO-INPUT")) { "812 dopo 804 in ordine checklist" }
    val legacy = parseRemoteNoveltiesVerified("NOV-804-DIARIO-INPUT\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-804-DIARIO-INPUT")) { "parse legacy in ordine checklist: $legacy" }
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-850") && st.statusText.contains("2/45")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it == "NOV-812-HC" }) { "nuova voce mai verificata per estensione" }
    println("RemoteNovelties492Check OK")
}
