package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Propagazione delle cancellazioni locali schede/sedute verso Neon — lotto 504.
 *
 * Residuo dichiarato ai lotti 499/500: l'invio e' solo upsert, quindi una
 * scheda/seduta cancellata sul telefono restava sul server e la verifica
 * dei conteggi dava verified=false onesto ma senza rimedio. Qui vive la
 * logica pura e verificabile su host della cancellazione specchio:
 * chiavi primarie per tabella, insieme chiavi locali (dai record) e
 * server (dai corpi GET del pull), piano di cancellazione = server meno
 * locale in ordine FK INVERSO (prima le serie, per ultime le schede),
 * richiesta DELETE PostgREST per chiave, testi onesti.
 *
 * Guardie anti-cancellazione di massa (non negoziabili):
 * - il piano si esegue SOLO dopo un invio completo (o locale vuoto
 *   all'invio) nello stesso giro di «Aggiorna» (deletionAllowed) e
 *   PRIMA del ripristino, con istantanea server riletta per intero dal
 *   client: senza istantanea completa e locale autorevole, nessuna
 *   DELETE parte;
 * - se il locale e' COMPLETAMENTE vuoto il client si rifiuta
 *   (BLOCKED_EMPTY_LOCAL): un telefono nuovo o svuotato non deve poter
 *   cancellare lo storico server — quel caso e' del pull, non del delete;
 * - righe server con chiave primaria incompleta non diventano mai
 *   candidate: vengono saltate e contate, mai cancellate a intuito.
 */
object WorkoutDeleteLogic {

    /** Colonne di chiave primaria per tabella, nell'ordine del filtro PostgREST. */
    val KEY_COLUMNS: Map<String, List<String>> = linkedMapOf(
        "workout_plans" to listOf("id"),
        "workout_plan_days" to listOf("plan_id", "position"),
        "workout_plan_exercises" to listOf("plan_id", "day_position", "position"),
        "workout_sessions" to listOf("id"),
        "workout_session_exercises" to listOf("session_id", "position"),
        "workout_sets" to listOf("session_id", "exercise_position", "position"),
    )

    /** Ordine di cancellazione: figli prima dei padri (FK inversa rispetto all'invio). */
    val TABLES_DELETE_ORDER: List<String> = WorkoutSyncLogic.TABLES_IN_ORDER.reversed()

    private const val SEP = "\u001F"

    /** Chiave canonica di una riga: valori PK uniti da separatore non stampabile. */
    fun keyOf(values: List<String>): String = values.joinToString(SEP)

    /** Insieme chiavi locali per tabella, dai record (stessa traversata delle righe di invio). */
    fun localKeys(
        plans: List<WorkoutPlanRecord>,
        sessions: List<WorkoutSessionRecord>,
    ): Map<String, Set<String>> {
        val out = LinkedHashMap<String, MutableSet<String>>()
        for (table in WorkoutSyncLogic.TABLES_IN_ORDER) out[table] = mutableSetOf()
        for (plan in plans) {
            out.getValue("workout_plans") += keyOf(listOf(plan.id))
            for (day in plan.days) {
                out.getValue("workout_plan_days") += keyOf(listOf(plan.id, day.position.toString()))
                for (ex in day.exercises) {
                    out.getValue("workout_plan_exercises") +=
                        keyOf(listOf(plan.id, day.position.toString(), ex.position.toString()))
                }
            }
        }
        for (session in sessions) {
            out.getValue("workout_sessions") += keyOf(listOf(session.id))
            for (ex in session.exercises) {
                out.getValue("workout_session_exercises") +=
                    keyOf(listOf(session.id, ex.position.toString()))
                for (set in ex.sets) {
                    out.getValue("workout_sets") +=
                        keyOf(listOf(session.id, ex.position.toString(), set.position.toString()))
                }
            }
        }
        return out
    }

    /**
     * Insieme chiavi server per tabella dai corpi GET delle 6 tabelle.
     * Null se anche una sola tabella e' illeggibile (istantanea
     * incompleta = nessuna cancellazione, come il pull tutto-o-niente).
     * Righe con componente di chiave mancante: saltate e contate.
     */
    fun serverKeys(bodiesByTable: Map<String, String>): WorkoutServerKeys? {
        val out = LinkedHashMap<String, MutableSet<String>>()
        val protectedOut = LinkedHashMap<String, MutableSet<String>>()
        var skipped = 0
        for (table in WorkoutSyncLogic.TABLES_IN_ORDER) {
            val rows = WorkoutPullLogic.parseTable(bodiesByTable[table]) ?: return null
            val columns = KEY_COLUMNS.getValue(table)
            val set = mutableSetOf<String>()
            val protectedSet = mutableSetOf<String>()
            for (row in rows) {
                val values = ArrayList<String>(columns.size)
                var complete = true
                for (column in columns) {
                    val v = keyComponent(row[column])
                    if (v == null) { complete = false; break }
                    values += v
                }
                if (!complete) { skipped++; continue }
                // Protezione E107 (lotto 967, fuga T6-45, classe dati):
                // le righe workout_sessions del canale manuale (notes
                // «E107v1|», lotto 963) NON sono orfane del piano
                // specchio: vivono nel registro manuale, non in Room,
                // quindi localKeys non le puo' contenere. Qui NON
                // entrano nelle chiavi cancellabili e i loro id sono
                // raccolti in protectedKeys (conteggio/audit): la
                // protezione e' nel punto di raccolta, fail-safe —
                // plan() non puo' emetterle qualunque sia il chiamante.
                // Il loro ciclo di vita e' del canale manuale (nessuna
                // tombstone manuale esiste: debito dichiarato del 963).
                val notes = row["notes"] as? String
                if (table == ManualSessionSyncLogic.TABLE &&
                    notes != null && notes.startsWith("${ManualSessionSyncLogic.NOTES_PREFIX}|")
                ) {
                    protectedSet += keyOf(values)
                } else {
                    set += keyOf(values)
                }
            }
            out[table] = set
            if (protectedSet.isNotEmpty()) protectedOut[table] = protectedSet
        }
        return WorkoutServerKeys(out, skipped, protectedOut)
    }

    /**
     * Piano di cancellazione: chiavi server assenti in locale, figli
     * prima dei padri. Le righe protette E107 (lotto 967) non sono in
     * `serverKeys` per costruzione (vedi serverKeys): mai candidate.
     */
    fun plan(
        serverKeys: Map<String, Set<String>>,
        localKeys: Map<String, Set<String>>,
    ): List<WorkoutDeleteOp> {
        val ops = ArrayList<WorkoutDeleteOp>()
        for (table in TABLES_DELETE_ORDER) {
            val local = localKeys[table].orEmpty()
            val candidates = serverKeys[table].orEmpty().filter { it !in local }.sorted()
            for (key in candidates) {
                ops += WorkoutDeleteOp(table, key.split(SEP))
            }
        }
        return ops
    }

    /**
     * Guardia di giro: cancellazioni solo con invio completo (o locale
     * vuoto all'invio) nello stesso «Aggiorna». Il giro di cancellazione
     * gira PRIMA del ripristino (lotto 505): il client rilegge da solo
     * l'istantanea server completa e solo dopo il pull importa gli id
     * assenti — se il pull girasse prima, reimporterebbe in locale le
     * righe cancellate sul telefono e la cancellazione non partirebbe
     * mai (resurrezione). L'istantanea incompleta resta bloccante lato
     * client (serverKeys null = nessuna DELETE).
     */
    fun deletionAllowed(pushOutcome: WorkoutSyncOutcome?): Boolean =
        WorkoutPullLogic.pullAllowed(pushOutcome)

    /** Richiesta DELETE PostgREST per UNA chiave (filtri eq su ogni colonna PK). Null senza JWT. */
    fun buildDeleteRequest(config: NeonRestConfig, op: WorkoutDeleteOp): NeonHttpRequest? {
        require(op.table in KEY_COLUMNS) { "Tabella workout non ammessa: ${op.table}" }
        val columns = KEY_COLUMNS.getValue(op.table)
        require(op.keyValues.size == columns.size) { "Chiave incompleta per ${op.table}" }
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        val filters = columns.zip(op.keyValues).joinToString("&") { (col, v) ->
            "$col=eq.${urlEncode(v)}"
        }
        return NeonHttpRequest(
            method = "DELETE",
            url = "$base/${op.table}?$filters",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
                "Content-Profile" to config.schema,
                "Prefer" to "return=minimal",
            ),
            body = null,
        )
    }

    /** Sintesi onesta: DELETED solo se ogni DELETE e' stata accettata (2xx). */
    fun summarize(deleted: Int, total: Int, failedTable: String?, httpStatus: Int?): WorkoutDeleteResult {
        val outcome = when {
            total == 0 -> WorkoutDeleteOutcome.NONE
            deleted == total -> WorkoutDeleteOutcome.DELETED
            deleted > 0 -> WorkoutDeleteOutcome.PARTIAL
            else -> WorkoutDeleteOutcome.FAILED
        }
        return WorkoutDeleteResult(outcome, deleted, total, failedTable, httpStatus)
    }

    /** Testo di stato per Evoluzione: mai «allineato» senza cancellazioni complete e verificate dal piano. */
    fun statusText(result: WorkoutDeleteResult): String = when (result.outcome) {
        WorkoutDeleteOutcome.NO_SESSION ->
            "Cancellazioni schede e sedute NON propagate: nessuna sessione attiva."
        WorkoutDeleteOutcome.BLOCKED_EMPTY_LOCAL ->
            "Cancellazioni schede e sedute NON propagate: archivio locale vuoto, il server non si tocca (protezione storico)."
        WorkoutDeleteOutcome.NONE ->
            "Cancellazioni schede e sedute: nessuna riga server da rimuovere, archivio gia' allineato."
        WorkoutDeleteOutcome.DELETED ->
            "Cancellazioni propagate su Neon: ${result.deletedRows} righe server rimosse (cancellate sul telefono)."
        WorkoutDeleteOutcome.PARTIAL ->
            "Cancellazioni PARZIALI su Neon: ${result.deletedRows} di ${result.totalRows} righe rimosse, arresto alla tabella ${result.failedTable ?: "?"} (HTTP ${result.httpStatus ?: "rete"}); il resto si riprova al prossimo aggiornamento."
        WorkoutDeleteOutcome.FAILED ->
            "Cancellazioni schede e sedute NON riuscite (tabella ${result.failedTable ?: "?"}, HTTP ${result.httpStatus ?: "rete"}): il server conserva le righe, nessun allineamento dichiarato."
    }

    private fun keyComponent(value: Any?): String? = when (value) {
        is String -> value.ifBlank { null }
        is Number -> {
            val d = value.toDouble()
            if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
        }
        else -> null
    }

    private fun urlEncode(value: String): String {
        val sb = StringBuilder()
        for (b in value.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
                c == '-' || c == '_' || c == '.' || c == '~'
            ) sb.append(c) else sb.append(String.format("%%%02X", b.toInt() and 0xFF))
        }
        return sb.toString()
    }
}

/** Una riga server da cancellare: tabella + valori PK nell'ordine di KEY_COLUMNS. */
data class WorkoutDeleteOp(val table: String, val keyValues: List<String>)

/**
 * Chiavi server lette dai corpi GET + righe con chiave incompleta
 * saltate e contate. `protectedKeys` (lotto 967): chiavi per tabella
 * ESCLUSE dalle chiavi cancellabili perche' protette (righe
 * workout_sessions del canale manuale E107) — dichiarate, mai
 * candidate di cancellazione dal piano specchio.
 */
data class WorkoutServerKeys(
    val keys: Map<String, Set<String>>,
    val skippedRows: Int,
    val protectedKeys: Map<String, Set<String>> = emptyMap(),
)

enum class WorkoutDeleteOutcome { NO_SESSION, BLOCKED_EMPTY_LOCAL, NONE, DELETED, PARTIAL, FAILED }

data class WorkoutDeleteResult(
    val outcome: WorkoutDeleteOutcome,
    val deletedRows: Int = 0,
    val totalRows: Int = 0,
    val failedTable: String? = null,
    val httpStatus: Int? = null,
)
