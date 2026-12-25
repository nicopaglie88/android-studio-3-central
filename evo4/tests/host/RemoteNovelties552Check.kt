import it.evoluzione.evo4.ui.prove.*
/** Lotto 552: checklist estesa alla novita' 850 (lotto 550, altezza 169 precompilata) — 45 voci, nuova voce NON verificata, dichiarazioni salvate restano valide. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 45) { "voci attese 45: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 45) { "id univoci" }
    check(ids.indexOf("NOV-850-ALTEZZA-169") > ids.indexOf("NOV-848-HOME-MOTORE")) { "850 dopo 848" }
    check(ids.last() == "NOV-850-ALTEZZA-169") { "altezza 169 in coda: ${ids.last()}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-850-ALTEZZA-169" }
    check(item.expected.contains("169")) { "atteso 169" }
    check(item.expected.contains("mai sovrascritto")) { "atteso mai sovrascritto" }
    check(item.expected.contains("non viene riprecompilato")) { "atteso svuotamento persistito" }
    check(item.release == "EVO4-850+") { "release preparata: ${item.release}" }
    val legacy = parseRemoteNoveltiesVerified("NOV-848-HOME-MOTORE\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-850") && st.statusText.contains("2/45")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-850") }) { "nuova voce mai verificata per estensione" }
    val empty = buildRemoteNoveltiesState(emptyList())
    check(empty.verifiedCount == 0 && !empty.allVerified && empty.statusText.contains("45 voci")) { "stato vuoto onesto: ${empty.statusText}" }
    println("RemoteNovelties552Check OK")
}
