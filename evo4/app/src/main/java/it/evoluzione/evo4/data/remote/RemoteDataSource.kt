package it.evoluzione.evo4.data.remote

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.sync.ChangeLogEntry
import it.evoluzione.evo4.data.sync.Watermark

/**
 * Sorgente remota EVO 4.0 — contratto di SOLA LETTURA sul backend invariato
 * `evoluzione-database` (schema `evoluzione`, mappa in hidden_files/schema-supabase.md).
 *
 * Il client Android leggerà via API del progetto (chiave per-progetto: setup separato
 * `custom.supabase-evo`, ancora in sospeso); nei test host l'implementazione è la
 * Management API/SQL. Le query canoniche stanno in [RemoteQueries]: una sola fonte
 * per la mappatura colonne -> modelli locali, così le due vie non divergono.
 */
interface RemoteDataSource {
    /** Tutti i valori giornalieri di una data (join parameters per il codice). */
    suspend fun fetchDailyValues(recordDate: String): List<DailyValueRecord>

    /** Pasti di una data con le loro voci, ordine voci = ordine di inserimento backend. */
    suspend fun fetchFoodMeals(mealDate: String): List<FoodMealRecord>

    /**
     * Storico pasti COMPLETO (tutte le date, al massimo [limit] pasti, ordine
     * per data): serve al catalogo alimenti storico della chat (passo 361) —
     * la sync a finestra di 7 giorni non scaricava mai i pasti storici e il
     * catalogo restava a 0 pur con lo storico presente sul backend.
     */
    suspend fun fetchAllFoodMeals(limit: Int): List<FoodMealRecord>

    /**
     * UNA pagina dello storico pasti (passo 365, correzione timeout da
     * collaudo reale): al massimo [limit] pasti a partire da [offset],
     * ordine per data/tipo come [fetchAllFoodMeals]. Pagina corta o vuota
     * = fine storico. Richiesta piccola e breve, lontana dal timeout che
     * colpiva lo scarico monolitico.
     */
    suspend fun fetchFoodMealsPage(limit: Int, offset: Int): List<FoodMealRecord>

    /** Eventi change_log con id > watermark.lastId, in ordine di id, al massimo [limit]. */
    suspend fun fetchChangeLogAfter(watermark: Watermark, limit: Int = 500): List<ChangeLogEntry>

    /**
     * Database alimenti VERIFICATO (lotto 867, E67-b): le voci di
     * `evoluzione.food_database` (valori per 100 g alla fonte), sorgente
     * del parametro `verifiedDb` di buildIntegratedCatalog — finora il
     * ramo «database verificato» del catalogo non aveva sorgente e la
     * priorita' effettiva restava locale > storico. Prerequisito server
     * provato alla fonte il 2026-12-28: stessa RLS/grants di
     * food_meals/food_items per il ruolo authenticated.
     * Implementazione di default VUOTA: i fake host e le sorgenti non
     * collegate restano onesti (nessun valore inventato).
     */
    suspend fun fetchVerifiedFoods(limit: Int = 500): List<FoodItemRecord> = emptyList()
}

/** Query canoniche (verificate in sola lettura sul backend reale il 2026-12-19). */
object RemoteQueries {
    const val DAILY_BY_DATE: String =
        "SELECT p.code, dv.record_date, dv.value_numeric, dv.unit, dv.source " +
            "FROM evoluzione.daily_values dv " +
            "JOIN evoluzione.parameters p ON p.id = dv.parameter_id " +
            "WHERE dv.record_date = :recordDate ORDER BY p.code"

    const val MEALS_BY_DATE: String =
        "SELECT m.id, m.meal_date, m.meal_type, m.source, m.notes, m.external_request_id, " +
            "i.food_name, i.quantity, i.quantity_unit, i.calories_kcal, i.protein_g, " +
            "i.carbohydrate_g, i.fat_g, i.fiber_g, i.brand " +
            "FROM evoluzione.food_meals m " +
            "JOIN evoluzione.food_items i ON i.meal_id = m.id " +
            "WHERE m.meal_date = :mealDate ORDER BY m.meal_type, i.created_at"

    const val MEALS_HISTORY: String =
        "SELECT m.id, m.meal_date, m.meal_type, m.source, m.notes, m.external_request_id, " +
            "i.food_name, i.quantity, i.quantity_unit, i.calories_kcal, i.protein_g, " +
            "i.carbohydrate_g, i.fat_g, i.fiber_g, i.brand " +
            "FROM evoluzione.food_meals m " +
            "JOIN evoluzione.food_items i ON i.meal_id = m.id " +
            "ORDER BY m.meal_date, m.meal_type, i.created_at LIMIT :limit"

    const val FOOD_DATABASE: String =
        "SELECT name, brand, barcode, calories_kcal, protein_g, carbohydrate_g, fat_g, fiber_g " +
            "FROM evoluzione.food_database ORDER BY name LIMIT :limit"

    const val CHANGE_LOG_AFTER: String =
        "SELECT id, changed_at, table_name, operation, row_id " +
            "FROM evoluzione.change_log WHERE id > :lastId ORDER BY id LIMIT :limit"
}
