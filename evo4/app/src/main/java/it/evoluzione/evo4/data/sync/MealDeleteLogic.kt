package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Tombstone pasti — lotto 918 (E102, dossier unico sezione A2, decisione
 * di Nicola 2026-12-29 16:26: «SI COSTRUISCE», gemella della
 * propagazione cancellazioni sedute dei lotti 504/505).
 *
 * Difetto alla fonte: EvoRepository.deleteMeal cancellava SOLO in Room
 * e l'interfaccia remota pasti e' in sola lettura, quindi al giro di
 * sync successivo il pasto cancellato in app veniva reimportato dal
 * server in silenzio — la cancellazione, unica scrittura prevista dal
 * modello «Diario sola lettura, al massimo eliminazione» (E76), era
 * annullata dalla sync.
 *
 * Disegno (specchio di WorkoutDeleteLogic, adattato ai pasti):
 * - la cancellazione in app registra PRIMA una tombstone persistente
 *   (backendId + externalRequestId, tabella deleted_meals_local);
 * - ogni applicazione di pasti remoti FILTRA le righe tombstone: la
 *   resurrezione e' impossibile anche se la DELETE server fallisce;
 * - la propagazione verso Neon cancella SOLO gli id tombstone che
 *   risultano davvero presenti sul server (piano su istantanea letta
 *   dal client), prima le voci (food_items) poi il pasto (food_meals),
 *   ordine FK inverso come per le sedute;
 * - la tombstone si cancella SOLO a verifica fatta: ri-lettura server
 *   e id assente (stessa verifica dei conteggi delle sedute). Se la
 *   DELETE viene rifiutata (es. ruolo senza permesso), la tombstone
 *   RESTA: il pasto non ricompare in app e l'esito dichiara il
 *   fallimento, mai un allineamento inventato.
 */
object MealDeleteLogic {

    /** Tabelle server dei pasti, in ordine di cancellazione (figli prima dei padri). */
    val TABLES_DELETE_ORDER: List<String> = listOf("food_items", "food_meals")

    /** Colonna filtro PostgREST per tabella: le voci si filtrano per meal_id, il pasto per id. */
    val FILTER_COLUMNS: Map<String, String> = linkedMapOf(
        "food_items" to "meal_id",
        "food_meals" to "id",
    )

    /** Un pasto remoto e' tombstone se combacia per backendId O per externalRequestId. */
    fun isTombstoned(meal: FoodMealRecord, tombstones: List<MealTombstone>): Boolean =
        tombstones.any {
            it.backendId == meal.backendId ||
                (it.externalRequestId != null && it.externalRequestId == meal.externalRequestId)
        }

    /** Pasti remoti applicabili: le righe tombstone non rientrano mai in locale. */
    fun filterIncoming(
        incoming: List<FoodMealRecord>,
        tombstones: List<MealTombstone>,
    ): List<FoodMealRecord> =
        if (tombstones.isEmpty()) incoming else incoming.filterNot { isTombstoned(it, tombstones) }

    /**
     * Piano di cancellazione server: solo id tombstone PRESENTI
     * nell'istantanea server (gli altri non hanno nulla da cancellare
     * lato server: la loro tombstone si chiude alla verifica conteggi).
     * Ordine: tutte le food_items, poi tutte le food_meals.
     */
    fun plan(tombstonedIds: List<String>, serverMealIds: Set<String>): List<MealDeleteOp> {
        val present = tombstonedIds.filter { it in serverMealIds }.distinct().sorted()
        val ops = ArrayList<MealDeleteOp>()
        for (table in TABLES_DELETE_ORDER) {
            for (id in present) ops += MealDeleteOp(table, id)
        }
        return ops
    }

    /** Richiesta DELETE PostgREST per una riga pasto/voce. Null senza JWT o base. */
    fun buildDeleteRequest(config: NeonRestConfig, op: MealDeleteOp): NeonHttpRequest? {
        val column = FILTER_COLUMNS[op.table] ?: return null
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "DELETE",
            url = "$base/${op.table}?$column=eq.${urlEncode(op.mealId)}",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
                "Content-Profile" to config.schema,
                "Prefer" to "return=minimal",
            ),
            body = null,
        )
    }

    /** Sintesi onesta delle DELETE eseguite: DELETED solo se tutte accettate (2xx). */
    fun summarize(deleted: Int, total: Int, failedTable: String?, httpStatus: Int?): MealDeleteResult {
        val outcome = when {
            total == 0 -> MealDeleteOutcome.NONE
            deleted == total -> MealDeleteOutcome.DELETED
            deleted > 0 -> MealDeleteOutcome.PARTIAL
            else -> MealDeleteOutcome.FAILED
        }
        return MealDeleteResult(outcome, deleted, total)
    }

    /** Testo di stato per Evoluzione: mai «allineato» senza DELETE complete e verifica conteggi. */
    fun statusText(result: MealDeleteResult): String = when (result.outcome) {
        MealDeleteOutcome.NO_SESSION ->
            "Cancellazioni pasti NON propagate: nessuna sessione attiva; i pasti cancellati restano nascosti in app (tombstone attiva)."
        MealDeleteOutcome.NONE ->
            "Cancellazioni pasti: nessuna riga server da rimuovere, conteggi verificati."
        MealDeleteOutcome.DELETED ->
            "Cancellazioni pasti propagate su Neon e verificate: ${result.verifiedAbsent} pasti assenti sul server."
        MealDeleteOutcome.PARTIAL ->
            "Cancellazioni pasti PARZIALI su Neon: ${result.deletedRows} di ${result.totalRows} righe rimosse; i pasti restano nascosti in app (tombstone attiva) e si riprova al prossimo aggiornamento."
        MealDeleteOutcome.FAILED ->
            "Cancellazioni pasti NON riuscite su Neon (HTTP ${result.httpStatus ?: "rete"}): il server conserva i pasti, in app restano nascosti (tombstone attiva), nessun allineamento dichiarato."
    }

    /** Caratteri non riservati RFC 3986: passano in chiaro nell'URL. */
    private fun isUnreserved(c: Char): Boolean =
        c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
            c == '-' || c == '_' || c == '.' || c == '~'

    private fun urlEncode(value: String): String {
        val sb = StringBuilder()
        for (b in value.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (isUnreserved(c)) sb.append(c)
            else sb.append(String.format("%%%02X", b.toInt() and 0xFF))
        }
        return sb.toString()
    }
}

/** Tombstone persistente di un pasto cancellato in app (id + chiave di dedup sync). */
data class MealTombstone(val backendId: String, val externalRequestId: String? = null)

/** Una riga server da cancellare: tabella + id pasto (filtro sulla colonna della tabella). */
data class MealDeleteOp(val table: String, val mealId: String)

enum class MealDeleteOutcome { NO_SESSION, NONE, DELETED, PARTIAL, FAILED }

data class MealDeleteResult(
    val outcome: MealDeleteOutcome,
    val deletedRows: Int = 0,
    val totalRows: Int = 0,
    val httpStatus: Int? = null,
    /** Pasti tombstone verificati ASSENTI sul server alla ri-lettura (conteggi). */
    val verifiedAbsent: Int = 0,
    /** Pasti tombstone ancora presenti sul server dopo il giro: tombstone mantenute. */
    val stillOnServer: Int = 0,
)
