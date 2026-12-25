import it.evoluzione.evo4.ui.prove.*
/** Lotto 552: checklist estesa alla novita' 850 (lotto 550, altezza 169 precompilata) — 46 voci, nuova voce NON verificata, dichiarazioni salvate restano valide. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 47) { "voci attese 46: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.toSet().size == 47) { "id univoci" }
    check(ids.indexOf("NOV-850-ALTEZZA-169") > ids.indexOf("NOV-848-HOME-MOTORE")) { "850 dopo 848" }
    check(ids.indexOf("NOV-850-ALTEZZA-169") == ids.size - 3) { "altezza 169 terzultima dopo estensioni 555/559: ${ids.last()}" }
    val item = RemoteNoveltiesChecklist.single { it.itemId == "NOV-850-ALTEZZA-169" }
    check(item.expected.contains("169")) { "atteso 169" }
    check(item.expected.contains("mai sovrascritto")) { "atteso mai sovrascritto" }
    check(item.expected.contains("non viene riprecompilato")) { "atteso svuotamento persistito" }
    check(item.release == "EVO4-850+") { "release preparata: ${item.release}" }
    val legacy = parseRemoteNoveltiesVerified("NOV-848-HOME-MOTORE\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-856") && st.statusText.contains("2/47")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-850") }) { "nuova voce mai verificata per estensione" }
    val empty = buildRemoteNoveltiesState(emptyList())
    check(empty.verifiedCount == 0 && !empty.allVerified && empty.statusText.contains("47 voci")) { "stato vuoto onesto: ${empty.statusText}" }
    println("RemoteNovelties552Check OK")
}
