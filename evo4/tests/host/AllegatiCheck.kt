import it.evoluzione.evo4.ui.allegati.*

/**
 * Verifica host area Allegati: classificazione reale, validazione,
 * coda idempotente senza duplicati, upload disabilitato dichiarato
 * (mai caricamenti simulati) e storico vuoto onesto.
 */
fun main() {
    check(kindFor("foto.jpg", null) == AttachmentKind.FOTO) { "jpg = foto" }
    check(kindFor("x", "image/png") == AttachmentKind.FOTO) { "mime image = foto" }
    check(kindFor("referto.pdf", null) == AttachmentKind.PDF) { "pdf = PDF" }
    check(kindFor("note.txt", "text/plain") == AttachmentKind.ALTRO) { "txt = altro" }

    val item = AttachmentItem("c1", "meal", "m1", "foto.jpg", "image/jpeg", 1024L, UploadState.QUEUED)
    check(validateAttachment(item) == null) { "item valido" }
    check(validateAttachment(item.copy(clientId = "")) != null) { "clientId vuoto rifiutato" }
    check(validateAttachment(item.copy(sizeBytes = 0)) != null) { "dimensione 0 rifiutata" }
    check(validateAttachment(item.copy(ownerId = "")) != null) { "proprietario mancante rifiutato" }

    // Upload disabilitati: accodato solo locale, mai QUEUED/UPLOADED
    val first = enqueue(emptyList(), item)
    check(first.accepted && first.queue.size == 1) { "primo accodamento locale" }
    check(first.queue[0].state == UploadState.LOCAL_ONLY) { "stato solo locale, mai caricato finto" }
    check(first.reason.contains("disabilitati")) { "blocco dichiarato: ${first.reason}" }

    // Replay idempotente
    val replay = enqueue(first.queue, item)
    check(!replay.accepted && replay.queue.size == 1) { "replay senza duplicati" }

    // Anteprima
    check(canPreview(first.queue[0])) { "foto locale anteprimabile" }
    check(!canPreview(item.copy(fileName = "a.txt", mimeType = "text/plain", state = UploadState.LOCAL_ONLY))) {
        "tipo altro non anteprimabile"
    }
    check(!canPreview(item.copy(state = UploadState.FAILED))) { "errore non anteprimabile" }

    // Stato complessivo onesto
    val state = buildAllegatiState(emptyList(), first.queue)
    check(!state.uploadsEnabled) { "upload disabilitati dichiarati" }
    check(state.historicalText.contains("Nessun allegato storico")) { "storico vuoto onesto" }
    check(state.queueText.contains("0 caricati")) { "conteggi reali: ${state.queueText}" }
    check(summarizeQueue(emptyList()) == "Nessun allegato in coda") { "coda vuota onesta" }

    // Schermata (passo 45): liste reali nello stato ed etichette leggibili
    check(state.queue == first.queue && state.historical.isEmpty() && state.lastReason == null) {
        "stato schermata con coda reale e nessun esito inventato"
    }
    check(kindLabel(first.queue[0]) == "Foto") { "etichetta foto" }
    check(kindLabel(item.copy(fileName = "referto.pdf", mimeType = "application/pdf")) == "PDF") { "etichetta PDF" }
    check(kindLabel(item.copy(fileName = "a.txt", mimeType = "text/plain")) == "File") { "etichetta file generico" }
    check(stateLabel(first.queue[0]).contains("non caricato")) { "stato locale dichiara non caricato" }
    check(stateLabel(item.copy(state = UploadState.UPLOADED)) == "Caricato") { "etichetta caricato solo per UPLOADED" }

    println("AllegatiCheck OK: classificazione foto/PDF/altro, validazione con motivi, coda idempotente senza duplicati, upload disabilitati dichiarati con file solo locali mai caricati, storico vuoto onesto, stato schermata con liste reali ed etichette oneste")
}
