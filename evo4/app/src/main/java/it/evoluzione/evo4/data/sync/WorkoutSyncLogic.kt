package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Payload di sync schede/sedute verso Neon — lotto 498.
 *
 * Le tabelle server (evoluzione.workout_plans, workout_plan_days,
 * workout_plan_exercises, workout_sessions, workout_session_exercises,
 * workout_sets) sono state create su Neon in questo lotto dallo
 * script hidden_files/schede-sedute-ddl-neon.sql: specchio 1:1 del
 * modello locale, RLS owner-only come le altre tabelle, grant CRUD
 * ad authenticated. Qui vive SOLO la logica pura di costruzione
 * delle righe/richieste PostgREST (upsert idempotente sulle PK
 * client: UUID scheda/seduta e posizioni), verificabile su host.
 * L'invio effettivo dal repository e' il passo successivo dichiarato
 * in work-state: finche' non e' cablato, nessuna sync server delle
 * sedute viene dichiarata attiva.
 *
 * Ordine di invio obbligato dai vincoli FK: plans -> plan_days ->
 * plan_exercises -> sessions -> session_exercises -> sets.
 */
object WorkoutSyncLogic {

    val TABLES_IN_ORDER: List<String> = listOf(
        "workout_plans", "workout_plan_days", "workout_plan_exercises",
        "workout_sessions", "workout_session_exercises", "workout_sets",
    )

