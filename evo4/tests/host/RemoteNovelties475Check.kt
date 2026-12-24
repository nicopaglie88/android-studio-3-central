import it.evoluzione.evo4.ui.prove.*
/** Passo 475 (A): checklist verifica remota novita' 784-791 — completa, onesta, solo dichiarazioni esplicite. */
fun main() {
    check(RemoteNoveltiesChecklist.size == 13) { "voci attese 13: ${RemoteNoveltiesChecklist.size}" }
    check(RemoteNoveltiesChecklist.map { it.itemId }.toSet().size == 13) { "id univoci" }
    check(RemoteNoveltiesChecklist.all { it.release.startsWith("EVO4-7") && it.whatToCheck.isNotBlank() && it.expected.isNotBlank() }) { "ogni voce: release, cosa guardare, atteso" }
    check(RemoteNoveltiesChecklist.any { it.itemId == "NOV-784-LED" } && RemoteNoveltiesChecklist.any { it.itemId == "NOV-791-DISTANZA" }) { "estremi 784 e 791 presenti" }
    val empty = buildRemoteNoveltiesState(emptyList())
    check(empty.verifiedCount == 0 && !empty.allVerified && empty.statusText.contains("NON provate")) { "zero dichiarazioni = zero verificate, mai presunte" }
    val partial = buildRemoteNoveltiesState(listOf("NOV-784-LED", "NOV-784-LED", "NOV-XXX", " NOV-790-OFF "))
    check(partial.verifiedCount == 2 && partial.duplicateRejected == 1 && partial.unknownRejected == 1 && !partial.allVerified) { "duplicato e ignoto rifiutati conteggiati: $partial" }
    val full = buildRemoteNoveltiesState(RemoteNoveltiesChecklist.map { it.itemId })
    check(full.allVerified && full.verifiedCount == 13) { "tutte dichiarate = tutte verificate" }
    check(remoteNoveltiesChecklistText().lines().size == 13) { "testo checklist: 13 righe" }
    println("RemoteNovelties475Check OK")
}
