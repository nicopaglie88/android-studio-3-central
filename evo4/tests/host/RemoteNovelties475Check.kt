import it.evoluzione.evo4.ui.prove.*
/** Passo 475 (A): checklist verifica remota novita' 784-791 — completa, onesta, solo dichiarazioni esplicite. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 14) { "voci attese 14: ${RemoteNoveltiesChecklist.size}" }
    check(RemoteNoveltiesChecklist.map { it.itemId }.toSet().size == 14) { "id univoci" }
    check(RemoteNoveltiesChecklist.all { it.release.startsWith("EVO4-7") && it.whatToCheck.isNotBlank() && it.expected.isNotBlank() }) { "ogni voce: release, cosa guardare, atteso" }
    check(RemoteNoveltiesChecklist.any { it.itemId == "NOV-784-LED" } && RemoteNoveltiesChecklist.any { it.itemId == "NOV-791-DISTANZA" }) { "estremi 784 e 791 presenti" }
    val empty = buildRemoteNoveltiesState(emptyList())
    check(empty.verifiedCount == 0 && !empty.allVerified && empty.statusText.contains("NON provate")) { "zero dichiarazioni = zero verificate, mai presunte" }
    val partial = buildRemoteNoveltiesState(listOf("NOV-784-LED", "NOV-784-LED", "NOV-XXX", " NOV-790-OFF "))
    check(partial.verifiedCount == 2 && partial.duplicateRejected == 1 && partial.unknownRejected == 1 && !partial.allVerified) { "duplicato e ignoto rifiutati conteggiati: $partial" }
    val full = buildRemoteNoveltiesState(RemoteNoveltiesChecklist.map { it.itemId })
    check(full.allVerified && full.verifiedCount == 14) { "tutte dichiarate = tutte verificate" }
    check(remoteNoveltiesChecklistText().lines().size == 14) { "testo checklist: 14 righe" }
    println("RemoteNovelties475Check OK")
}
