package it.evoluzione.evo4.ui.registro

import it.evoluzione.evo4.ui.diagnostica.redactSensitive

/**
 * Logica pura dell'area «Registro modifiche» (checklist P1-07: registro
 * modifiche, correzione, traccia e anomalie; P0-47: nessun dato di salute
 * in log — i testi liberi passano da redactSensitive).
 *
 * Regole oneste:
 * - il registro e' APPEND-ONLY: questa logica non cancella e non riscrive
 *   voci esistenti; una correzione e' una NUOVA voce che punta alla voce
 *   corretta (correctsId), cosi' la traccia resta completa e leggibile;
 * - registrazione idempotente per id: replay dello stesso id = nessun
 *   duplicato, dichiarato nel motivo;
 * - rifiuti dichiarati: id vuoto, istante non valido, entita' vuota,
 *   correzione di una voce inesistente = nessuna voce aggiunta e motivo
 *   esplicito, mai una voce inventata;
 * - le anomalie sono CALCOLATE dai soli dati del registro (id duplicati
 *   in una lista grezza, istanti fuori ordine, correzioni orfane,
 *   eliminazioni senza traccia precedente): vengono segnalate, mai
 *   «risolte» in silenzio modificando la storia;
 * - i riepiloghi liberi (summary) sono redatti prima della registrazione
 *   (email/segreti/numeri lunghi rimossi, P0-47); i valori strutturati
 *   sono solo nomi di campo/entita' passati dal chiamante, nessun valore
 *   di salute e' richiesto da questa API.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class ChangeEntity { GIORNO, PASTO, SEDUTA, MISURA, SCHEDA, IMPOSTAZIONE, ACCOUNT, ALTRO }

enum class ChangeAction { CREATO, MODIFICATO, CORRETTO, ELIMINATO, RIPRISTINATO }

enum class ChangeSource { MANUALE, SYNC, FONTE, IMPORT }

data class ChangeEntry(
    val id: String,
    val atMs: Long,
    val entity: ChangeEntity,
    val entityId: String,
    val action: ChangeAction,
    /** Campo toccato come nome (vocabolario del chiamante); null = intera entita'. */
    val field: String? = null,
    /** Riepilogo libero: viene SEMPRE redatto prima della registrazione. */
    val summary: String = "",
    val source: ChangeSource = ChangeSource.MANUALE,
    /** Per CORRETTO: id della voce corretta; la voce originale resta. */
    val correctsId: String? = null,
)

data class RecordChangeResult(val entries: List<ChangeEntry>, val reason: String?)

/**
 * Aggiunge una voce al registro. Rifiuti dichiarati per id vuoto,
 * istante non valido o entita' senza identificativo; replay dello
 * stesso id = nessun duplicato. Il summary e' redatto (P0-47).
 */
fun recordChange(entries: List<ChangeEntry>, entry: ChangeEntry): RecordChangeResult {
    if (entry.id.isBlank()) return RecordChangeResult(entries, "Identificativo voce mancante: modifica non registrata")
    if (entry.atMs <= 0L) return RecordChangeResult(entries, "Istante non valido: modifica non registrata")
    if (entry.entityId.isBlank()) return RecordChangeResult(entries, "Entita' senza identificativo: modifica non registrata")
    if (entries.any { it.id == entry.id.trim() }) {
        return RecordChangeResult(entries, "Voce gia' registrata: nessun duplicato")
    }
    val clean = entry.copy(
        id = entry.id.trim(),
        entityId = entry.entityId.trim(),
        field = entry.field?.trim()?.takeIf { it.isNotEmpty() },
        summary = redactSensitive(entry.summary),
        correctsId = entry.correctsId?.trim()?.takeIf { it.isNotEmpty() },
    )
    return RecordChangeResult(entries + clean, null)
}

/**
 * Registra una CORREZIONE come nuova voce collegata all'originale:
 * rifiuto dichiarato se la voce corretta non esiste nel registro
 * (correzione orfana mai registrata come valida).
 */
fun recordCorrection(entries: List<ChangeEntry>, correction: ChangeEntry): RecordChangeResult {
    val target = correction.correctsId?.trim().orEmpty()
    if (target.isEmpty()) return RecordChangeResult(entries, "Correzione senza voce di riferimento: non registrata")
    if (entries.none { it.id == target }) {
        return RecordChangeResult(entries, "Voce da correggere non trovata nel registro: correzione non registrata")
    }
    return recordChange(entries, correction.copy(action = ChangeAction.CORRETTO, correctsId = target))
}

// --- Anomalie (segnalate, mai risolte in silenzio) ---

