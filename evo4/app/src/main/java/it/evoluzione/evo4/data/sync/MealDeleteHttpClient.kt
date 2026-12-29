package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.remote.HttpUrlConnectionNeonPoster
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Propagazione reale delle cancellazioni pasti verso Neon — lotto 918
 * (E102), gemello di WorkoutDeleteHttpClient (lotto 505).
 *
 * L'istantanea server (id dei pasti presenti) la fornisce il chiamante
 * (repository, via la lettura pasti esistente): il client esegue solo
 * il piano di MealDeleteLogic — DELETE food_items poi food_meals per
 * gli id tombstone presenti sul server — e si ferma alla prima DELETE
 * rifiutata con esito PARTIAL/FAILED onesto. La verifica dei conteggi
 * (ri-lettura e tombstone chiuse solo per gli id assenti) la fa il
 * repository dopo questo giro, PRIMA del pull pasti che altrimenti
 * reimporterebbe le righe.
 */
class MealDeleteHttpClient(
    private val configProvider: () -> NeonRestConfig,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    fun delete(tombstonedIds: List<String>, serverMealIds: Set<String>): MealDeleteResult {
        val config = configProvider()
        if (config.bearerToken.isBlank() || config.baseUrl.isBlank()) {
            return MealDeleteResult(MealDeleteOutcome.NO_SESSION)
        }
        val ops = MealDeleteLogic.plan(tombstonedIds, serverMealIds)
        if (ops.isEmpty()) return MealDeleteResult(MealDeleteOutcome.NONE)
        var deleted = 0
        for (op in ops) {
            val request = MealDeleteLogic.buildDeleteRequest(config, op)
                ?: return MealDeleteResult(MealDeleteOutcome.NO_SESSION, deletedRows = deleted, totalRows = ops.size)
            val (status, _, _) = poster.execute(request)
            if (status == null || status !in 200..299) {
                return MealDeleteLogic.summarize(deleted, ops.size, op.table, status)
                    .copy(httpStatus = status)
            }
            deleted++
        }
        return MealDeleteLogic.summarize(deleted, ops.size, null, 200)
    }
}
