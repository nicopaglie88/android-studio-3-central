package it.evoluzione.evo4.ui.statosync

/**
 * Logica pura dello STATO SYNC UNICO (checklist P1-45:
 * «Stato sync unico: ultimo successo e diagnostica di errore»).
 * - nessuna rete/Android API: gli eventi di sync sono DICHIARATI
 *   dal chiamante e l'istante di riferimento ("ora") e' dichiarato;
 * - STRUTTURA fissa di 5 fonti sync: Supabase, Health Connect,
 *   Zepp via Health Connect (fonte distinta, come da piano fonti),
 *   Google Health lato server e Backup Drive; id fonte sconosciuti rifiutati
 *   conteggiati, mai mappati a indovinare su un'altra fonte;
 * - ULTIMO SUCCESSO unico = il successo dichiarato piu' recente
 *   tra tutte le fonti; nessun successo dichiarato = ultimo
 *   successo dichiarato MAI, mai presunto da tentativi o errori;
 * - DIAGNOSTICA DI ERRORE solo dall'errore dichiarato piu'
 *   recente: fonte, codice e messaggio contano solo se dichiarati;
 *   errore senza codice o senza messaggio = diagnostica
 *   incompleta dichiarata, mai completata a indovinare;
 * - evento con istante non positivo o successivo all'istante di
 *   riferimento dichiarato = rifiutato conteggiato, mai corretto
 *   ne' riportato all'istante di riferimento in silenzio;
 * - eventi duplicati (stessa fonte, stesso istante, stesso esito)
 *   rifiutati conteggiati (vale la prima dichiarazione);
 * - conteggio record negativo o non dichiarato su un successo =
 *   successo senza conteggio dichiarato, mai un conteggio inventato;
 * - motore di sync reale dichiarato NON collegato
 *   (syncEngineConnected=false): questa logica aggrega solo gli
 *   eventi dichiarati e non avvia ne' verifica alcuna sync reale;
 * - completezza solo con almeno un successo dichiarato per ogni
 *   fonte della struttura, zero eventi rifiutati e nessun errore
 *   dichiarato piu' recente dell'ultimo successo di quella fonte.
 */

data class SyncSourceSpec(
    val id: String,
    val label: String,
)

val SyncSourcesSpec: List<SyncSourceSpec> = listOf(
    SyncSourceSpec("supabase", "Supabase (backend Evoluzione)"),
    SyncSourceSpec("health_connect", "Health Connect"),
    SyncSourceSpec("zepp_health_connect", "Zepp via Health Connect"),
    SyncSourceSpec("google_health", "Google Health lato server"),
    SyncSourceSpec("drive_backup", "Backup Drive"),
)

enum class SyncOutcome { SUCCESS, FAILURE }

data class DeclaredSyncEvent(
    val sourceId: String,
    val outcome: SyncOutcome,
    /** Istante dichiarato dell'evento, epoch millis; <= 0 = non valido. */
    val atMillis: Long,
    /** Codice errore dichiarato; conta solo per FAILURE, mai inventato. */
    val errorCode: String? = null,
    /** Messaggio errore dichiarato; conta solo per FAILURE, mai inventato. */
    val errorMessage: String? = null,
    /** Record dichiarati dell'evento; null = conteggio NON dichiarato, mai inventato. */
    val records: Int? = null,
)

data class SyncSourceStatus(
    val spec: SyncSourceSpec,
    /** Istante dell'ultimo successo dichiarato per la fonte; null = MAI, mai presunto. */
    val lastSuccessAtMillis: Long?,
    /** Istante dell'ultimo errore dichiarato per la fonte; null = nessun errore dichiarato. */
    val lastFailureAtMillis: Long?,
    val declaredEvents: Int,
    val statusText: String,
)

data class SyncErrorDiagnostic(
    val sourceId: String,
    val sourceLabel: String,
    val atMillis: Long,
    val errorCode: String?,
    val errorMessage: String?,
    /** true solo se codice E messaggio sono entrambi dichiarati. */
    val completeDiagnostic: Boolean,
    val statusText: String,
)

