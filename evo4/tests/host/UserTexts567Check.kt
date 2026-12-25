import it.evoluzione.evo4.ui.evoluzione.*

/**
 * Lotto 567 (audit A11): il testo checklist mostrato in Evoluzione e'
 * da utente — nessun codice INC, nessun termine interno — con gli
 * stessi conteggi dell'indice tecnico; sync senza «change_log».
 */
fun main() {
    val empty = deviceChecklistUserText(ChecklistEvidence())
    check(!empty.contains("INC-") && !empty.contains("change_log") && !empty.contains("mai presunt")) {
        "testo utente senza codici interni: $empty"
    }
    check(empty.startsWith("Controlli sul telefono: 0 pronti · 5 in attesa · 1 parziale")) {
        "conteggi vuoti coerenti con l'indice: $empty"
    }
    check(empty.contains("• Aggiornamenti: in attesa") && empty.contains("• Registro delle prove: parziale")) {
        "righe utente per voce: $empty"
    }
    val ready = deviceChecklistUserText(
        ChecklistEvidence(rawReadOk = true, hcImportOk = true, localDataPresent = true,
            otaNextBuildAvailable = true, attachmentTransferOk = true))
    val tech = buildDeviceChecklist(
        ChecklistEvidence(rawReadOk = true, hcImportOk = true, localDataPresent = true,
            otaNextBuildAvailable = true, attachmentTransferOk = true))
    check(ready.startsWith("Controlli sul telefono: ${tech.readyCount} pronti · ${tech.waitingCount} in attesa · ${tech.partialCount} parziale")) {
        "conteggi utente = conteggi tecnici: $ready vs $tech"
    }
    check(deviceChecklistUserSubject("INC-12 (parte)") == "Registro delle prove") { "soggetto INC-12" }
    println("UserTexts567Check OK: testo Evoluzione da utente (niente INC/change_log), conteggi allineati all'indice tecnico, soggetti semplici per voce")
}
