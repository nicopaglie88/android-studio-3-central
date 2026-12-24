import it.evoluzione.evo4.ui.prove.*
/** Passo 478 (A): checklist estesa alle novita' 793-794 — 12 voci, dichiarazioni 784-791 gia' salvate restano valide, nuove voci NON verificate. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 12) { "voci attese 12: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-793-CHECKLIST") > ids.indexOf("NOV-791-DISTANZA")) { "793 dopo 791 in ordine checklist" }
    check(ids.indexOf("NOV-794-BARRA2") > ids.indexOf("NOV-793-CHECKLIST") && ids.indexOf("NOV-794-DIARIO") > ids.indexOf("NOV-794-BARRA2")) { "794 dopo 793 in ordine checklist" }
    check(RemoteNoveltiesChecklist.filter { it.release == "EVO4-794" }.size == 2) { "due voci per la 794 (barra 2, diario)" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-793-CHECKLIST" }.release == "EVO4-793") { "voce checklist in app ancorata alla 793" }
    // Dichiarazioni salvate PRIMA dell'estensione (solo voci 784-791) restano valide e canoniche.
    val legacy = parseRemoteNoveltiesVerified("NOV-791-DISTANZA\nNOV-784-LED")
    check(legacy == listOf("NOV-784-LED", "NOV-791-DISTANZA")) { "parse legacy in ordine checklist: $legacy" }
    val legacyState = buildRemoteNoveltiesState(legacy)
    check(legacyState.verifiedCount == 2 && !legacyState.allVerified && legacyState.statusText.contains("784-794") && legacyState.statusText.contains("2/12")) { "stato legacy onesto su 12 voci: ${legacyState.statusText}" }
    // Le nuove voci partono NON verificate: mai presunte dall'estensione.
    check(legacyState.verifiedIds.none { it.startsWith("NOV-793") || it.startsWith("NOV-794") }) { "nuove voci mai verificate per estensione" }
    val ser = serializeRemoteNoveltiesVerified(listOf("NOV-794-DIARIO", "NOV-784-LED"))
    check(ser == "NOV-784-LED\nNOV-794-DIARIO") { "serialize con nuove voci in ordine checklist: $ser" }
    check(parseRemoteNoveltiesVerified(ser) == listOf("NOV-784-LED", "NOV-794-DIARIO")) { "roundtrip stabile con nuove voci" }
    println("RemoteNovelties478Check OK")
}