data class UnifiedSyncState(
    val sources: List<SyncSourceStatus>,
    /** Ultimo successo unico tra tutte le fonti; null = MAI dichiarato, mai presunto. */
    val lastSuccessAtMillis: Long?,
    val lastSuccessSourceId: String?,
    val totalSuccesses: Int,
    val totalFailures: Int,
    val unknownSourceEvents: Int,
    val duplicateEvents: Int,
    val invalidTimeEvents: Int,
    /** Diagnostica dall'errore dichiarato piu' recente; null = nessun errore dichiarato. */
    val latestError: SyncErrorDiagnostic?,
    val syncEngineConnected: Boolean = false,
    val complete: Boolean,
    val statusText: String,
)

fun buildUnifiedSyncState(
    events: List<DeclaredSyncEvent>,
    referenceNowMillis: Long,
): UnifiedSyncState {
    val specById = SyncSourcesSpec.associateBy { it.id }
    var unknown = 0
    var duplicates = 0
    var invalidTime = 0
    val seen = HashSet<Triple<String, Long, SyncOutcome>>()
    val valid = ArrayList<DeclaredSyncEvent>()
    for (e in events) {
        if (specById[e.sourceId] == null) { unknown++; continue }
        if (e.atMillis <= 0L || (referenceNowMillis > 0L && e.atMillis > referenceNowMillis)) { invalidTime++; continue }
        val key = Triple(e.sourceId, e.atMillis, e.outcome)
        if (!seen.add(key)) { duplicates++; continue }
        valid.add(e)
    }

    val sources = SyncSourcesSpec.map { spec ->
        val mine = valid.filter { it.sourceId == spec.id }
        val lastSuccess = mine.filter { it.outcome == SyncOutcome.SUCCESS }.maxOfOrNull { it.atMillis }
        val lastFailure = mine.filter { it.outcome == SyncOutcome.FAILURE }.maxOfOrNull { it.atMillis }
        SyncSourceStatus(spec, lastSuccess, lastFailure, mine.size, when {
            mine.isEmpty() -> "${spec.label}: nessun evento sync dichiarato, stato mai presunto"
            lastSuccess == null -> "${spec.label}: nessun successo dichiarato (${mine.size} eventi, ultimo errore dichiarato a $lastFailure), successo mai presunto"
            lastFailure != null && lastFailure > lastSuccess -> "${spec.label}: ultimo successo dichiarato a $lastSuccess, ma errore dichiarato piu' recente a $lastFailure"
            else -> "${spec.label}: ultimo successo dichiarato a $lastSuccess su ${mine.size} eventi dichiarati"
        })
    }

    val successes = valid.filter { it.outcome == SyncOutcome.SUCCESS }
    val failures = valid.filter { it.outcome == SyncOutcome.FAILURE }
    val lastSuccessEvent = successes.maxByOrNull { it.atMillis }
    val latestFailure = failures.maxByOrNull { it.atMillis }
    val latestError = latestFailure?.let { f ->
        val code = f.errorCode?.trim()?.takeIf { it.isNotEmpty() }
        val message = f.errorMessage?.trim()?.takeIf { it.isNotEmpty() }
        val completeDiag = code != null && message != null
        SyncErrorDiagnostic(f.sourceId, specById.getValue(f.sourceId).label, f.atMillis, code, message, completeDiag,
            "Errore sync piu' recente dichiarato: ${specById.getValue(f.sourceId).label} a ${f.atMillis}, " +
                "codice ${code ?: "NON dichiarato, mai inventato"}, messaggio ${message ?: "NON dichiarato, mai inventato"}" +
                if (completeDiag) "" else "; diagnostica incompleta dichiarata, mai completata a indovinare")
    }

    val everySourceHasSuccess = sources.all { it.lastSuccessAtMillis != null }
    val noSourceWithNewerFailure = sources.all { s ->
        s.lastFailureAtMillis == null || (s.lastSuccessAtMillis != null && s.lastFailureAtMillis <= s.lastSuccessAtMillis)
    }
    val complete = everySourceHasSuccess && noSourceWithNewerFailure &&
        unknown == 0 && duplicates == 0 && invalidTime == 0

    val statusText = buildString {
        append("Stato sync unico dai soli eventi dichiarati: successi ${successes.size}, errori ${failures.size}")
        if (lastSuccessEvent != null) append("; ultimo successo unico a ${lastSuccessEvent.atMillis} (${specById.getValue(lastSuccessEvent.sourceId).label})")
        else append("; ultimo successo MAI dichiarato, mai presunto")
        if (latestError != null) append("; ").append(latestError.statusText)
        else append("; nessun errore dichiarato")
        if (unknown > 0) append("; $unknown eventi con fonte sconosciuta rifiutati")
        if (duplicates > 0) append("; $duplicates eventi duplicati rifiutati (vale la prima dichiarazione)")
        if (invalidTime > 0) append("; $invalidTime eventi con istante non valido o futuro rifiutati, mai corretti")
        append(if (complete) "; stato sync completo dichiarato per tutte le ${SyncSourcesSpec.size} fonti"
        else "; stato sync completo NON dichiarato: restano le fonti senza successo o con errore piu' recente elencate sopra")
        append("; motore di sync reale NON collegato, dichiarato: questa vista aggrega solo gli eventi dichiarati")
    }
    return UnifiedSyncState(sources, lastSuccessEvent?.atMillis, lastSuccessEvent?.sourceId,
        successes.size, failures.size, unknown, duplicates, invalidTime, latestError, false, complete, statusText)
}

