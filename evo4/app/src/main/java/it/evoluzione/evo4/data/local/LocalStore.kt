package it.evoluzione.evo4.data.local

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.data.sync.SyncEngine
import it.evoluzione.evo4.data.sync.Watermark

/**
 * Store locale EVO 4.0 — contratto dati puro (nessuna dipendenza Android), verificabile su host.
 * E' lo specchio esatto delle entita' Room che lo persistono (lotto Room successivo):
 *  - tabella daily_values_local: PK (parameterCode, recordDate) = chiave naturale backend.
 *  - tabella food_meals_local: PK backendId (UUID server); indice unico parziale su
 *    externalRequestId dove non nullo (solo 9/38 pasti reali lo hanno: mai chiave primaria).
 *  - tabella sync_state: singola riga con watermark change_log (lastId, lastChangedAt).
 * Finche' Room non e' collegato, [InMemoryLocalStore] e' l'implementazione di riferimento
 * usata dai test host; la semantica di upsert NON deve divergere da quella Room.
 */
interface WatermarkStore {
    fun load(): Watermark
    fun save(watermark: Watermark)
}

class InMemoryWatermarkStore(initial: Watermark = Watermark()) : WatermarkStore {
    private var current: Watermark = initial
    override fun load(): Watermark = current
    override fun save(watermark: Watermark) { current = watermark }
}

class LocalStore(private val watermarkStore: WatermarkStore) {
    private val daily = mutableMapOf<String, DailyValueRecord>()
    private val mealsById = mutableMapOf<String, FoodMealRecord>()
    private val mealIdByExternalRequestId = mutableMapOf<String, String>()

    var watermark: Watermark
        get() = watermarkStore.load()
        private set(value) = watermarkStore.save(value)

    fun applyDailyValues(incoming: List<DailyValueRecord>): ApplyResult =
        SyncEngine.applyDailyValues(daily, incoming)

    /**
     * Upsert pasti idempotente:
     * - pasto con backendId gia' presente e contenuto uguale -> skipped (replay senza duplicati);
     * - stesso externalRequestId ma backendId diverso -> e' lo stesso pasto creato dal client:
     *   si aggiorna il record esistente, mai un duplicato;
     * - contenuto cambiato -> updated.
     */
    fun applyFoodMeals(incoming: List<FoodMealRecord>): ApplyResult {
        var inserted = 0; var updated = 0; var skipped = 0
        for (meal in incoming) {
            val existingId = mealsById.keys.firstOrNull { it == meal.backendId }
                ?: meal.externalRequestId?.let { mealIdByExternalRequestId[it] }
            when {
                existingId == null -> {
                    mealsById[meal.backendId] = meal
                    meal.externalRequestId?.let { mealIdByExternalRequestId[it] = meal.backendId }
                    inserted++
                }
                mealsById[existingId] == meal && existingId == meal.backendId -> skipped++
                else -> {
                    if (existingId != meal.backendId) mealsById.remove(existingId)
                    mealsById[meal.backendId] = meal
                    meal.externalRequestId?.let { mealIdByExternalRequestId[it] = meal.backendId }
                    updated++
                }
            }
        }
        return ApplyResult(inserted, updated, skipped)
    }

    /** Avanza e PERSISTE il watermark: i replay dopo un riavvio non riapplicano nulla. */
    fun advanceWatermark(entryId: Long, changedAt: String) {
        val w = watermark
        if (entryId > w.lastId) watermark = Watermark(entryId, changedAt)
    }

    fun snapshot(recordDate: String): DaySnapshot = DaySnapshot.from(daily.values.toList(), recordDate)
    fun diary(mealDate: String): DayDiary = DayDiary.from(mealsById.values.toList(), mealDate)
    fun dailyCount(): Int = daily.size
    fun mealCount(): Int = mealsById.size
}
