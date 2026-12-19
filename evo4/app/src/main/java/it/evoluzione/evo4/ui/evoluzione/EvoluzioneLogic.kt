package it.evoluzione.evo4.ui.evoluzione

import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.evoluzione.SourceStatus

/**
 * Logica pura della sezione «Evoluzione» (modulo dati espandibile, GOAL):
 * catalogo fonti con cosa forniscono e come si collegano, stato onesto delle
 * fonti (mai «collegata» se non lo è) e riepilogo sync dal watermark reale.
 * Nessun testo inventa dati, ultime sync o collegamenti non avvenuti.
 */
data class SourceCatalogEntry(
    val source: DataSource,
    val provides: List<String>,
    val howItConnects: String,
    val note: String? = null,
)

val EvoluzioneCatalog: List<SourceCatalogEntry> = listOf(
    SourceCatalogEntry(
        DataSource.HEALTH_CONNECT,
        listOf("Passi", "Sonno", "Attività", "Frequenza cardiaca"),
        "Lettura sul telefono via Health Connect",
    ),
    SourceCatalogEntry(
        DataSource.ZEPP_BILANCIA,
        listOf("Peso", "Composizione corporea"),
        "Bilancia Zepp via Health Connect, aggiornamento automatico",
    ),
    SourceCatalogEntry(
        DataSource.FITBIT_SERVER,
        listOf("Passi", "Cuore", "Sonno", "Attività"),
        "Aggancio diretto Fitbit Web API lato server (Supabase), senza Google Fit",
        note = "Dettaglio minuto-per-minuto: serve approvazione Fitbit aggiuntiva, da verificare",
    ),
)

data class SourceRow(
    val label: String,
    val connected: Boolean,
    val statusText: String,
    val providesText: String,
    val howItConnects: String,
    val note: String?,
)

data class EvoluzioneUiState(
    val headerText: String,
    val syncText: String,
    val rows: List<SourceRow>,
    val connectedCount: Int,
)

/**
 * @param statuses stato reale delle fonti (vuoto = nessuna collegata)
 * @param syncWatermarkId ultimo id change_log applicato in locale; null = sync mai eseguita
 * @param localDays giorni con dati presenti in locale (Room); 0 = archivio locale vuoto
 */
fun buildEvoluzioneState(
    statuses: List<SourceStatus>,
    syncWatermarkId: Long?,
    localDays: Int,
): EvoluzioneUiState {
    val bySource = statuses.associateBy { it.source }
    val rows = EvoluzioneCatalog.map { entry ->
        val connected = bySource[entry.source]?.connected == true
        SourceRow(
            label = entry.source.label,
            connected = connected,
            statusText = if (connected) "Collegata" else "Non collegata",
            providesText = entry.provides.joinToString(" · "),
            howItConnects = entry.howItConnects,
            note = entry.note,
        )
    }
    val connectedCount = rows.count { it.connected }
    val headerText = when {
        connectedCount == 0 && localDays > 0 ->
            "Nessuna fonte collegata: i dati presenti sono solo quelli già sul telefono"
        connectedCount == 0 ->
            "Nessuna fonte collegata e nessun dato locale: collega una fonte per iniziare"
        connectedCount == rows.size -> "Tutte le fonti previste sono collegate"
        else -> "$connectedCount fonti collegate su ${rows.size} previste"
    }
    val syncText = if (syncWatermarkId == null) {
        "Sync mai eseguita su questo dispositivo"
    } else {
        "Ultima sync applicata: change_log fino a id $syncWatermarkId"
    }
    return EvoluzioneUiState(headerText, syncText, rows, connectedCount)
}

/** Stato attuale reale dell'app: nessuna fonte collegata, trasporto client non ancora attivo. */
fun currentEvoluzioneState(localDays: Int, syncWatermarkId: Long?): EvoluzioneUiState =
    buildEvoluzioneState(emptyList(), syncWatermarkId, localDays)
