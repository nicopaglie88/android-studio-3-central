import it.evoluzione.evo4.ui.prove.*
/** Lotto 541: checklist estesa alle novita' 841 (539/540) — 44 voci, nuove voci NON verificate, dichiarazioni salvate restano valide. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 58) { "voci attese 40: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 58) { "id univoci" }
    check(ids.indexOf("NOV-841-ELIMINA-SEDUTA") > ids.indexOf("NOV-840-SCHEDA-DETTAGLIO")) { "841 dopo 840" }
    check(ids.indexOf("NOV-846-FGS-GUARDIA") > ids.indexOf("NOV-841-PESO-DIRETTO")) { "peso diretto non piu in coda (estesa dal lotto 548)" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-841-ELIMINA-SEDUTA" }.expected.contains("propagata")) { "atteso propagazione seduta" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-841-ELIMINAZIONI-SCHEDE" }.expected.contains("dalla lista")) { "atteso elimina in lista" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-841-PESO-DIRETTO" }.expected.contains("ripetizioni invariate")) { "atteso peso diretto" }
    val legacy = parseRemoteNoveltiesVerified("NOV-840-PESI-SCELTA\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/58")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-841") }) { "nuove voci mai verificate per estensione" }
    val empty = buildRemoteNoveltiesState(emptyList())
    check(empty.verifiedCount == 0 && !empty.allVerified && empty.statusText.contains("58 voci")) { "stato vuoto onesto: ${empty.statusText}" }
    println("RemoteNovelties541Check OK")
}
