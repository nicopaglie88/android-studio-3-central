package it.evoluzione.evo4.data.health

/**
 * Richiesta permessi Health Connect (passo 29, logica pura): decide QUANDO
 * il launcher di sistema (PermissionController.createRequestPermissionResultContract,
 * cablato in MainActivity) può essere mostrato e cosa dichiarare DOPO la
 * risposta dell'utente. Nessuna lettura/scrittura dati avviene qui.
 *
 * Onestà:
 * - il pulsante di richiesta esiste SOLO se HC è AVAILABLE e manca almeno
 *   un permesso: con HC assente/da aggiornare il launcher non aprirebbe
 *   nulla di utile, e con tutti i permessi concessi non c'è nulla da chiedere;
 * - l'esito è calcolato dai permessi REALMENTE concessi restituiti dal
 *   contratto (Set<String>), non da ciò che è stato chiesto: concessione
 *   parziale = ancora non collegata, con il numero dei mancanti dichiarato;
 * - revocare/non concedere non è un errore silenzioso: resta lo stato
 *   «permessi mancanti», import non eseguito (HealthConnectImport).
 */
object HealthConnectPermissionRequest {
    /**
     * TASTO UNICO (Nicola, 2026-12-26 13:44): UN solo tasto per
     * consentire TUTTE le autorizzazioni mancanti in un solo flusso
     * di sistema — il launcher riceve l'intero insieme READ del
     * piano (permissionsToRequest), mai richieste una alla volta.
     */
    const val REQUEST_LABEL: String = "Consenti tutte le autorizzazioni"
    const val REQUESTING_LABEL: String = "Richiesta permessi in corso…"

    /** Permessi da passare al contratto: esattamente i READ_* di sola lettura del piano. */
    fun permissionsToRequest(): Set<String> = HealthConnectPlan.READ_PERMISSIONS

    /** Il launcher ha senso solo con HC disponibile e almeno un permesso mancante. */
    fun canRequest(availability: HcAvailability, missing: Set<String>): Boolean =
        availability == HcAvailability.AVAILABLE && missing.isNotEmpty()

    /**
     * Testo del pulsante: dichiara quanti permessi mancano, così l'utente
     * sa cosa sta per concedere prima di toccare.
     */
    fun requestText(availability: HcAvailability, missing: Set<String>): String? =
        if (!canRequest(availability, missing)) null
        else "$REQUEST_LABEL (${missing.size} di ${HealthConnectPlan.READ_PERMISSIONS.size} mancanti)"

    /** Permessi ancora mancanti dopo la risposta del sistema. */
    fun missingAfterResult(granted: Set<String>): Set<String> =
        HealthConnectPlan.missingPermissions(granted)

    /** Collegata dopo la risposta solo se non manca più nulla (e HC resta disponibile). */
    fun isConnectedAfterResult(availability: HcAvailability, granted: Set<String>): Boolean =
        HealthConnectImport.isConnected(availability, missingAfterResult(granted))

    /**
     * Esito dichiarato dopo la risposta: concessione piena / parziale /
     * nessuna concessione / HC non disponibile. Mai «collegata» se manca
     * anche un solo permesso.
     */
    fun outcomeText(availability: HcAvailability, granted: Set<String>): String {
        if (availability != HcAvailability.AVAILABLE) {
            return HealthConnectImport.statusText(availability, missingAfterResult(granted))
        }
        val missing = missingAfterResult(granted)
        return when {
            missing.isEmpty() ->
                "Permessi Health Connect concessi: fonte collegata, import disponibile"
            granted.isEmpty() ->
                "Nessun permesso Health Connect concesso: import non eseguito"
            else ->
                "Permessi concessi in parte: mancano ancora ${missing.size} di ${HealthConnectPlan.READ_PERMISSIONS.size}, import non eseguito"
        }
    }
}
