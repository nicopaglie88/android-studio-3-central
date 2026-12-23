package it.evoluzione.evo4.ui.evoluzione

/**
 * Passo 384 (fronte 4, preparazione collaudo checklist):
 * derivazione ONESTA delle due evidenze che il passo 383 lasciava
 * sempre false perche' nessun fornitore reale le alimentava —
 * INC-01 (build successiva OTA) e INC-10 (trasferimento allegato).
 *
 * Regole, mai derogate:
 * - INC-01: una versione «disponibile» DICHIARATA a mano nella
 *   schermata Aggiornamenti NON e' un'evidenza: il prerequisito e'
 *   presente solo se il canale OTA e' collegato E dal controllo
 *   risulta una build con codice superiore all'installata (codice
 *   installato leggibile). In ogni altro caso l'esito e' assente e
 *   il dettaglio NOMINA il pezzo mancante esatto.
 * - INC-10: il trasferimento e' avvenuto solo se almeno un allegato
 *   risulta nello stato «caricato» (UPLOADED) tra quelli forniti
 *   dal chiamante. Allegati solo locali o in coda NON contano; con
 *   i caricamenti disabilitati sul backend il dettaglio dichiara
 *   il blocco reale, non un generico «non ancora avvenuto».
 * Nessuna rete, nessuna presunzione: solo i fatti forniti contano.
 */

/** Esito di una derivazione: ok + dettaglio del mancante (null se ok). */
data class ChecklistDerivation(
    val ok: Boolean,
    val missingDetail: String?,
)

fun deriveOtaChecklistEvidence(
    channelConnected: Boolean,
    availableVersionCode: Long?,
    installedCode: Long,
): ChecklistDerivation = when {
    installedCode <= 0 -> ChecklistDerivation(
        false,
        "versione installata non leggibile in questa sessione: confronto OTA non calcolabile, mai presunto",
    )
    !channelConnected -> ChecklistDerivation(
        false,
        "canale OTA non collegato: un'eventuale versione disponibile e' solo dichiarata in schermata, mai un esito reale del canale — prerequisito assente",
    )
    availableVersionCode == null -> ChecklistDerivation(
        false,
        "canale OTA collegato ma nessun controllo in questa sessione ha restituito una versione successiva da installare sopra",
    )
    availableVersionCode <= installedCode -> ChecklistDerivation(
        false,
        "versione risultata dal canale (build $availableVersionCode) non superiore all'installata (build $installedCode): nessuna build successiva da installare sopra",
    )
    else -> ChecklistDerivation(true, null)
}

fun deriveAttachmentChecklistEvidence(
    uploadsEnabled: Boolean,
    uploadedCount: Int,
    localOnlyCount: Int,
    queuedCount: Int,
): ChecklistDerivation = when {
    uploadedCount > 0 -> ChecklistDerivation(true, null)
    !uploadsEnabled -> ChecklistDerivation(
        false,
        buildString {
            append("caricamento allegati disabilitato sul backend (regola solo-proprietario non applicabile): nessun trasferimento reale possibile in questa sessione")
            if (localOnlyCount > 0) append("; $localOnlyCount allegati solo locali, mai caricati")
        },
    )
    else -> ChecklistDerivation(
        false,
        "nessun allegato risulta caricato in questa sessione (caricati 0, in coda $queuedCount, solo locali $localOnlyCount): il trasferimento resta da provare",
    )
}
