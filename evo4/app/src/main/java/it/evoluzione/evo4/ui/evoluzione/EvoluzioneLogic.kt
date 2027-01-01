package it.evoluzione.evo4.ui.evoluzione

import it.evoluzione.evo4.data.sync.SyncSchedule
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
        "Bilancia Zepp via ponte cloud, aggiornamento automatico",
    ),
    SourceCatalogEntry(
        DataSource.GOOGLE_HEALTH,
        listOf("Passi", "Cuore", "Sonno", "Attività", "Peso"),
        "Dati scaricati dal server appena il Fitbit Air si aggiorna in Google Health, anche a telefono spento",
        note = "Il permesso Google va rinnovato spesso finché Google non approva l'app in modo definitivo",
    ),
)

data class SourceRow(
    val label: String,
    val connected: Boolean,
    val statusText: String,
    val providesText: String,
    val howItConnects: String,
    val note: String?,
    /** Orario «HH:mm» dell'ultimo aggiornamento del canale (lotto 977, scheda n. 32); null = nessuna marca reale in app per quel canale in questa sessione, nessun orario mostrato. */
    val lastUpdateText: String? = null,
)

/** Riga orario sulla card canale (lotto 977): presente SOLO con una marca reale; null = riga assente, mai un'ora inventata. */
fun sourceUpdateLine(lastUpdateText: String?): String? =
    lastUpdateText?.let { "Ultimo aggiornamento: $it" }

data class EvoluzioneUiState(
    val headerText: String,
    val syncText: String,
    val rows: List<SourceRow>,
    val connectedCount: Int,
    /** Esito dell'ultima sync manuale di QUESTA sessione; null = mai chiesta in questa sessione. */
    val lastSyncSummary: String? = null,
    /** True mentre una sync manuale è in corso: il pulsante si disattiva (niente doppie sync). */
    val syncRunning: Boolean = false,
    /** Politica reale della sync periodica WorkManager (SyncSchedule), mai un «attiva» generico. */
    val periodicText: String = SyncSchedule.scheduleText(),
    /** Stato reale Health Connect (HealthConnectImport.statusText); null = lettore non ancora interrogato. */
    val hcStatusText: String? = null,
    /** Esito dell'ultimo import HC di questa sessione; null = mai chiesto in questa sessione. */
    val hcSummary: String? = null,
    /** True mentre un import HC è in corso: il pulsante si disattiva (niente doppie letture). */
    val hcRunning: Boolean = false,
    /** True solo se il launcher permessi HC ha senso (HC disponibile e permessi mancanti, passo 29). */
    val hcCanRequestPermissions: Boolean = false,
    /** Testo pulsante richiesta permessi con conteggio mancanti; null = pulsante nascosto. */
    val hcRequestText: String? = null,
    /** Stato reale Google Health (GoogleHealthImport.statusText); null = orchestrazione non ancora interrogata. */
    val ghStatusText: String? = null,
    /** Esito dell'ultimo import Google Health di questa sessione; null = mai chiesto in questa sessione. */
    val ghSummary: String? = null,
    /** True mentre un import Google Health è in corso: il pulsante si disattiva (niente doppie letture). */
    val ghRunning: Boolean = false,
    /** Stato onesto lettura grezzi google_health_raw (GoogleHealthRawTransport.readinessText, passo 248); null = non interrogato. */
    val ghRawText: String? = null,
    /** True mentre un giro di lettura grezzi è in corso: il pulsante si disattiva (passo 249). */
    val ghRawRunning: Boolean = false,
    /** Etichetta pulsante grezzi con la finestra REALE del prossimo giro (passo 254); default = finestra base. */
    val ghRawImportLabel: String = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.RAW_IMPORT_LABEL,
    /** Prontezza collaudo dispositivo dagli esiti reali di sessione (passo 383); null = non calcolata. */
    val checklistText: String? = null,
    /** Dettaglio analisi tecnica del mattino (passo 471, MorningDetailLogic); null = non calcolata. */
    val morningText: String? = null,
    /** Stato onesto del tasto «Aggiorna» entrambi i canali (passo 479, ManualRefreshLogic); null = mai premuto in questa sessione. */
    val manualRefreshText: String? = null,
    /** True mentre il tasto «Aggiorna» sta eseguendo la rilettura locale: niente doppie richieste. */
    val manualRefreshRunning: Boolean = false,
    /** Orario «HH:mm» dell'ultimo aggiornamento dati esposto dal canale (lotto 911, E99/E82); null = nessun giro diretto con dati di freschezza in questa sessione. */
    val lastSourceUpdateText: String? = null,
    /** Orario «HH:mm» del solo canale Google Health (lotto 977, scheda n. 32): ultimi_punti/freschezza_elaborazione dell'ultimo giro diretto; null = marca assente. */
    val googleLastUpdateText: String? = null,
    /** Orario «HH:mm» del solo canale Zepp (lotto 977): zepp.ultima_pesata dell'ultimo giro diretto; null = marca assente. */
    val zeppLastUpdateText: String? = null,
    /** Scheda «Canale dati EVO» (mockup 72, rientro E128 lotto 1001): collegata solo se una sync è stata applicata su questo dispositivo (watermark reale). */
    val canaleConnected: Boolean = false,
    /** Marca «ultimo giro» del Canale: la più recente tra le marche reali dei canali; null = nessuna marca, resa «non nota». */
    val canaleLastUpdateText: String? = null,
    /** Stato onesto «Collega chat pasti» (lotto 839, E79); null = mai premuto in questa sessione. */
    val mealDelegateText: String? = null,
    /** True mentre la delega chat pasti è in corso: niente doppie deleghe. */
    val mealDelegateRunning: Boolean = false,
)