enum class AnomalyKind { ID_DUPLICATO, ISTANTE_FUORI_ORDINE, CORREZIONE_ORFANA, ELIMINAZIONE_SENZA_TRACCIA }

data class RegistroAnomaly(val entryId: String, val kind: AnomalyKind, val description: String)

/**
 * Anomalie calcolate sulla lista nell'ordine dato: id ripetuti, istante
 * precedente alla voce prima (traccia fuori ordine), correzione che
 * punta a una voce assente, eliminazione di un'entita' mai comparsa
 * prima nel registro. Lista vuota = nessuna anomalia rilevata.
 */
fun detectAnomalies(entries: List<ChangeEntry>): List<RegistroAnomaly> {
    val out = mutableListOf<RegistroAnomaly>()
    val seenIds = mutableSetOf<String>()
    val seenEntities = mutableSetOf<String>()
    var prevAtMs = Long.MIN_VALUE
    entries.forEach { e ->
        if (!seenIds.add(e.id)) {
            out += RegistroAnomaly(e.id, AnomalyKind.ID_DUPLICATO, "Identificativo ripetuto nel registro")
        }
        if (e.atMs < prevAtMs) {
            out += RegistroAnomaly(e.id, AnomalyKind.ISTANTE_FUORI_ORDINE, "Istante precedente alla voce prima: traccia fuori ordine")
        }
        if (e.atMs > prevAtMs) prevAtMs = e.atMs
        if (e.action == ChangeAction.CORRETTO && (e.correctsId == null || entries.none { it.id == e.correctsId })) {
            out += RegistroAnomaly(e.id, AnomalyKind.CORREZIONE_ORFANA, "Correzione senza voce di riferimento nel registro")
        }
        val key = "${e.entity}/${e.entityId}"
        if (e.action == ChangeAction.ELIMINATO && key !in seenEntities) {
            out += RegistroAnomaly(e.id, AnomalyKind.ELIMINAZIONE_SENZA_TRACCIA, "Eliminazione senza traccia precedente della stessa entita'")
        }
        seenEntities += key
    }
    return out
}

// --- Ricerca / filtro (P1-07: traccia leggibile) ---

/**
 * Filtro deterministico: per tipo di entita' e/o testo (su entityId,
 * campo e summary, senza distinzione maiuscole). Nessun filtro = tutte
 * le voci, nell'ordine del registro.
 */
fun filterEntries(entries: List<ChangeEntry>, entity: ChangeEntity? = null, query: String = ""): List<ChangeEntry> {
    val q = query.trim().lowercase()
    return entries.filter { e ->
        (entity == null || e.entity == entity) &&
            (q.isEmpty() || e.entityId.lowercase().contains(q) ||
                (e.field?.lowercase()?.contains(q) == true) ||
                e.summary.lowercase().contains(q))
    }
}

// --- Stato schermata ---

data class RegistroUiState(
    val statusText: String,
    val totalCount: Int,
    val countsByAction: Map<ChangeAction, Int>,
    val anomalies: List<RegistroAnomaly>,
    val noteText: String,
    /** Tutte le voci del registro, nell'ordine di registrazione. */
    val entries: List<ChangeEntry> = emptyList(),
    /** Voci visibili dopo il filtro corrente (entita'/testo). */
    val visibleEntries: List<ChangeEntry> = emptyList(),
    val filterEntity: ChangeEntity? = null,
    val filterQuery: String = "",
    val savedMessage: String? = null,
)

fun buildRegistroState(
    entries: List<ChangeEntry>,
    filterEntity: ChangeEntity? = null,
    filterQuery: String = "",
): RegistroUiState {
    val anomalies = detectAnomalies(entries)
    val statusText = when {
        entries.isEmpty() -> "Nessuna modifica registrata su questo dispositivo"
        anomalies.isEmpty() -> "Registro con ${entries.size} modifiche, nessuna anomalia rilevata"
        else -> "Registro con ${entries.size} modifiche e ${anomalies.size} anomalie da verificare"
    }
    return RegistroUiState(
        statusText = statusText,
        totalCount = entries.size,
        countsByAction = ChangeAction.entries.associateWith { a -> entries.count { it.action == a } },
        anomalies = anomalies,
        noteText = "Il registro e' la traccia locale delle modifiche: le correzioni sono voci nuove " +
            "collegate all'originale, la storia non viene riscritta. I riepiloghi non contengono " +
            "email, segreti o valori di salute.",
        entries = entries,
        visibleEntries = filterEntries(entries, filterEntity, filterQuery),
        filterEntity = filterEntity,
        filterQuery = filterQuery,
    )
}

// --- Etichette di schermata (vocabolario unico logica/UI) ---

