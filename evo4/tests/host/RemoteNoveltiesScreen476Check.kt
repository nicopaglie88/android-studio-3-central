import it.evoluzione.evo4.ui.prove.*
/** Passo 476 (A): persistenza dichiarazioni checklist remota — roundtrip onesto, ignoti/duplicati scartati. */
fun main() {
    check(serializeRemoteNoveltiesVerified(emptyList()) == "") { "vuoto serializza vuoto" }
    check(parseRemoteNoveltiesVerified(null).isEmpty() && parseRemoteNoveltiesVerified("").isEmpty()) { "null/vuoto = nessuna dichiarazione" }
    check(parseRemoteNoveltiesVerified("  \n\n").isEmpty()) { "solo righe vuote = nessuna dichiarazione" }
    val parsed = parseRemoteNoveltiesVerified("NOV-790-OFF\nNOV-XXX\nNOV-784-LED\nNOV-790-OFF\n NOV-785-BARRA ")
    check(parsed == listOf("NOV-784-LED", "NOV-785-BARRA", "NOV-790-OFF")) { "parse: ordine checklist, ignoto e duplicato scartati: $parsed" }
    val ser = serializeRemoteNoveltiesVerified(listOf("NOV-791-DISTANZA", "NOV-784-LED", "NOV-784-LED", "NOV-XXX"))
    check(ser == "NOV-784-LED\nNOV-791-DISTANZA") { "serialize: ordine checklist, univoci, solo noti: $ser" }
    check(parseRemoteNoveltiesVerified(ser) == listOf("NOV-784-LED", "NOV-791-DISTANZA")) { "roundtrip stabile" }
    var stored: String? = null
    val store = object : RemoteNoveltiesStore {
        override fun readVerifiedRaw(): String? = stored
        override fun writeVerifiedRaw(raw: String) { stored = raw }
    }
    val s0 = persistRemoteNoveltiesVerified(store, emptyList())
    check(s0.verifiedCount == 0 && s0.statusText.contains("NON provate")) { "persist vuoto = 0 verificate dichiarate" }
    val s1 = persistRemoteNoveltiesVerified(store, listOf("NOV-787-ANALISI"))
    check(s1.verifiedCount == 1 && stored == "NOV-787-ANALISI") { "persist salva e rilegge: $stored" }
    val s2 = buildRemoteNoveltiesState(parseRemoteNoveltiesVerified(stored))
    check(s2.verifiedIds == listOf("NOV-787-ANALISI") && !s2.allVerified) { "riavvio: dichiarazione ritrovata, resto NON provato" }
    println("RemoteNoveltiesScreen476Check OK")
}