/** Etichetta del pulsante di sync manuale: dichiara la finestra reale sincronizzata. */
const val MANUAL_SYNC_LABEL: String = "Sincronizza ora (ultimi 7 giorni)"
const val MANUAL_SYNC_RUNNING_LABEL: String = "Sincronizzazione in corso…"
const val MANUAL_SYNC_DAYS: Int = 7

/**
 * @param statuses stato reale delle fonti (vuoto = nessuna collegata)
 * @param syncWatermarkId ultimo id change_log applicato in locale; null = sync mai eseguita
 * @param localDays giorni con dati presenti in locale (Room); 0 = archivio locale vuoto
 */
fun buildEvoluzioneState(
    statuses: List<SourceStatus>,
    syncWatermarkId: Long?,
    localDays: Int,
    lastSyncSummary: String? = null,
    syncRunning: Boolean = false,
    hcStatusText: String? = null,
    hcSummary: String? = null,
    hcRunning: Boolean = false,
    hcCanRequestPermissions: Boolean = false,
    hcRequestText: String? = null,
    ghStatusText: String? = null,
    ghSummary: String? = null,
    ghRunning: Boolean = false,
    ghRawText: String? = null,
    ghRawRunning: Boolean = false,
    ghRawImportLabel: String = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.RAW_IMPORT_LABEL,
    checklistText: String? = null,
    morningText: String? = null,
    manualRefreshText: String? = null,
    manualRefreshRunning: Boolean = false,
    googleUpdateText: String? = null,
    zeppUpdateText: String? = null,
): EvoluzioneUiState {
    val bySource = statuses.associateBy { it.source }
    val rows = EvoluzioneCatalog.map { entry ->
        val connected = bySource[entry.source]?.connected == true
        SourceRow(
            label = entry.source.label,
            connected = connected,
            statusText = if (entry.source == DataSource.HEALTH_CONNECT && hcStatusText != null) hcStatusText
                else if (entry.source == DataSource.GOOGLE_HEALTH && ghStatusText != null) ghStatusText
                else if (connected) "Collegata" else "Non collegata",
            providesText = entry.provides.joinToString(" · "),
            howItConnects = entry.howItConnects,
            note = entry.note,
            // Lotto 977: orario per canale SOLO dove la marca reale
            // esiste (Google Health e Zepp dal giro diretto); Health
            // Connect non ha marca strutturata in app: resta null.
            lastUpdateText = when (entry.source) {
                DataSource.GOOGLE_HEALTH -> googleUpdateText
                DataSource.ZEPP_BILANCIA -> zeppUpdateText
                else -> null
            },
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
        // Lotto 567 (audit A11): testo da utente, niente termini
        // interni (change_log/id) nella vista Evoluzione.
        "Ultima sincronizzazione applicata"
    }
    return EvoluzioneUiState(headerText, syncText, rows, connectedCount, lastSyncSummary, syncRunning,
        hcStatusText = hcStatusText, hcSummary = hcSummary, hcRunning = hcRunning,
        hcCanRequestPermissions = hcCanRequestPermissions, hcRequestText = hcRequestText,
        ghStatusText = ghStatusText, ghSummary = ghSummary, ghRunning = ghRunning,
        ghRawText = ghRawText, ghRawRunning = ghRawRunning, ghRawImportLabel = ghRawImportLabel,
        checklistText = checklistText, morningText = morningText,
        manualRefreshText = manualRefreshText, manualRefreshRunning = manualRefreshRunning,
        googleLastUpdateText = googleUpdateText, zeppLastUpdateText = zeppUpdateText,
        canaleConnected = syncWatermarkId != null,
        canaleLastUpdateText = listOfNotNull(googleUpdateText, zeppUpdateText).maxOrNull())
}

/** Stato attuale reale dell'app: nessuna fonte collegata finché un collegamento reale non esiste. */
fun currentEvoluzioneState(
    localDays: Int,
    syncWatermarkId: Long?,
    lastSyncSummary: String? = null,
    syncRunning: Boolean = false,
    statuses: List<SourceStatus> = emptyList(),
    hcStatusText: String? = null,
    hcSummary: String? = null,
    hcRunning: Boolean = false,
    hcCanRequestPermissions: Boolean = false,
    hcRequestText: String? = null,
    ghStatusText: String? = null,
    ghSummary: String? = null,
    ghRunning: Boolean = false,
    ghRawText: String? = null,
    ghRawRunning: Boolean = false,
    ghRawImportLabel: String = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.RAW_IMPORT_LABEL,
    checklistText: String? = null,
    morningText: String? = null,
    manualRefreshText: String? = null,
    manualRefreshRunning: Boolean = false,
    googleUpdateText: String? = null,
    zeppUpdateText: String? = null,
): EvoluzioneUiState =
    buildEvoluzioneState(statuses, syncWatermarkId, localDays, lastSyncSummary, syncRunning,
        hcStatusText, hcSummary, hcRunning, hcCanRequestPermissions, hcRequestText,
        ghStatusText, ghSummary, ghRunning, ghRawText, ghRawRunning, ghRawImportLabel, checklistText,
        morningText, manualRefreshText, manualRefreshRunning, googleUpdateText, zeppUpdateText)
