package it.evoluzione.evo4.ui.prove

/**
 * Logica pura del PIANO DI COLLAUDO SU DISPOSITIVO (passo 344,
 * fronte 4: preparazione collaudo checklist INC-01/03/04/09/10 e
 * parte INC-12, secondo la mappa checklist EVO 4.0).
 * - nessuna rete/Android API: il piano e' un elenco FISSO e
 *   dichiarato in codice, una voce per ognuna delle 6 voci INC
 *   ancora «Da collaudare (build/dispositivo)»; le voci INC legacy
 *   non applicabili (INC-02/05/06/07/08/11) sono FUORI piano: mai
 *   aggiunte in silenzio;
 * - ogni voce dichiara: area della mappa, prerequisiti (id stabili),
 *   passi di collaudo nell'ordine, criteri di superamento e tipi di
 *   prova richiesti (stessi EvidenceKind della tracciabilita');
 * - NESSUNA voce e' eseguibile nei run automatici: il Samsung
 *   personale di Nicola e' ammesso solo per collaudi concordati
 *   (executableInAutomaticRuns=false per ogni voce, con motivo);
 * - il piano da solo non collauda nulla: prepara l'esecuzione reale
 *   e dichiara cosa manca, mai un esito.
 */

data class DeviceTestItemPlan(
    val itemId: String,
    val title: String,
    val area: String,
    val prerequisiteIds: List<String>,
    val steps: List<String>,
    val passCriteria: List<String>,
    val requiredEvidenceKindIds: List<String>,
    /** Mai eseguibile nei run automatici: Samsung personale solo per collaudi concordati. */
    val executableInAutomaticRuns: Boolean = false,
    val automaticRunBlockReason: String,
)

private const val BLOCK_REASON =
    "Samsung personale di Nicola: collaudo solo se concordato, mai nei run automatici"

val DeviceTestPlan: List<DeviceTestItemPlan> = listOf(
    DeviceTestItemPlan(
        itemId = "INC-01",
        title = "Aggiornamenti/OTA: installazione sopra la versione precedente",
        area = "Aggiornamenti/OTA",
        prerequisiteIds = listOf("release_firma_fissa", "apk_su_drive", "dispositivo_concordato"),
        steps = listOf(
            "Installare la release precedente e aprirla una volta",
            "Installare sopra la nuova release dal link Drive senza disinstallare",
            "Verificare che dati e impostazioni restino presenti dopo l'aggiornamento",
            "Aprire la sezione Aggiornamenti e controllare versione/build dichiarate",
        ),
        passCriteria = listOf(
            "Installazione sopra riuscita senza disinstallazione",
            "Dati presenti dopo l'aggiornamento",
            "Versione/build in app uguali alla release installata",
        ),
        requiredEvidenceKindIds = listOf("dispositivo", "build"),
        automaticRunBlockReason = BLOCK_REASON,
    ),
    DeviceTestItemPlan(
        itemId = "INC-03",
        title = "Backup gestito: creazione e ripristino integrale",
        area = "Backup/Export",
        prerequisiteIds = listOf("dati_reali_presenti", "dispositivo_concordato"),
        steps = listOf(
            "Creare il backup gestito dall'app",
            "Verificare che il backup risulti ritrovabile dove dichiarato",
            "Ripristinare il backup su installazione pulita",
            "Confrontare storico e allegati dopo il ripristino",
        ),
        passCriteria = listOf(
            "Backup creato senza errori dichiarati",
            "Ripristino completato",
            "Storico presente dopo il ripristino, senza duplicati dichiarati",
        ),
        requiredEvidenceKindIds = listOf("dispositivo", "dati_reali"),
        automaticRunBlockReason = BLOCK_REASON,
    ),
    DeviceTestItemPlan(
        itemId = "INC-04",
        title = "Storici: parita' e storico legacy locale",
        area = "Storici",
        prerequisiteIds = listOf("dati_reali_presenti", "dispositivo_concordato"),
        steps = listOf(
            "Aprire gli storici per anno, mese e settimana sulla finestra reale dei dati",
            "Confrontare i totali mostrati con i dati grezzi dichiarati della stessa finestra",
            "Verificare che nessun blocco pluriennale astratto compaia nei riepiloghi",
        ),
        passCriteria = listOf(
            "Totali degli storici uguali ai grezzi della stessa finestra",
            "Riepiloghi ancorati alla finestra reale, nessun blocco astratto",
        ),
        requiredEvidenceKindIds = listOf("dispositivo", "dati_reali"),
        automaticRunBlockReason = BLOCK_REASON,
    ),
    DeviceTestItemPlan(
        itemId = "INC-09",
        title = "Evoluzione/Fonti: motore, storico metadati e Health Connect",
        area = "Evoluzione/Fonti",
        prerequisiteIds = listOf("permessi_health_connect", "fitbit_sincronizzato", "dispositivo_concordato"),
        steps = listOf(
            "Concedere i permessi Health Connect da Evoluzione",
            "Sincronizzare il Fitbit Air con Google Health",
            "Verificare in Evoluzione l'ultima sincronizzazione reale per fonte",
            "Verificare che la fonte Zepp resti distinta dalle altre fonti",
        ),
        passCriteria = listOf(
            "Ultima sincronizzazione reale mostrata per fonte, mai dichiarata senza lettura",
            "Fonte Zepp distinta e visibile",
            "Nessun totale ottenuto sommando le fonti grezze per-fonte",
        ),
        requiredEvidenceKindIds = listOf("dispositivo", "dati_reali"),
        automaticRunBlockReason = BLOCK_REASON,
    ),
    DeviceTestItemPlan(
        itemId = "INC-10",
        title = "Allegati: scrittura e trasferimento",
        area = "Allegati",
        prerequisiteIds = listOf("dati_reali_presenti", "dispositivo_concordato"),
        steps = listOf(
            "Allegare un file a una voce dall'app",
            "Chiudere e riaprire l'app e verificare che l'allegato resti apribile",
            "Esportare e reimportare verificando che l'allegato segua la voce",
        ),
        passCriteria = listOf(
            "Allegato scritto e riaperto dopo il riavvio dell'app",
            "Allegato presente dopo export/import",
        ),
        requiredEvidenceKindIds = listOf("dispositivo", "artefatto"),
        automaticRunBlockReason = BLOCK_REASON,
    ),
    DeviceTestItemPlan(
        itemId = "INC-12",
        title = "Checklist: tracciabilita' e backup delle prove (parte trattabile)",
        area = "Backup/Export",
        prerequisiteIds = listOf("prove_delle_altre_voci", "dispositivo_concordato"),
        steps = listOf(
            "Registrare nella schermata Prove un riferimento per ogni voce collaudata",
            "Verificare che le voci senza riferimento restino dichiarate NON provate",
            "Eseguire il backup delle prove e verificarne la ritrovabilita'",
        ),
        passCriteria = listOf(
            "Ogni voce collaudata ha almeno un riferimento-prova dichiarato",
            "Nessuna voce senza prova risulta collaudata",
            "Backup delle prove eseguito e ritrovabile (mai presunto dalla sola tracciabilita')",
        ),
        requiredEvidenceKindIds = listOf("dispositivo", "artefatto"),
        automaticRunBlockReason = BLOCK_REASON,
    ),
)

/** Voci del piano, nell'ordine della mappa: solo le 6 da collaudare su build/dispositivo. */
val DeviceTestPlanItemIds: List<String> = DeviceTestPlan.map { it.itemId }

fun deviceTestPlanItem(itemId: String): DeviceTestItemPlan? =
    DeviceTestPlan.firstOrNull { it.itemId == itemId.trim() }
