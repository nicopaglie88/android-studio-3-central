import it.evoluzione.evo4.ui.prove.*
/** Lotto 537: checklist estesa alle novita' 838 (531/532), 839 (533/534) e 840 (535/536) — 44 voci, nuove voci NON verificate, dichiarazioni salvate restano valide. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 47) { "voci attese 37: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 47) { "id univoci" }
    check(ids.indexOf("NOV-838-NOME-SCHEDA") > ids.indexOf("NOV-835-TEORICA")) { "838 dopo 835" }
    check(ids.indexOf("NOV-839-ELIMINA-SCHEDA") > ids.indexOf("NOV-838-MONITORAGGIO")) { "ordine 839" }
    check(ids.indexOf("NOV-840-SCHEDA-DETTAGLIO") > ids.indexOf("NOV-840-PESI-SCELTA")) { "dettaglio scheda dopo scelta PESI (coda estesa dal lotto 541)" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-838-NOME-SCHEDA" }.expected.contains("nome del file scelto")) { "atteso nome scheda" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-838-MONITORAGGIO" }.expected.contains("NON si chiude")) { "atteso monitoraggio senza crash" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-839-ELIMINA-SCHEDA" }.expected.contains("4/30")) { "atteso conteggi per scheda" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-839-DATA-DIARIO" }.expected.contains("mostra OGGI")) { "atteso data Diario" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-840-PESI-SCELTA" }.expected.contains("Sessione libera")) { "atteso scelta PESI" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-840-SCHEDA-DETTAGLIO" }.expected.contains("pausa in secondi")) { "atteso dettaglio scheda" }
    val legacy = parseRemoteNoveltiesVerified("NOV-835-TEORICA\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-856") && st.statusText.contains("2/47")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-838") || it.startsWith("NOV-839") || it.startsWith("NOV-840") }) { "nuove voci mai verificate per estensione" }
    val empty = buildRemoteNoveltiesState(emptyList())
    check(empty.verifiedCount == 0 && !empty.allVerified && empty.statusText.contains("47 voci")) { "stato vuoto onesto: ${empty.statusText}" }
    println("RemoteNovelties537Check OK")
}