// ---------- Persistenza tollerante ----------

/** Una riga per evento: fonte|ESITO|istante|codiceErrore|messaggioErrore|record. Campi assenti = vuoti. */
fun serializeSyncEvents(events: List<DeclaredSyncEvent>): String =
    events.joinToString("\n") { e ->
        listOf(e.sourceId, e.outcome.name, e.atMillis.toString(),
            e.errorCode ?: "", e.errorMessage ?: "", e.records?.toString() ?: "").joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte, fonti sconosciute, esiti sconosciuti,
 * istanti non positivi e conteggi negativi saltati o lasciati non
 * dichiarati, mai corretti; la validazione completa (duplicati/istanti
 * futuri) la fa buildUnifiedSyncState.
 */
fun parseSyncEvents(raw: String?): List<DeclaredSyncEvent> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<DeclaredSyncEvent>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 3) continue
        // Alias legacy: eventi salvati con fonte «fitbit» (API Fitbit spenta
        // il 2026-11-02) si rileggono come «google_health», mai persi.
        val sourceId = if (f[0].trim() == "fitbit") "google_health" else f[0].trim()
        if (SyncSourcesSpec.none { it.id == sourceId }) continue
        val outcome = runCatching { SyncOutcome.valueOf(f[1].trim()) }.getOrNull() ?: continue
        val at = f[2].trim().toLongOrNull() ?: continue
        if (at <= 0L) continue
        val code = f.getOrNull(3)?.trim()?.takeIf { it.isNotEmpty() }
        val message = f.getOrNull(4)?.trim()?.takeIf { it.isNotEmpty() }
        val records = f.getOrNull(5)?.trim()?.toIntOrNull()?.takeIf { it >= 0 }
        out.add(DeclaredSyncEvent(sourceId, outcome, at, code, message, records))
    }
    return out
}

// ---------- Schermata (passo 174): stato, operazioni dichiarate, store ----------

data class SyncStatusUiState(
    val events: List<DeclaredSyncEvent>,
    /** Istante di riferimento dichiarato; 0 = NON dichiarato, mai presunto dall'orologio. */
    val referenceNowMillis: Long,
    val unified: UnifiedSyncState,
    /** Motore di sync reale NON collegato, dichiarato. */
    val syncEngineConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = unified.statusText
}

