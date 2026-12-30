package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Conteggi di verifica consapevoli del canale manuale E107 — lotto 969,
 * object dedicato dal lotto 970 (detekt TooManyFunctions su
 * WorkoutSyncLogic: il blocco 969 lo aveva portato a 21 funzioni,
 * soglia oggetti 20). Logica pura di costruzione dell'atteso corretto
 * e della richiesta di conteggio delle sole righe manuali, spostata
 * verbatim da WorkoutSyncLogic: comportamento invariato.
 */
object WorkoutManualCountLogic {

    // --- Lotto 969 (T6-45 seconda meta'): atteso consapevole del canale manuale E107 ---

    /**
     * Atteso di verifica consapevole del secondo canale scrittore di
     * workout_sessions: le righe manuali E107 (registro SharedPreferences,
     * NON Room — lotti 963/967) stanno sul server ma non nei record Room,
     * quindi l'atteso Room-only le faceva apparire come un eccesso e la
     * verifica falliva a ogni giro pur con invio completo. L'atteso
     * corretto somma a workout_sessions le righe manuali CONTEGGIATE sul
     * server (mai un valore supposto; mai negativo).
     */
    fun expectedCounts(
        plans: List<WorkoutPlanRecord>,
        sessions: List<WorkoutSessionRecord>,
        manualRowsOnServer: Int,
    ): Map<String, Int> = expectedCounts(WorkoutSyncLogic.rowCounts(plans, sessions), manualRowsOnServer)

    /** Stessa regola sulla mappa dei conteggi Room (forma usata dal client di verifica). */
    fun expectedCounts(counts: Map<String, Int>, manualRowsOnServer: Int): Map<String, Int> {
        val out = LinkedHashMap(counts)
        out["workout_sessions"] = (out["workout_sessions"] ?: 0) + maxOf(0, manualRowsOnServer)
        return out
    }

    /**
     * Richiesta GET conteggio esatto delle SOLE righe manuali E107 su
     * workout_sessions: filtro PostgREST sulle notes col prefisso del
     * canale manuale («E107v1|…»; il prefisso e' alfanumerico, l'unico
     * carattere da codificare e' «|» → %7C). Stessi header count=exact
     * di buildCountRequest. Null senza JWT o base.
     */
    fun buildManualCountRequest(config: NeonRestConfig): NeonHttpRequest? {
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "GET",
            url = "$base/$TABLE_MANUAL_COUNT?select=*&notes=like.${ManualSessionSyncLogic.NOTES_PREFIX}%7C*",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
                "Prefer" to "count=exact",
                "Range-Unit" to "items",
                "Range" to "0-0",
            ),
            body = null,
        )
    }

    private const val TABLE_MANUAL_COUNT: String = "workout_sessions"
}
