package it.evoluzione.evo4.data.remote

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.sync.ChangeLogEntry
import it.evoluzione.evo4.data.sync.Watermark

/**
 * Trasporto remoto NON ancora collegato: il client Android leggerà il backend
 * via API del progetto Supabase, che richiede la chiave per-progetto (setup
 * `custom.supabase-evo`, in sospeso — vedi work-state, passo "client dati").
 *
 * Comportamento onesto: ogni fetch ritorna vuoto, quindi una sync non scrive
 * nulla in Room e non avanza il watermark. Mai dati finti: finché il trasporto
 * non è collegato, l'app mostra solo ciò che è già in Room (all'inizio: vuoto).
 */
object NotConnectedRemoteDataSource : RemoteDataSource {
    override suspend fun fetchDailyValues(recordDate: String): List<DailyValueRecord> = emptyList()
    override suspend fun fetchFoodMeals(mealDate: String): List<FoodMealRecord> = emptyList()
    override suspend fun fetchAllFoodMeals(limit: Int): List<FoodMealRecord> = emptyList()
    override suspend fun fetchFoodMealsPage(limit: Int, offset: Int): List<FoodMealRecord> = emptyList()
    override suspend fun fetchChangeLogAfter(watermark: Watermark, limit: Int): List<ChangeLogEntry> = emptyList()
    override suspend fun fetchVerifiedFoods(limit: Int): List<FoodItemRecord> = emptyList()
}
