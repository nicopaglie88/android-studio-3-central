package it.evoluzione.evo4.data.health

/**
 * Dichiarazioni di manifest richieste da Health Connect (lotto 492,
 * correzione dal guasto provato sul campo il 2026-12-24 sulla build 811:
 * il contratto permessi tornava ISTANTANEAMENTE con insieme concesso VUOTO
 * e la schermata di sistema non compariva mai).
 *
 * Guida ufficiale Health Connect: senza l'activity che risponde a
 * ACTION_SHOW_PERMISSIONS_RATIONALE e senza l'activity-alias per
 * VIEW_PERMISSION_USAGE (Android 14+, dove Health Connect e' un modulo di
 * sistema) il flusso permessi non puo' aprire la schermata di sistema e la
 * richiesta si chiude subito senza concessioni. Logica pura: elenca le
 * dichiarazioni richieste e verifica la loro presenza nel testo del
 * manifest, cosi' il controllo e' ripetibile su host a ogni modifica.
 * Nessuna API Android in questo file.
 */
object HealthConnectManifestLogic {
    /** Azione dell'activity che spiega perche' l'app usa i dati (rationale). */
    const val ACTION_SHOW_PERMISSIONS_RATIONALE: String =
        "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"

    /** Azione dell'activity-alias richiesta da Android 14+ per i permessi sanitari. */
    const val ACTION_VIEW_PERMISSION_USAGE: String =
        "android.intent.action.VIEW_PERMISSION_USAGE"

    /** Categoria obbligatoria sull'intent-filter dell'activity-alias. */
    const val CATEGORY_HEALTH_PERMISSIONS: String =
        "android.intent.category.HEALTH_PERMISSIONS"

    /** Permesso che protegge l'activity-alias VIEW_PERMISSION_USAGE. */
    const val PERMISSION_START_VIEW_PERMISSION_USAGE: String =
        "android.permission.START_VIEW_PERMISSION_USAGE"

    /** Nome dell'activity rationale dichiarata nel manifest. */
    const val RATIONALE_ACTIVITY_NAME: String = ".PermissionsRationaleActivity"

    /** Nome dell'activity-alias dichiarata nel manifest. */
    const val PERMISSION_USAGE_ALIAS_NAME: String = ".ViewPermissionUsageActivity"

    /** Frammenti che il manifest deve contenere, in ordine di dichiarazione. */
    fun requiredFragments(): List<String> = listOf(
        RATIONALE_ACTIVITY_NAME,
        ACTION_SHOW_PERMISSIONS_RATIONALE,
        PERMISSION_USAGE_ALIAS_NAME,
        ACTION_VIEW_PERMISSION_USAGE,
        CATEGORY_HEALTH_PERMISSIONS,
        PERMISSION_START_VIEW_PERMISSION_USAGE,
    )

    /** Frammenti richiesti assenti dal testo del manifest dato (vuoto = completo). */
    fun missingDeclarations(manifestText: String): List<String> =
        requiredFragments().filter { fragment -> !manifestText.contains(fragment) }

    /** Il manifest dichiara tutto cio' che serve al flusso permessi Health Connect. */
    fun isComplete(manifestText: String): Boolean = missingDeclarations(manifestText).isEmpty()

    /**
     * Testo breve mostrato dall'activity rationale: cosa legge l'app e
     * perche', senza promesse e senza dati inventati.
     */
    fun rationaleText(): String =
        "EVO 4.0 legge da Health Connect, in sola lettura, passi, distanza, " +
            "piani, calorie attive, sonno, battito, battito a riposo, SpO2, " +
            "variabilita' del battito, peso e respiro. I dati servono a " +
            "mostrare in app lo storico e le analisi del tuo percorso; " +
            "senza questi permessi l'import da Health Connect non viene eseguito."
}
