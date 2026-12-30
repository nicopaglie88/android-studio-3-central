package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.ui.sessioni.EffortAnalysis
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MatchVerdict
import it.evoluzione.evo4.ui.sessioni.MergedSession
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * Persistenza server delle sessioni manuali chiuse — lotto 963 (E107,
 * mandato di Nicola 2026-12-29 18:31), gemella della sync sedute Pesi
 * (lotti 498-503: WorkoutSyncLogic/WorkoutPullLogic su Neon Data API).
 *
 * RIUSO dichiarato (nessun canale nuovo, nessuna migrazione): la
 * sessione manuale chiusa diventa UNA riga della tabella esistente
 * `workout_sessions` — status COMPLETED, plan_id null (seduta libera),
 * id UUID DETERMINISTICO da (tipo|inizio|fine) che vale anche da
 * external_request_id: l'upsert merge-duplicates del canale Pesi e'
 * idempotente per costruzione, un reinvio aggiorna e non duplica.
 * Lo schema workout_sessions non ha colonne per tipo manuale,
 * verdetto, copertura e aggregati FC: il payload manuale completo
 * sta in `notes` col prefisso «E107v1|» (campi separati da '|',
 * nell'ordine: tipo, verdetto, copertura in millesimi, fonti '+',
 * campioni FC, FC media, FC max, minuti di zona separati da ',',
 * carico Edwards, respiro medio, base FC a riposo, distanza e
 * cadenza dell'automatica combaciante, nota di divergenza sanificata).
 * Le righe senza prefisso sono sedute Pesi: il pull manuale le
 * ignora, mai le interpreta.
 *
 * Onesta': risposta illeggibile = null (nessuna sessione inventata);
 * righe col prefisso ma corrotte = saltate e CONTEGGIATE; la
 * riconciliazione importa solo le chiavi (tipo|inizio|fine) assenti
 * in locale, il locale non viene mai sovrascritto dal pull.
 */
object ManualSessionSyncLogic {

    const val TABLE: String = "workout_sessions"
    const val NOTES_PREFIX: String = "E107v1"

    private val ZONE: ZoneId = ZoneId.of("Europe/Rome")

    /** Chiave di identita' di una sessione manuale chiusa. */
    fun manualKey(session: MergedSession): String =
        "${session.type.name}|${session.startSec}|${session.endSec}"

    /** UUID deterministico della riga server: stesso valore a ogni invio. */
    fun serverId(session: MergedSession): String =
        UUID.nameUUIDFromBytes("evo4-manual-session|${manualKey(session)}".toByteArray(Charsets.UTF_8)).toString()

    /** Payload completo della sessione nel campo notes della riga server. */
    fun encodeNotes(session: MergedSession): String {
        val e = session.effort
        val fields = listOf(
            NOTES_PREFIX,
            session.type.name,
            session.verdict.name,
            (session.coverage * 1000).toInt().toString(),
            session.sources.joinToString("+"),
            e.samples.toString(),
            e.avgHr?.toString() ?: "-",
            e.maxHr?.toString() ?: "-",
            e.zoneMinutes.joinToString(","),
            e.edwardsLoad.toString(),
            e.avgBreathPerMin?.toString() ?: "-",
            e.restingHrBaseBpm?.toString() ?: "-",
            session.autoDistanceMeters?.toString() ?: "-",
            session.autoAvgCadencePerMin?.toString() ?: "-",
            (session.divergenceNote ?: "").replace('|', '/').replace('\n', ' '),
        )
        return fields.joinToString("|")
    }

    /** Riga PostgREST (tabella, JSON) per la sessione manuale chiusa. */
    fun serverRow(session: MergedSession): Pair<String, String> {
        val id = serverId(session)
        val row = obj(
            "id" to str(id),
            "plan_id" to "null",
            "plan_day_position" to "null",
            "plan_day_label" to "null",
            "session_date" to str(Instant.ofEpochSecond(session.startSec).atZone(ZONE).toLocalDate().toString()),
            "started_at" to str(Instant.ofEpochSecond(session.startSec).toString()),
            "ended_at" to str(Instant.ofEpochSecond(session.endSec).toString()),
            "status" to str("COMPLETED"),
            "notes" to str(encodeNotes(session)),
            "external_request_id" to str(id),
        )
        return TABLE to row
    }

    /**
     * Sessioni manuali da una risposta PostgREST di workout_sessions.
     * Null se il corpo non e' un array leggibile. Le righe non-E107
     * (sedute Pesi) sono ignorate; quelle E107 corrotte contate.
     */
    fun parseServerSessions(json: String?): ManualServerSessions? {
        val rows = WorkoutPullLogic.parseTable(json) ?: return null
        val sessions = ArrayList<MergedSession>()
        var skipped = 0
        for (row in rows) {
            val notes = row["notes"] as? String
            if (notes == null || !notes.startsWith("$NOTES_PREFIX|")) continue
            val decoded = runCatching { decodeRow(row, notes) }.getOrNull()
            if (decoded == null) skipped++ else sessions += decoded
        }
        return ManualServerSessions(sessions, skipped)
    }

    private fun decodeRow(row: Map<String, Any?>, notes: String): MergedSession? {
        val p = notes.split("|")
        if (p.size != 15) return null
        val start = (row["started_at"] as? String)?.let { Instant.parse(it).epochSecond } ?: return null
        val end = (row["ended_at"] as? String)?.let { Instant.parse(it).epochSecond } ?: return null
        if (end <= start) return null
        val zones = p[8].split(",").map { it.toDouble() }
        if (zones.size != 4) return null
        return MergedSession(
            type = ManualSessionType.valueOf(p[1]),
            startSec = start, endSec = end,
            sources = p[4].split("+").filter { it.isNotBlank() }.toSet().ifEmpty { setOf("MANUALE") },
            verdict = MatchVerdict.valueOf(p[2]),
            coverage = p[3].toInt() / 1000.0,
            divergenceNote = p[14].ifBlank { null },
            effort = EffortAnalysis(
                samples = p[5].toInt(),
                avgHr = p[6].toIntOrNull(), maxHr = p[7].toIntOrNull(),
                zoneMinutes = zones, edwardsLoad = p[9].toDouble(),
                avgBreathPerMin = p[10].toDoubleOrNull(),
                restingHrBaseBpm = p[11].toIntOrNull(),
            ),
            autoDistanceMeters = p[12].toDoubleOrNull(),
            autoAvgCadencePerMin = p[13].toIntOrNull(),
        )
    }

    /**
     * Guarigione (lotto 967, fuga T6-45): sessioni chiuse locali il cui
     * id server deterministico e' ASSENTE tra le pulled — sono da
     * reinviare (upsert idempotente su serverId: nessun duplicato).
     * Copre sia le righe cancellate per errore sul server (es. dal
     * piano specchio prima della protezione 967) sia gli invii alla
     * chiusura mai arrivati: all'avvio il registro si auto-ripara.
     */
    fun missingOnServer(
        local: List<MergedSession>,
        pulled: List<MergedSession>,
        tombstones: Set<String> = emptySet(),
    ): List<MergedSession> {
        val pulledIds = pulled.map { serverId(it) }.toSet()
        // Lotto 976 (scheda n. 30): le chiuse tombstone (cancellate da
        // Nicola) non vengono MAI riproposte dalla guarigione.
        return local.filter { serverId(it) !in pulledIds && manualKey(it) !in tombstones }
    }

    /**
     * Guarigione NON one-shot (lotto 969, T6-45 seconda meta'): il
     * lancio di avvio del 967 era un singolo tentativo best-effort —
     * se falliva o non completava, nessun giro successivo riprovava
     * il re-push. Decisione pura del ciclo di ritentativo in
     * MainActivity: si riprova finche' l'esito non e' FETCHED, con
     * tetto di 5 tentativi (oltre, si dichiara stop: la prossima
     * apertura riparte da zero).
     */
    fun healingDecision(outcome: ManualPullOutcome?, attemptsDone: Int): Boolean =
        outcome != ManualPullOutcome.FETCHED && attemptsDone < 5

    /**
     * Sessioni server assenti in locale: sono le sole che il pull
     * importa. Lotto 976 (scheda n. 30): le sessioni tombstone
     * (cancellate da Nicola, chiavi in `tombstones`) non vengono MAI
     * reimportate — la cancellazione e' durevole anche se la DELETE
     * server non e' ancora arrivata (pattern pasti, lotto 918).
     */
    fun reconcile(
        local: List<MergedSession>,
        pulled: List<MergedSession>,
        tombstones: Set<String> = emptySet(),
    ): List<MergedSession> {
        val localKeys = local.map { manualKey(it) }.toSet()
        val seen = HashSet<String>()
        return pulled.filter {
            manualKey(it) !in localKeys && manualKey(it) !in tombstones && seen.add(manualKey(it))
        }
    }

    /** Registro dopo la riconciliazione: locale intatto + aggiunte in ordine di inizio. */
    fun applyReconciled(
        local: List<MergedSession>,
        pulled: List<MergedSession>,
        tombstones: Set<String> = emptySet(),
    ): List<MergedSession> =
        (local + reconcile(local, pulled, tombstones)).sortedBy { it.startSec }

    /** Testo onesto dell'invio alla chiusura: «inviata» solo a 2xx completo. */
    fun pushStatusText(result: ManualPushResult): String = when (result.outcome) {
        ManualPushOutcome.NO_SESSION -> "Sessione libera NON inviata su Neon: nessuna sessione attiva; resta registrata sul telefono e si reinvia al prossimo giro utile."
        ManualPushOutcome.SENT -> "Sessione libera inviata su Neon (${result.sentRows} di ${result.totalRows} righe accettate)."
        ManualPushOutcome.FAILED -> "Invio sessione libera NON riuscito (HTTP ${result.httpStatus ?: "rete"}): resta registrata sul telefono, nessun invio dichiarato."
    }

    /** Testo onesto del ripristino: «ripristinate» solo per le aggiunte reali. */
    fun pullStatusText(result: ManualPullResult): String = when (result.outcome) {
        ManualPullOutcome.NO_SESSION -> "Ripristino sessioni libere NON eseguito: nessuna sessione attiva."
        ManualPullOutcome.FAILED -> "Ripristino sessioni libere NON riuscito (HTTP ${result.httpStatus ?: "rete"}): registro locale invariato."
        ManualPullOutcome.FETCHED ->
            if (result.applied > 0) "Sessioni libere ripristinate da Neon: ${result.applied} nuove importate nel registro."
            else "Sessioni libere: nessuna nuova da ripristinare da Neon (${result.sessions.size} sul server, gia' presenti in locale)."
    }

    // --- Costruzione JSON minimale (stesso pattern di WorkoutSyncLogic) ---

    private fun obj(vararg fields: Pair<String, String>): String =
        fields.joinToString(",", "{", "}") { (k, v) -> "\"$k\":$v" }

    private fun str(value: String): String = "\"" + escape(value) + "\""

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
}

/** Sessioni manuali lette dal server + righe E107 illeggibili contate. */
data class ManualServerSessions(
    val sessions: List<MergedSession>,
    val skippedRows: Int,
)

enum class ManualPushOutcome { NO_SESSION, SENT, FAILED }

data class ManualPushResult(
    val outcome: ManualPushOutcome,
    val sentRows: Int = 0,
    val totalRows: Int = 0,
    val httpStatus: Int? = null,
)

enum class ManualPullOutcome { NO_SESSION, FAILED, FETCHED }

data class ManualPullResult(
    val outcome: ManualPullOutcome,
    val sessions: List<MergedSession> = emptyList(),
    val skippedRows: Int = 0,
    val httpStatus: Int? = null,
    /** Sessioni davvero importate nel registro dal chiamante. */
    val applied: Int = 0,
)
