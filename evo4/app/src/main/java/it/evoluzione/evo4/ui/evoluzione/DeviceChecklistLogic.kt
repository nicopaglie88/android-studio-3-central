package it.evoluzione.evo4.ui.evoluzione

/**
 * Passo 383 (fronte 4, preparazione collaudo checklist su
 * dispositivo): prontezza ONESTA delle voci trattabili
 * INC-01/03/04/09/10 e parte INC-12, coi soggetti REALI della
 * mappa checklist (hidden_files/checklist-evo4/mappa-checklist-evo4.csv):
 * INC-01 Aggiornamenti/OTA, INC-03 Backup/Export (backup gestito),
 * INC-04 Storici (parita' e storico legacy locale), INC-09
 * Evoluzione/Fonti (motore, storico metadati e Health Connect),
 * INC-10 Allegati (scrittura e trasferimento allegati), INC-12
 * checklist/tracciabilita'/backup delle prove (artefatto).
 *
 * Questa logica NON dichiara mai una voce «superata»: il collaudo
 * si passa solo sul dispositivo reale (Samsung di Nicola, solo
 * concordato). Qui si dichiara solo se il PREREQUISITO della voce
 * risulta da un esito reale di questa sessione d'app:
 * - PREREQUISITO_OK: un giro reale in questa sessione ha prodotto
 *   l'evidenza richiesta;
 * - IN_ATTESA: il prerequisito manca e viene NOMINATO, mai
 *   presunto da uno stato dichiarato a mano;
 * - PARZIALE: la voce e' coperta solo in parte (INC-12), con la
 *   parte mancante dichiarata.
 * Le voci legacy dichiarate non applicabili in work-state
 * (INC-02/05/06/07/08/11) NON sono incluse: mai resuscitate.
 */

/** Evidenze reali di sessione: true solo da giri reali riusciti. */
data class ChecklistEvidence(
    val rawReadOk: Boolean = false,
    val hcImportOk: Boolean = false,
    val freshnessRealOk: Boolean = false,
    val localDataPresent: Boolean = false,
    /** Build successiva disponibile per la prova OTA sul dispositivo: mai presunta. */
    val otaNextBuildAvailable: Boolean = false,
    /** Scrittura/trasferimento allegato reale avvenuti in sessione: mai presunti. */
    val attachmentTransferOk: Boolean = false,
    /** Dettaglio del mancante INC-01 dalla derivazione 384; null = testo generico. */
    val otaMissingDetail: String? = null,
    /** Dettaglio del mancante INC-10 dalla derivazione 384; null = testo generico. */
    val attachmentMissingDetail: String? = null,
    /** Esito derivazione INC-03 (passo 385); null = ripiego su localDataPresent (383). */
    val backupOk: Boolean? = null,
    /** Esito derivazione INC-04 (passo 385); null = ripiego su localDataPresent (383). */
    val storiciOk: Boolean? = null,
    /** Dettaglio del mancante INC-03 dalla derivazione 385; null = testo generico. */
    val backupMissingDetail: String? = null,
    /** Dettaglio del mancante INC-04 dalla derivazione 385; null = testo generico. */
    val storiciMissingDetail: String? = null,
    /** Esito derivazione INC-09 (passo 386); null = ripiego 383 (HC+grezzi). */
    val inc09Ok: Boolean? = null,
    /** Dettaglio del mancante INC-09 dalla derivazione 386; null = testo generico. */
    val inc09MissingDetail: String? = null,
    /** Dettaglio INC-12 (parte) dalla derivazione 386; null = testo 383. */
    val traceabilityDetail: String? = null,
)

enum class ChecklistReadiness { PREREQUISITO_OK, IN_ATTESA, PARZIALE }

data class ChecklistItemState(
    val code: String,
    val subject: String,
    val readiness: ChecklistReadiness,
    val detail: String,
)

data class DeviceChecklistState(
    val items: List<ChecklistItemState>,
    val readyCount: Int,
    val waitingCount: Int,
    val partialCount: Int,
    /** Testo breve per la vista: mai «collaudo superato». */
    val summaryText: String,
)

