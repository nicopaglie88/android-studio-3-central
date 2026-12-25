import it.evoluzione.evo4.ui.prove.*
/** Lotto 509: checklist estesa alle novita' 816/819/822 e misure CORPO — 23 voci, nuove voci NON verificate. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 55) { "voci attese 23: ${RemoteNoveltiesChecklist.size}" }
    val ids = RemoteNoveltiesChecklist.map { it.itemId }
    check(ids.indexOf("NOV-816-PDF") > ids.indexOf("NOV-812-HC")) { "816 dopo 812 in ordine checklist" }
    check(ids.indexOf("NOV-819-AGGIORNA-WORKOUT") > ids.indexOf("NOV-816-PDF")) { "819 dopo 816" }
    check(ids.indexOf("NOV-822-CANCELLAZIONI") > ids.indexOf("NOV-819-AGGIORNA-WORKOUT")) { "822 dopo 819" }
    check(ids.indexOf("NOV-CORPO-STORICO") > ids.indexOf("NOV-822-CANCELLAZIONI")) { "misure corpo dopo 822" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-816-PDF" }.release == "EVO4-816") { "release 816" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-822-CANCELLAZIONI" }.expected.contains("NON ricompare")) { "atteso 822 anti-resurrezione" }
    check(RemoteNoveltiesChecklist.single { it.itemId == "NOV-CORPO-STORICO" }.expected.contains("composizione a zero")) { "atteso corpo con guardia zero" }
    val legacy = parseRemoteNoveltiesVerified("NOV-812-HC\nNOV-784-LED")
    val st = buildRemoteNoveltiesState(legacy)
    check(st.verifiedCount == 2 && st.statusText.contains("784-878") && st.statusText.contains("2/55")) { "stato legacy onesto: ${st.statusText}" }
    check(st.verifiedIds.none { it.startsWith("NOV-816") || it.startsWith("NOV-819") || it.startsWith("NOV-822") || it.startsWith("NOV-825") || it == "NOV-CORPO-STORICO" }) { "nuove voci mai verificate per estensione" }
    println("RemoteNovelties509Check OK")
}
