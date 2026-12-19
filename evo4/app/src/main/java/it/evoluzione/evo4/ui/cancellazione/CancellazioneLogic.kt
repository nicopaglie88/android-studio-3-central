package it.evoluzione.evo4.ui.cancellazione

/**
 * Logica pura dell'area «Cancellazione guidata» (checklist P1-08:
 * cancellazione guidata con anteprima, conferma scritta «ELIMINA» e
 * annullamento entro 30 giorni).
 *
 * Regole oneste:
 * - l'anteprima elenca SOLO conteggi reali passati dal chiamante
 *   (giorni, pasti, sedute, misure, allegati, schede): questa logica
 *   non inventa contenuti e non cancella nulla da sola — produce un
 *   piano/record che l'esecutore (passo successivo) applichera';
 * - la conferma richiede la parola esatta CONFIRMATION_WORD («ELIMINA»,
 *   maiuscola, dopo trim): qualsiasi altra digitazione viene rifiutata
 *   col motivo e non produce alcun record;
 * - inventario vuoto = nessuna cancellazione possibile, dichiarato:
 *   non si crea un record di cancellazione per zero elementi;
 * - la cancellazione e' reversibile per UNDO_WINDOW_MS (30 giorni):
 *   il record conserva l'istantanea dei conteggi e la scadenza;
 *   entro la scadenza l'annullamento e' ammesso, dopo e' dichiarato
 *   scaduto e la cancellazione diventa definitiva (purge dovuta);
 * - lo stato non dichiara MAI «cancellato» senza un record reale
 *   passato dal chiamante, ne' «ripristinato» senza un annullamento
 *   riuscito entro la finestra;
 * - l'anteprima dichiara sempre il perimetro: i dati sul backend
 *   remoto non sono toccati da questa logica locale; la cancellazione
 *   remota richiede un passo separato e collegato, mai dato per fatto.
 * Nessuna rete, nessun Android API in questo file.
 */

const val CONFIRMATION_WORD: String = "ELIMINA"
const val UNDO_WINDOW_MS: Long = 30L * 24 * 60 * 60 * 1000
const val DAY_MS: Long = 24L * 60 * 60 * 1000

/** Conteggi reali dell'archivio, forniti dal chiamante (mai stimati qui). */
data class DataInventory(
    val days: Int = 0,
    val meals: Int = 0,
    val workouts: Int = 0,
    val measures: Int = 0,
    val attachments: Int = 0,
    val plans: Int = 0,
) {
    val total: Int get() = listOf(days, meals, workouts, measures, attachments, plans)
        .sumOf { it.coerceAtLeast(0) }
    val isEmpty: Boolean get() = total == 0
}

/** Ritorna il motivo di rifiuto, o null se la conferma scritta e' valida. */
fun validateConfirmation(typed: String?): String? = when {
    typed == null || typed.trim().isEmpty() ->
        "Scrivi $CONFIRMATION_WORD per confermare: conferma mancante"
    typed.trim() != CONFIRMATION_WORD ->
        "La conferma deve essere esattamente «$CONFIRMATION_WORD» (maiuscolo)"
    else -> null
}

/** Righe di anteprima dai soli conteggi reali; inventario vuoto = dichiarato. */
fun previewLines(inventory: DataInventory): List<String> {
    if (inventory.isEmpty) return listOf("Nessun dato locale da cancellare: archivio vuoto")
    val lines = mutableListOf<String>()
    fun add(label: String, count: Int) { if (count > 0) lines += "$label: $count" }
    add("Giorni di dati", inventory.days)
    add("Pasti", inventory.meals)
    add("Sedute", inventory.workouts)
    add("Misure", inventory.measures)
    add("Allegati su questo dispositivo", inventory.attachments)
    add("Schede", inventory.plans)
    lines += "Totale elementi interessati: ${inventory.total}"
    lines += "Perimetro: cancellazione dei dati locali di questa app; " +
        "i dati sul backend remoto non vengono toccati da questo passo"
    lines += "Consiglio: esporta prima un backup completo da Backup / Export"
    lines += "Annullamento possibile entro 30 giorni dalla cancellazione"
    return lines
}

/** Record di una cancellazione applicata dall'esecutore: istantanea e scadenza undo. */
data class DeletionRecord(
    val id: String,
    val deletedAtMs: Long,
    val inventory: DataInventory,
    val restored: Boolean = false,
) {
    val undoUntilMs: Long get() = deletedAtMs + UNDO_WINDOW_MS
}

data class DeletionResult(val record: DeletionRecord?, val reason: String?)

/**
 * Prepara il record di cancellazione: rifiuta (record nullo + motivo)
 * conferma non valida, id vuoto o inventario vuoto; non cancella nulla
 * da sola — l'esecutore applica il record e lo conserva per l'undo.
 */
fun createDeletion(inventory: DataInventory, typed: String?, nowMs: Long, id: String): DeletionResult {
    validateConfirmation(typed)?.let { return DeletionResult(null, it) }
    if (id.isBlank()) return DeletionResult(null, "Identificativo cancellazione mancante: nessuna cancellazione")
    if (inventory.isEmpty) return DeletionResult(null, "Archivio vuoto: nessun dato da cancellare")
    if (nowMs <= 0L) return DeletionResult(null, "Istante di cancellazione non valido: nessuna cancellazione")
    return DeletionResult(DeletionRecord(id.trim(), nowMs, inventory), null)
}

/** L'annullamento e' possibile solo con record reale, non gia' ripristinato, entro la finestra. */
fun canUndo(record: DeletionRecord?, nowMs: Long): Boolean =
    record != null && !record.restored && nowMs >= record.deletedAtMs && nowMs <= record.undoUntilMs

