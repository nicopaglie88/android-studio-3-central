import it.evoluzione.evo4.ui.prove.*
/** Lotto 512: checklist estesa alle novita' 825 (lotti 510/511, innesco storico CORPO) — 44 voci, nuove voci NON verificate. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 46) { "voci attese 25: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-825-AGGIORNA-STORICO") > ids.indexOf("NOV-CORPO-STORICO")) { "825 aggiorna dopo corpo storico" }
    check(ids.indexOf("NOV-825-HOME-AUTOSYNC") > ids.indexOf("NOV-825-AGGIORNA-STORICO")) { "autosync dopo aggiorna-storico" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-825-AGGIORNA-STORICO" }.expected.contains("si ricarica da sola")) { "atteso 825 ricarica Home" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-825-AGGIORNA-STORICO" }.expected.contains("31,7%")) { "atteso 825 valori reali 15/12" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-825-HOME-AUTOSYNC" }.expected.contains("una sola volta")) { "atteso autosync una volta per sessione" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-825-HOME-AUTOSYNC" }.expected.contains("entro 7 giorni")) { "atteso autosync soglia 7 giorni" }
    val legacy = parseRemoteNoveltiesVerified("NOV-812-HC\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-853") && st.statusText.contains("2/46")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-825") }) { "nuove voci 825 mai verificate per estensione" }
    println("RemoteNovelties512Check OK")
}