    /** Righe PostgREST (JSON) per una scheda completa, in ordine FK. */
    fun planRows(plan: WorkoutPlanRecord): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        rows += "workout_plans" to obj(
            "id" to str(plan.id), "name" to str(plan.name), "notes" to strOrNull(plan.notes),
            "is_active" to bool(plan.isActive),
            "created_at" to str(plan.createdAt), "updated_at" to str(plan.updatedAt),
        )
        for (day in plan.days) {
            rows += "workout_plan_days" to obj(
                "plan_id" to str(plan.id), "position" to int(day.position), "label" to str(day.label),
            )
            for (ex in day.exercises) {
                rows += "workout_plan_exercises" to obj(
                    "plan_id" to str(plan.id), "day_position" to int(day.position),
                    "position" to int(ex.position), "exercise_name" to str(ex.exerciseName),
                    "target_sets" to intOrNull(ex.targetSets), "target_reps" to strOrNull(ex.targetReps),
                    "target_weight_kg" to numOrNull(ex.targetWeightKg),
                    "rest_seconds" to intOrNull(ex.restSeconds), "notes" to strOrNull(ex.notes),
                )
            }
        }
        return rows
    }

    /** Righe PostgREST (JSON) per una seduta completa, in ordine FK. */
    fun sessionRows(session: WorkoutSessionRecord): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()
        rows += "workout_sessions" to obj(
            "id" to str(session.id), "plan_id" to strOrNull(session.planId),
            "plan_day_position" to intOrNull(session.planDayPosition),
            "plan_day_label" to strOrNull(session.planDayLabel),
            "session_date" to str(session.sessionDate),
            "started_at" to strOrNull(session.startedAt), "ended_at" to strOrNull(session.endedAt),
            "status" to str(session.status.name), "notes" to strOrNull(session.notes),
            "external_request_id" to str(session.externalRequestId),
        )
        for (ex in session.exercises) {
            rows += "workout_session_exercises" to obj(
                "session_id" to str(session.id), "position" to int(ex.position),
                "exercise_name" to str(ex.exerciseName),
                "rest_seconds" to intOrNull(ex.restSeconds), "notes" to strOrNull(ex.notes),
            )
            for (set in ex.sets) {
                rows += "workout_sets" to obj(
                    "session_id" to str(session.id), "exercise_position" to int(ex.position),
                    "position" to int(set.position), "reps" to intOrNull(set.reps),
                    "weight_kg" to numOrNull(set.weightKg), "completed" to bool(set.completed),
                    "rpe" to numOrNull(set.rpe),
                )
            }
        }
        return rows
    }

    /**
     * Richiesta di upsert PostgREST per una riga: merge-duplicates
     * sulla PK della tabella (idempotenza: reinvio = aggiornamento,
     * mai duplicato). Null senza JWT (nessuna richiesta parte).
     */
    fun buildUpsertRequest(config: NeonRestConfig, table: String, rowJson: String): NeonHttpRequest? {
        require(table in TABLES_IN_ORDER) { "Tabella workout non ammessa: $table" }
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "POST",
            url = "$base/$table",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
                "Content-Profile" to config.schema,
                "Content-Type" to "application/json",
                "Prefer" to "resolution=merge-duplicates,return=minimal",
            ),
            body = rowJson,
        )
    }

    /** Conteggio righe per tabella di un invio completo (schede + sedute): per il riepilogo onesto. */
    fun rowCounts(plans: List<WorkoutPlanRecord>, sessions: List<WorkoutSessionRecord>): Map<String, Int> {
        val counts = LinkedHashMap<String, Int>()
        for (table in TABLES_IN_ORDER) counts[table] = 0
        for (plan in plans) for ((table, _) in planRows(plan)) counts[table] = counts.getValue(table) + 1
        for (session in sessions) for ((table, _) in sessionRows(session)) counts[table] = counts.getValue(table) + 1
        return counts
    }

    // --- Costruzione JSON minimale (stesso pattern del resto dell'app) ---

    private fun obj(vararg fields: Pair<String, String>): String =
        fields.joinToString(",", "{", "}") { (k, v) -> "\"$k\":$v" }

    private fun str(value: String): String = "\"" + escape(value) + "\""
    private fun strOrNull(value: String?): String = value?.let { str(it) } ?: "null"
    private fun int(value: Int): String = value.toString()
    private fun intOrNull(value: Int?): String = value?.toString() ?: "null"
    private fun numOrNull(value: Double?): String = value?.let {
        if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
    } ?: "null"
    private fun bool(value: Boolean): String = if (value) "true" else "false"

    private fun escape(value: String): String {
        val sb = StringBuilder()
        for (c in value) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
            }
        }
        return sb.toString()
    }

    // --- Lotto 499/500: esito invio, verifica conteggi, testi onesti ---

    /** Righe complete (schede + sedute) in ordine FK stretto per tabella. */
    fun allRows(plans: List<WorkoutPlanRecord>, sessions: List<WorkoutSessionRecord>): List<Pair<String, String>> {
        val byTable = TABLES_IN_ORDER.associateWith { mutableListOf<String>() }
        for (plan in plans) for ((t, r) in planRows(plan)) byTable.getValue(t) += r
        for (session in sessions) for ((t, r) in sessionRows(session)) byTable.getValue(t) += r
        return TABLES_IN_ORDER.flatMap { t -> byTable.getValue(t).map { t to it } }
    }

    /** Sintesi onesta dell'invio: SENT solo se ogni riga e' stata accettata (2xx). */
    fun summarize(sent: Int, total: Int, failedTable: String?, httpStatus: Int?): WorkoutSyncResult {
        val outcome = when {
            total == 0 -> WorkoutSyncOutcome.EMPTY
            sent == total -> WorkoutSyncOutcome.SENT
            sent > 0 -> WorkoutSyncOutcome.PARTIAL
            else -> WorkoutSyncOutcome.FAILED
        }
        return WorkoutSyncResult(outcome, sent, total, failedTable, httpStatus)
    }

    /** Testo di stato per Evoluzione: mai «sincronizzato» senza invio completo (+ verifica se presente). */
    fun statusText(result: WorkoutSyncResult): String = when (result.outcome) {
        WorkoutSyncOutcome.NO_SESSION -> "Schede e sedute NON inviate: nessuna sessione attiva."
        WorkoutSyncOutcome.NOT_CONFIGURED -> "Invio schede e sedute non configurato su questo dispositivo."
        WorkoutSyncOutcome.EMPTY -> "Schede e sedute: nulla da inviare (nessuna scheda o seduta locale)."
        WorkoutSyncOutcome.SENT ->
            if (result.verified == true) "Schede e sedute inviate su Neon: ${result.sentRows} righe, conteggi riletti e coincidenti."
            else "Schede e sedute inviate su Neon: ${result.sentRows} righe accettate; verifica dei conteggi non riuscita, invio da riprovare al prossimo aggiornamento."
        WorkoutSyncOutcome.PARTIAL -> "Invio schede e sedute PARZIALE: ${result.sentRows} di ${result.totalRows} righe accettate, arresto alla tabella ${result.failedTable ?: "?"} (HTTP ${result.httpStatus ?: "rete"}). Le righe accettate restano; il resto si reinvia senza duplicati."
        WorkoutSyncOutcome.FAILED -> "Invio schede e sedute NON riuscito (tabella ${result.failedTable ?: "?"}, HTTP ${result.httpStatus ?: "rete"}): dati conservati sul telefono, nessun invio dichiarato."
    }

    /** Richiesta GET conteggio esatto PostgREST per la verifica post-invio (lotto 500). */
    fun buildCountRequest(config: NeonRestConfig, table: String): NeonHttpRequest? {
        require(table in TABLES_IN_ORDER) { "Tabella workout non ammessa: $table" }
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "GET",
            url = "$base/$table?select=*",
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

    /** Totale da header Content-Range ("0-0/42" o forma asterisco/42): null se il formato non e' leggibile. */
    fun parseContentRangeTotal(header: String?): Int? {
        if (header.isNullOrBlank()) return null
        val slash = header.lastIndexOf('/')
        if (slash < 0) return null
        return header.substring(slash + 1).trim().toIntOrNull()
    }

    /** Verifica: true solo se OGNI tabella riletta coincide col conteggio atteso. */
    fun countsMatch(expected: Map<String, Int>, actual: Map<String, Int?>): Boolean =
        TABLES_IN_ORDER.all { t -> actual[t] != null && actual[t] == (expected[t] ?: 0) }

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
    ): Map<String, Int> = expectedCounts(rowCounts(plans, sessions), manualRowsOnServer)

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

enum class WorkoutSyncOutcome { NO_SESSION, NOT_CONFIGURED, EMPTY, SENT, PARTIAL, FAILED }

data class WorkoutSyncResult(
    val outcome: WorkoutSyncOutcome,
    val sentRows: Int = 0,
    val totalRows: Int = 0,
    val failedTable: String? = null,
    val httpStatus: Int? = null,
    val counts: Map<String, Int> = emptyMap(),
    val verified: Boolean? = null,
)