fun buildSyncStatusUiState(
    events: List<DeclaredSyncEvent>,
    referenceNowMillis: Long,
): SyncStatusUiState = SyncStatusUiState(
    events = events,
    referenceNowMillis = referenceNowMillis,
    unified = buildUnifiedSyncState(events, referenceNowMillis),
    syncEngineConnected = false,
)

data class SyncEventsResult(val declared: List<DeclaredSyncEvent>, val reason: String?)

/**
 * Aggiunge un evento dichiarato: fonte sconosciuta alla struttura,
 * istante non positivo, duplicato (fonte+istante+esito), conteggio
 * record negativo o codice/messaggio con separatori di persistenza
 * (| o a capo) = rifiuto senza modifiche, mai corretti ne' mappati;
 * codice/messaggio vuoti normalizzati a non dichiarati.
 */
fun addDeclaredSyncEvent(
    declared: List<DeclaredSyncEvent>,
    event: DeclaredSyncEvent,
): SyncEventsResult {
    val sourceId = event.sourceId.trim()
    if (SyncSourcesSpec.none { it.id == sourceId })
        return SyncEventsResult(declared, "Fonte «$sourceId» sconosciuta alla struttura: rifiutata, mai mappata a indovinare")
    if (event.atMillis <= 0L)
        return SyncEventsResult(declared, "Istante ${event.atMillis} non positivo: rifiutato, mai corretto")
    if (event.records != null && event.records < 0)
        return SyncEventsResult(declared, "Conteggio record negativo (${event.records}): rifiutato, mai corretto")
    val code = event.errorCode?.trim()?.takeIf { it.isNotEmpty() }
    val message = event.errorMessage?.trim()?.takeIf { it.isNotEmpty() }
    if ((code != null && (code.contains('|') || code.contains('\n'))) ||
        (message != null && (message.contains('|') || message.contains('\n'))))
        return SyncEventsResult(declared, "Codice o messaggio con separatori non ammessi (| o a capo): rifiutato, mai riscritto in silenzio")
    val clean = DeclaredSyncEvent(sourceId, event.outcome, event.atMillis, code, message, event.records)
    if (declared.any { it.sourceId == clean.sourceId && it.atMillis == clean.atMillis && it.outcome == clean.outcome })
        return SyncEventsResult(declared, "Evento duplicato (stessa fonte, istante ed esito): rifiutato, vale la prima dichiarazione")
    return SyncEventsResult(declared + clean, null)
}

/** Rimozione di un evento non dichiarato (fonte+istante+esito) = rifiuto senza modifiche. */
fun removeDeclaredSyncEvent(
    declared: List<DeclaredSyncEvent>,
    sourceId: String,
    outcome: SyncOutcome,
    atMillis: Long,
): SyncEventsResult {
    val k = sourceId.trim()
    if (declared.none { it.sourceId == k && it.outcome == outcome && it.atMillis == atMillis })
        return SyncEventsResult(declared, "Evento «$k» $outcome a $atMillis non dichiarato: rimozione rifiutata")
    return SyncEventsResult(declared.filterNot { it.sourceId == k && it.outcome == outcome && it.atMillis == atMillis }, null)
}

/** Istante di riferimento dichiarato: non positivo o non numerico = 0 (NON dichiarato), mai presunto. */
fun parseReferenceNowMillis(raw: String?): Long =
    raw?.trim()?.toLongOrNull()?.takeIf { it > 0L } ?: 0L

interface SyncStatusStore {
    fun readEventsRaw(): String?
    fun writeEventsRaw(raw: String)
    fun readReferenceRaw(): String?
    fun writeReferenceRaw(raw: String)
}

fun persistSyncStatusData(
    store: SyncStatusStore,
    events: List<DeclaredSyncEvent>,
    referenceNowMillis: Long,
    message: String = "Eventi sync dichiarati salvati su questo dispositivo",
): SyncStatusUiState {
    store.writeEventsRaw(serializeSyncEvents(events))
    store.writeReferenceRaw(if (referenceNowMillis > 0L) referenceNowMillis.toString() else "")
    return buildSyncStatusUiState(events, referenceNowMillis).copy(savedMessage = message)
}
