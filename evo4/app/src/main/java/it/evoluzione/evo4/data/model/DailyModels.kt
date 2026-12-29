package it.evoluzione.evo4.data.model

/**
 * Modello locale dei dati reali del backend `evoluzione` (mappa in
 * hidden_files/schema-supabase.md). Nessuna dipendenza Android: logica pura,
 * verificabile su host. Nessuna UI.
 */
data class DailyValueRecord(
    val parameterCode: String,
    val recordDate: String, // ISO yyyy-MM-dd
    val valueNumeric: Double?,
    val unit: String?,
    val source: String,
) {
    /** Chiave naturale backend: unico (parameter_id, record_date) -> qui (code, date). */
    val naturalKey: String get() = "$parameterCode|$recordDate"
}

/** Tutti i valori di un giorno, indicizzati per codice parametro. */
data class DaySnapshot(
    val recordDate: String,
    val values: Map<String, DailyValueRecord>,
) {
    fun value(code: String): Double? = values[code]?.valueNumeric
    val steps: Double? get() = value("steps")
    val cardioTrainingMin: Double? get() = value("cardio_training_min")
    val strengthTrainingMin: Double? get() = value("strength_training_min")

    companion object {
        fun from(records: List<DailyValueRecord>, recordDate: String): DaySnapshot =
            DaySnapshot(recordDate, records.filter { it.recordDate == recordDate }.associateBy { it.parameterCode })
    }
}

data class FoodItemRecord(
    val foodName: String,
    val quantity: Double?,
    val quantityUnit: String?,
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbohydrateG: Double?,
    val fatG: Double?,
    val fiberG: Double?,
    val brand: String?,
    /**
     * Lotto 802 (E67): provenienza della voce quando entra nel
     * catalogo proposte («database» verificato, «locale», «storico»);
     * null fuori dal catalogo. Serve a dichiararla onestamente in
     * scheda: una voce dallo storico NON e' «nel database».
     */
    val origin: String? = null,
)

data class FoodMealRecord(
    /** UUID backend food_meals.id: chiave primaria locale (verificato 2026-12-19). */
    val backendId: String,
    val mealDate: String,
    val mealType: String,
    val source: String,
    val notes: String? = null,
    /**
     * Chiave di idempotenza per i pasti CREATI dal client: food_meals.external_request_id
     * (unico, nullable). NON basta come chiave locale: solo 9 pasti su 38 reali ce l'hanno
     * (i pasti da chat storica sono NULL) — verificato in sola lettura il 2026-12-19.
     */
    val externalRequestId: String?,
    val items: List<FoodItemRecord> = emptyList(),
    /**
     * Lotto 899 (E87): istante di REGISTRAZIONE del pasto alla fonte
     * (food_meals.created_at, ISO con fuso). NON e' l'ora del pasto
     * consumato: i pasti via chat si salvano quando Nicola conferma,
     * anche prima del pasto (postworkout del 2026-12-29 salvato alle
     * 05:55 CET). Uso onesto: ordinare i pasti tra loro nella linea
     * del giorno; mai presentarlo come «ora del pasto». Null quando
     * la fonte non lo porta (import, copie, pasti storici locali).
     */
    val createdAt: String? = null,
) {
    val totalCaloriesKcal: Double get() = items.sumOf { it.caloriesKcal ?: 0.0 }
    val totalProteinG: Double get() = items.sumOf { it.proteinG ?: 0.0 }
    val totalCarbohydrateG: Double get() = items.sumOf { it.carbohydrateG ?: 0.0 }
    val totalFatG: Double get() = items.sumOf { it.fatG ?: 0.0 }
}

/** Aggregato diario di un giorno: pasti del giorno + residuo rispetto al target. */
data class DayDiary(
    val mealDate: String,
    val meals: List<FoodMealRecord>,
) {
    val totalCaloriesKcal: Double get() = meals.sumOf { it.totalCaloriesKcal }
    val totalProteinG: Double get() = meals.sumOf { it.totalProteinG }
    val totalCarbohydrateG: Double get() = meals.sumOf { it.totalCarbohydrateG }
    val totalFatG: Double get() = meals.sumOf { it.totalFatG }
    fun residualKcal(targetKcal: Double): Double = targetKcal - totalCaloriesKcal

    companion object {
        fun from(meals: List<FoodMealRecord>, mealDate: String): DayDiary =
            DayDiary(mealDate, meals.filter { it.mealDate == mealDate })
    }
}