/** Giorni interi di annullamento rimasti; 0 se scaduto, assente o gia' ripristinato. */
fun undoDaysRemaining(record: DeletionRecord?, nowMs: Long): Int {
    if (!canUndo(record, nowMs)) return 0
    return ((record!!.undoUntilMs - nowMs) / DAY_MS).toInt()
}

data class UndoResult(val record: DeletionRecord?, val reason: String?)

/** Annulla la cancellazione entro la finestra; fuori finestra = rifiuto dichiarato, mai ripristino finto. */
fun undoDeletion(record: DeletionRecord?, nowMs: Long): UndoResult = when {
    record == null -> UndoResult(null, "Nessuna cancellazione da annullare")
    record.restored -> UndoResult(record, "Cancellazione gia' annullata")
    nowMs < record.deletedAtMs -> UndoResult(record, "Istante non valido: annullamento non applicato")
    nowMs > record.undoUntilMs -> UndoResult(record, "Finestra di annullamento (30 giorni) scaduta: cancellazione definitiva")
    else -> UndoResult(record.copy(restored = true), null)
}

/** La rimozione definitiva e' dovuta solo a finestra scaduta e senza annullamento. */
fun isPurgeDue(record: DeletionRecord?, nowMs: Long): Boolean =
    record != null && !record.restored && nowMs > record.undoUntilMs

data class CancellazioneUiState(
    val statusText: String,
    val preview: List<String>,
    val inventory: DataInventory,
    val record: DeletionRecord? = null,
    val undoDaysRemaining: Int = 0,
    val purgeDue: Boolean = false,
    val savedMessage: String? = null,
)

fun buildCancellazioneState(inventory: DataInventory, record: DeletionRecord?, nowMs: Long): CancellazioneUiState {
    val statusText = when {
        record != null && record.restored ->
            "Cancellazione annullata: i dati locali risultano ripristinati dal record di cancellazione"
        record != null && isPurgeDue(record, nowMs) ->
            "Cancellazione definitiva: finestra di annullamento di 30 giorni scaduta"
        record != null ->
            "Dati locali cancellati: annullamento possibile ancora per ${undoDaysRemaining(record, nowMs)} giorni"
        inventory.isEmpty ->
            "Nessun dato locale presente: nessuna cancellazione necessaria"
        else ->
            "Nessuna cancellazione in corso: l'anteprima mostra i dati locali che verrebbero cancellati"
    }
    return CancellazioneUiState(
        statusText = statusText,
        preview = previewLines(inventory),
        inventory = inventory,
        record = record,
        undoDaysRemaining = undoDaysRemaining(record, nowMs),
        purgeDue = isPurgeDue(record, nowMs),
    )
}

// --- Persistenza locale del record (per l'undo tra riavvii) ---

/**
 * Serializzazione deterministica del solo record (id, istante, conteggi,
 * flag ripristino). Nessun contenuto dei dati cancellati viene conservato
 * qui: solo i conteggi dell'istantanea, come nell'anteprima.
 */
fun serializeRecord(record: DeletionRecord?): String {
    if (record == null) return ""
    val inv = record.inventory
    return listOf(
        "id=${record.id}",
        "at=${record.deletedAtMs}",
        "days=${inv.days.coerceAtLeast(0)}",
        "meals=${inv.meals.coerceAtLeast(0)}",
        "workouts=${inv.workouts.coerceAtLeast(0)}",
        "measures=${inv.measures.coerceAtLeast(0)}",
        "attachments=${inv.attachments.coerceAtLeast(0)}",
        "plans=${inv.plans.coerceAtLeast(0)}",
        "restored=${if (record.restored) 1 else 0}",
    ).joinToString(";")
}

/** Parse tollerante: record incompleto o corrotto = nessun record, mai uno inventato a meta'. */
fun parseRecord(raw: String?): DeletionRecord? {
    if (raw.isNullOrBlank()) return null
    var id: String? = null
    var at: Long? = null
    var restored = false
    val counts = mutableMapOf<String, Int>()
    for (part in raw.split(";")) {
        val kv = part.split("=", limit = 2)
        if (kv.size != 2) continue
        when (kv[0]) {
            "id" -> id = kv[1].takeIf { it.isNotBlank() }
            "at" -> at = kv[1].toLongOrNull()?.takeIf { it > 0L }
            "restored" -> restored = kv[1] == "1"
            "days", "meals", "workouts", "measures", "attachments", "plans" ->
                counts[kv[0]] = kv[1].toIntOrNull()?.coerceAtLeast(0) ?: return null
        }
    }
    val rid = id ?: return null
    val rat = at ?: return null
    val inv = DataInventory(
        days = counts["days"] ?: 0,
        meals = counts["meals"] ?: 0,
        workouts = counts["workouts"] ?: 0,
        measures = counts["measures"] ?: 0,
        attachments = counts["attachments"] ?: 0,
        plans = counts["plans"] ?: 0,
    )
    if (inv.isEmpty) return null
    return DeletionRecord(rid, rat, inv, restored)
}

// --- Persistenza locale del record (passo 57: schermata) ---

/** Archivio grezzo del record (in app: SharedPreferences; host: in memoria). */
interface CancellazioneStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * Persiste il record (annullamento o record applicato dall'esecutore) e
 * ritorna lo stato da mostrare: si conserva solo la serializzazione del
 * record (conteggi istantanea), mai contenuti dei dati.
 */
fun persistCancellazioneRecord(
    store: CancellazioneStore,
    record: DeletionRecord?,
    inventory: DataInventory,
    nowMs: Long,
    message: String,
): CancellazioneUiState {
    store.writeRaw(serializeRecord(record))
    return buildCancellazioneState(inventory, record, nowMs).copy(savedMessage = message)
}