fun entityLabel(entity: ChangeEntity): String = when (entity) {
    ChangeEntity.GIORNO -> "Giorno"
    ChangeEntity.PASTO -> "Pasto"
    ChangeEntity.SEDUTA -> "Seduta"
    ChangeEntity.MISURA -> "Misura"
    ChangeEntity.SCHEDA -> "Scheda"
    ChangeEntity.IMPOSTAZIONE -> "Impostazione"
    ChangeEntity.ACCOUNT -> "Account"
    ChangeEntity.ALTRO -> "Altro"
}

fun actionLabel(action: ChangeAction): String = when (action) {
    ChangeAction.CREATO -> "Creato"
    ChangeAction.MODIFICATO -> "Modificato"
    ChangeAction.CORRETTO -> "Corretto"
    ChangeAction.ELIMINATO -> "Eliminato"
    ChangeAction.RIPRISTINATO -> "Ripristinato"
}

fun sourceLabel(source: ChangeSource): String = when (source) {
    ChangeSource.MANUALE -> "Manuale"
    ChangeSource.SYNC -> "Sync"
    ChangeSource.FONTE -> "Fonte collegata"
    ChangeSource.IMPORT -> "Import"
}

fun anomalyLabel(kind: AnomalyKind): String = when (kind) {
    AnomalyKind.ID_DUPLICATO -> "Identificativo duplicato"
    AnomalyKind.ISTANTE_FUORI_ORDINE -> "Istante fuori ordine"
    AnomalyKind.CORREZIONE_ORFANA -> "Correzione orfana"
    AnomalyKind.ELIMINAZIONE_SENZA_TRACCIA -> "Eliminazione senza traccia"
}

// --- Persistenza locale registro (passo 65: schermata) ---

/** Archivio grezzo del registro (in app: SharedPreferences; host: in memoria). */
interface RegistroStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * Salvataggio: persiste la serializzazione completa delle voci (solo
 * metadati + summary gia' redatto) e ritorna lo stato da mostrare col
 * messaggio dichiarato, filtro corrente preservato.
 */
fun persistEntries(
    store: RegistroStore,
    entries: List<ChangeEntry>,
    filterEntity: ChangeEntity? = null,
    filterQuery: String = "",
    message: String = "Registro salvato su questo dispositivo",
): RegistroUiState {
    store.writeRaw(serializeEntries(entries))
    return buildRegistroState(entries, filterEntity, filterQuery).copy(savedMessage = message)
}

// --- Persistenza locale (serializzazione tollerante) ---

private fun sanitizeField(s: String): String = s.replace("|", " ").replace("\n", " ").replace(";", " ").trim()

/**
 * Serializzazione deterministica, una voce per riga:
 * id|atMs|entita|entityId|azione|fonte|correctsId|campo|summary.
 * Solo metadati della modifica e summary gia' redatto: nessun valore
 * di salute strutturato entra in questa serializzazione.
 */
fun serializeEntries(entries: List<ChangeEntry>): String =
    entries.joinToString("\n") { e ->
        listOf(
            sanitizeField(e.id),
            e.atMs.toString(),
            e.entity.name,
            sanitizeField(e.entityId),
            e.action.name,
            e.source.name,
            e.correctsId?.let(::sanitizeField) ?: "",
            e.field?.let(::sanitizeField) ?: "",
            sanitizeField(e.summary),
        ).joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte o incomplete vengono saltate (mai
 * inventate), id duplicati tenuti una sola volta (prima occorrenza),
 * valori ignoti di enum = riga saltata. Assenza = registro vuoto.
 */
fun parseEntries(raw: String?): List<ChangeEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = mutableListOf<ChangeEntry>()
    val seen = mutableSetOf<String>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size != 9) return@forEach
        val id = p[0].trim()
        val atMs = p[1].trim().toLongOrNull() ?: return@forEach
        if (id.isEmpty() || atMs <= 0L || !seen.add(id)) return@forEach
        val entity = runCatching { ChangeEntity.valueOf(p[2].trim()) }.getOrNull() ?: return@forEach
        val entityId = p[3].trim()
        if (entityId.isEmpty()) return@forEach
        val action = runCatching { ChangeAction.valueOf(p[4].trim()) }.getOrNull() ?: return@forEach
        val source = runCatching { ChangeSource.valueOf(p[5].trim()) }.getOrNull() ?: return@forEach
        out += ChangeEntry(
            id = id,
            atMs = atMs,
            entity = entity,
            entityId = entityId,
            action = action,
            field = p[7].trim().takeIf { it.isNotEmpty() },
            summary = p[8],
            source = source,
            correctsId = p[6].trim().takeIf { it.isNotEmpty() },
        )
    }
    return out
}
