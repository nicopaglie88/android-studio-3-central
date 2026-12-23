package it.evoluzione.evo4.ui.evoluzione

/**
 * Passo 386 (fronte 4, preparazione collaudo checklist):
 * derivazioni ONESTE per le due voci che i passi 383-385
 * alimentavano ancora in modo grezzo — INC-09 (Evoluzione/Fonti)
 * e la parte trattabile di INC-12 (tracciabilita' delle prove).
 *
 * Regole, mai derogate:
 * - INC-09: al passo 383 bastavano import HC + giro grezzi nella
 *   stessa sessione. Ora il prerequisito e' presente solo se nella
 *   stessa sessione sono riusciti TUTTI E TRE i giri reali delle
 *   fonti: import Health Connect, giro grezzi Google Health e
 *   ponte freschezza alimentato da letture reali (passo 380).
 *   Ogni giro mancante e' NOMINATO; la freschezza da misure
 *   dichiarate a mano non conta mai.
 * - INC-12 (parte): la voce resta SEMPRE parziale — il backup
 *   delle prove come artefatto resta fuori da questa preparazione,
 *   dichiarato, e nessuna derivazione lo promuove. Cambia solo il
 *   dettaglio: dichiara quante evidenze reali di sessione l'indice
 *   sta tracciando; con zero evidenze reali l'indice e' un guscio
 *   vuoto e il dettaglio lo dice, mai una tracciabilita' presunta.
 * Nessuna rete, nessuna presunzione: solo i fatti forniti contano.
 */

fun deriveFontiChecklistEvidence(
    hcImportOk: Boolean,
    rawReadOk: Boolean,
    freshnessRealOk: Boolean,
): ChecklistDerivation {
    val missing = mutableListOf<String>()
    if (!hcImportOk) missing += "import Health Connect non riuscito in questa sessione"
    if (!rawReadOk) missing += "giro grezzi Google Health non riuscito in questa sessione"
    if (!freshnessRealOk) missing += "ponte freschezza senza letture reali in questa sessione (le misure dichiarate a mano non contano)"
    return if (missing.isEmpty()) ChecklistDerivation(true, null)
    else ChecklistDerivation(false, "fonti incomplete per la prova INC-09: " + missing.joinToString("; "))
}

fun deriveTraceabilityChecklistDetail(
    realEvidenceCount: Int,
): String = when {
    realEvidenceCount <= 0 ->
        "coperta solo la tracciabilita' delle prove (questo indice), ma in questa sessione nessuna evidenza reale e' stata registrata: indice vuoto, tracciabilita' non dimostrata; il backup delle prove come artefatto resta fuori, dichiarato"
    realEvidenceCount == 1 ->
        "coperta solo la tracciabilita' delle prove (questo indice): 1 evidenza reale registrata in questa sessione; il backup delle prove come artefatto resta fuori, dichiarato"
    else ->
        "coperta solo la tracciabilita' delle prove (questo indice): $realEvidenceCount evidenze reali registrate in questa sessione; il backup delle prove come artefatto resta fuori, dichiarato"
}