fun buildDeviceChecklist(evidence: ChecklistEvidence): DeviceChecklistState {
    fun item(code: String, subject: String, ok: Boolean, okDetail: String, missing: String) =
        if (ok) ChecklistItemState(code, subject, ChecklistReadiness.PREREQUISITO_OK, okDetail)
        else ChecklistItemState(code, subject, ChecklistReadiness.IN_ATTESA, missing)
    val items = listOf(
        item(
            "INC-01", "Aggiornamenti/OTA",
            evidence.otaNextBuildAvailable,
            "build successiva disponibile: prerequisito presente, installazione sopra e verifica OTA restano da collaudare sul dispositivo",
            evidence.otaMissingDetail
                ?: "manca una build successiva da installare sopra sul dispositivo per la prova OTA",
        ),
        item(
            "INC-03", "Backup/Export (backup gestito)",
            evidence.backupOk ?: evidence.localDataPresent,
            "export non vuoto costruito e checksum riverificato in questa sessione: prerequisito presente, backup gestito integrale resta da collaudare sul dispositivo",
            evidence.backupMissingDetail
                ?: "archivio locale senza giorni di dati: nessun contenuto reale da sottoporre a backup in questa sessione",
        ),
        item(
            "INC-04", "Storici (parita' e storico legacy locale)",
            evidence.storiciOk ?: evidence.localDataPresent,
            "storico locale reale letto in questa sessione: prerequisito presente, parita' col legacy resta da collaudare sul dispositivo",
            evidence.storiciMissingDetail
                ?: "nessuno storico locale presente in questa sessione per il confronto di parita'",
        ),
        item(
            "INC-09", "Evoluzione/Fonti (motore, storico metadati e Health Connect)",
            evidence.inc09Ok ?: (evidence.hcImportOk && evidence.rawReadOk),
            "import Health Connect, giro grezzi e ponte freschezza reale riusciti in questa sessione: prerequisito presente, collaudo sul dispositivo resta da fare",
            evidence.inc09MissingDetail
                ?: "serve che Health Connect e grezzi riescano nella stessa sessione (ora: HC=${if (evidence.hcImportOk) "ok" else "manca"}, grezzi=${if (evidence.rawReadOk) "ok" else "manca"})",
        ),
        item(
            "INC-10", "Allegati (scrittura e trasferimento allegati)",
            evidence.attachmentTransferOk,
            "scrittura/trasferimento allegato reali avvenuti in questa sessione: prerequisito presente, collaudo sul dispositivo resta da fare",
            evidence.attachmentMissingDetail
                ?: "scrittura/trasferimento di un allegato reale non ancora avvenuti in questa sessione",
        ),
        // INC-12: la parte trattabile e' la tracciabilita' delle
        // prove (questo indice di prontezza); il backup delle prove
        // come artefatto resta fuori, dichiarato.
        ChecklistItemState(
            "INC-12 (parte)", "Checklist, tracciabilita' e backup delle prove",
            ChecklistReadiness.PARZIALE,
            evidence.traceabilityDetail
                ?: "coperta solo la tracciabilita' delle prove (questo indice); il backup delle prove come artefatto resta fuori da questa preparazione, dichiarato",
        ),
    )
    val ready = items.count { it.readiness == ChecklistReadiness.PREREQUISITO_OK }
    val waiting = items.count { it.readiness == ChecklistReadiness.IN_ATTESA }
    val partial = items.count { it.readiness == ChecklistReadiness.PARZIALE }
    val summary = "Collaudo dispositivo (INC-01/03/04/09/10, parte INC-12): " +
        "$ready prerequisiti presenti, $waiting in attesa, $partial parziale — " +
        "nessuna voce dichiarata superata: il collaudo si passa solo sul dispositivo reale"
    return DeviceChecklistState(items, ready, waiting, partial, summary)
}

/**
 * Lotto 567 (audit A11): versione DA UTENTE dello stesso indice —
 * nomi semplici, nessun codice INC, nessun termine interno; i
 * conteggi sono gli stessi di [buildDeviceChecklist]. Il testo
 * tecnico completo resta in [deviceChecklistText] per Diagnostica
 * ed export delle prove, non piu' in primo piano in Evoluzione.
 */
fun deviceChecklistUserSubject(code: String): String = when {
    code.startsWith("INC-01") -> "Aggiornamenti"
    code.startsWith("INC-03") -> "Backup ed export"
    code.startsWith("INC-04") -> "Storici"
    code.startsWith("INC-09") -> "Fonti collegate"
    code.startsWith("INC-10") -> "Allegati"
    code.startsWith("INC-12") -> "Registro delle prove"
    else -> "Controllo"
}

fun deviceChecklistUserText(evidence: ChecklistEvidence): String {
    val state = buildDeviceChecklist(evidence)
    val sb = StringBuilder()
    sb.append("Controlli sul telefono: ${state.readyCount} pronti · ")
    sb.append("${state.waitingCount} in attesa · ${state.partialCount} parziale")
    sb.append(" — si completano provando l'app sul telefono.")
    for (item in state.items) {
        val label = when (item.readiness) {
            ChecklistReadiness.PREREQUISITO_OK -> "pronto da provare"
            ChecklistReadiness.IN_ATTESA -> "in attesa"
            ChecklistReadiness.PARZIALE -> "parziale"
        }
        sb.append("\n• ${deviceChecklistUserSubject(item.code)}: $label")
    }
    return sb.toString()
}

/** Riga completa per la vista: riepilogo + dettaglio per voce. */
fun deviceChecklistText(evidence: ChecklistEvidence): String {
    val state = buildDeviceChecklist(evidence)
    return state.summaryText + "\n" + state.items.joinToString("\n") {
        "• ${it.code} ${it.subject}: ${it.detail}"
    }
}
