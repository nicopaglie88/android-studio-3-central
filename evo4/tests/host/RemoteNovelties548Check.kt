import it.evoluzione.evo4.ui.prove.*
/** Lotto 548: checklist estesa alle novita' 846 (lotto 544) e 848 (lotti 545/546/547) — 44 voci, nuove voci NON verificate, dichiarazioni salvate restano valide. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 55) { "voci attese 44: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 55) { "id univoci" }
    check(ids.indexOf("NOV-846-FGS-GUARDIA") > ids.indexOf("NOV-841-PESO-DIRETTO")) { "846 dopo 841" }
    check(ids.indexOf("NOV-848-HOME-MOTORE") > ids.indexOf("NOV-848-KATCH-VITA")) { "home motore dopo katch/vita" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-846-FGS-GUARDIA" }.expected.contains("restart_pending")) { "atteso rinvio FGS" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-848-PDF-DEDUP" }.expected.contains("4 giornate e 30 esercizi")) { "atteso dedup PDF" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-848-KATCH-VITA" }.expected.contains("mai precompilata")) { "atteso vita mai precompilata" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-848-HOME-MOTORE" }.expected.contains("Delta: presunto")) { "atteso delta diario" }
    val legacy = parseRemoteNoveltiesVerified("NOV-841-PESO-DIRETTO\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/55")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-846") || it.startsWith("NOV-848") }) { "nuove voci mai verificate per estensione" }
    val empty = buildRemoteNoveltiesState(emptyList())
    check(empty.verifiedCount == 0 && !empty.allVerified && empty.statusText.contains("55 voci")) { "stato vuoto onesto: ${empty.statusText}" }
    println("RemoteNovelties548Check OK")
}
