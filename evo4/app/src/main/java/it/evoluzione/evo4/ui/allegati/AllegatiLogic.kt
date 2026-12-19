package it.evoluzione.evo4.ui.allegati

/**
 * Logica pura dell'area «Allegati» (checklist P0-27, P0-28, INC-10).
 *
 * Stato onesto, verificato sul backend reale nelle fasi EVO 3.0: i nuovi
 * allegati restano DISABILITATI perche' la regola di accesso restrittiva
 * (solo proprietario) non e' applicabile con il ruolo attuale. Finche'
 * quel blocco non viene risolto lato server, questa logica:
 * - classifica e valida i file solo localmente (nessun upload simulato);
 * - mantiene una coda locale idempotente (chiave clientId: un replay non
 *   crea duplicati), ma NON dichiara mai un file «caricato»;
 * - descrive gli allegati storici solo dai metadati realmente forniti:
 *   lista vuota = nessun allegato verificato, mai allegati inventati.
 * Nessuna rete, nessun token, nessuna scrittura remota in questo file.
 */

enum class AttachmentKind { FOTO, PDF, ALTRO }

enum class UploadState { LOCAL_ONLY, QUEUED, UPLOADING, UPLOADED, FAILED }

data class AttachmentItem(
    val clientId: String,
    val ownerType: String,
    val ownerId: String,
    val fileName: String,
    val mimeType: String?,
    val sizeBytes: Long,
    val state: UploadState,
)

fun kindFor(fileName: String, mimeType: String?): AttachmentKind {
    val mime = mimeType?.trim()?.lowercase().orEmpty()
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return when {
        mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "heic") -> AttachmentKind.FOTO
        mime == "application/pdf" || ext == "pdf" -> AttachmentKind.PDF
        else -> AttachmentKind.ALTRO
    }
}

/** Ritorna il motivo di rifiuto, o null se il file e' valido localmente. */
fun validateAttachment(item: AttachmentItem): String? = when {
    item.clientId.isBlank() -> "Identificativo allegato mancante"
    item.ownerType.isBlank() || item.ownerId.isBlank() -> "Record proprietario mancante"
    item.fileName.isBlank() -> "Nome file mancante"
    item.sizeBytes <= 0L -> "Dimensione file non valida"
    else -> null
}

data class EnqueueResult(
    val queue: List<AttachmentItem>,
    val accepted: Boolean,
    val reason: String,
)

object AttachmentUploadPolicy {
    /** Blocco reale verificato: regola di accesso restrittiva non applicabile col ruolo attuale. */
    const val UPLOADS_ENABLED: Boolean = false
    const val DISABLED_REASON: String =
        "Nuovi allegati disabilitati: la regola di accesso solo-proprietario non è " +
            "ancora applicabile sul backend, quindi nessun file viene caricato."
}

/**
 * Accoda solo localmente e in modo idempotente. Con gli upload disabilitati
 * il file resta LOCAL_ONLY e l'esito dichiara il blocco: mai QUEUED/UPLOADED
 * finti. Un clientId gia' presente non viene duplicato (replay dichiarato).
 */
fun enqueue(queue: List<AttachmentItem>, item: AttachmentItem): EnqueueResult {
    validateAttachment(item)?.let { return EnqueueResult(queue, false, it) }
    if (queue.any { it.clientId == item.clientId }) {
        return EnqueueResult(queue, false, "Allegato già presente in coda: nessun duplicato")
    }
    if (!AttachmentUploadPolicy.UPLOADS_ENABLED) {
        return EnqueueResult(
            queue + item.copy(state = UploadState.LOCAL_ONLY),
            true,
            AttachmentUploadPolicy.DISABLED_REASON,
        )
    }
    return EnqueueResult(queue + item.copy(state = UploadState.QUEUED), true, "In coda di caricamento")
}

/** Anteprima consentita solo per tipi leggibili e mai per stati di errore. */
fun canPreview(item: AttachmentItem): Boolean =
    item.state != UploadState.FAILED && kindFor(item.fileName, item.mimeType) != AttachmentKind.ALTRO

fun summarizeQueue(queue: List<AttachmentItem>): String {
    if (queue.isEmpty()) return "Nessun allegato in coda"
    val uploaded = queue.count { it.state == UploadState.UPLOADED }
    val local = queue.count { it.state == UploadState.LOCAL_ONLY }
    val failed = queue.count { it.state == UploadState.FAILED }
    return "${queue.size} allegati in coda: $uploaded caricati, $local solo locali, $failed in errore"
}

data class AllegatiUiState(
    val uploadsEnabled: Boolean,
    val statusText: String,
    val historicalText: String,
    val queueText: String,
    val historical: List<AttachmentItem> = emptyList(),
    val queue: List<AttachmentItem> = emptyList(),
    /** Esito dell'ultima azione locale (accodamento/rifiuto); null = nessuna azione in sessione. */
    val lastReason: String? = null,
)

/** Etichetta leggibile del tipo di file, dalla classificazione pura. */
fun kindLabel(item: AttachmentItem): String = when (kindFor(item.fileName, item.mimeType)) {
    AttachmentKind.FOTO -> "Foto"
    AttachmentKind.PDF -> "PDF"
    AttachmentKind.ALTRO -> "File"
}

/** Etichetta leggibile dello stato: LOCAL_ONLY dichiara che il file NON e' stato caricato. */
fun stateLabel(item: AttachmentItem): String = when (item.state) {
    UploadState.LOCAL_ONLY -> "Solo su questo dispositivo (non caricato)"
    UploadState.QUEUED -> "In coda di caricamento"
    UploadState.UPLOADING -> "Caricamento in corso"
    UploadState.UPLOADED -> "Caricato"
    UploadState.FAILED -> "Errore"
}

fun buildAllegatiState(historical: List<AttachmentItem>, queue: List<AttachmentItem>): AllegatiUiState =
    AllegatiUiState(
        uploadsEnabled = AttachmentUploadPolicy.UPLOADS_ENABLED,
        statusText = if (AttachmentUploadPolicy.UPLOADS_ENABLED) {
            "Caricamento allegati attivo"
        } else {
            AttachmentUploadPolicy.DISABLED_REASON
        },
        historicalText = if (historical.isEmpty()) {
            "Nessun allegato storico verificato"
        } else {
            "${historical.size} allegati storici collegati ai record"
        },
        queueText = summarizeQueue(queue),
        historical = historical,
        queue = queue,
    )
