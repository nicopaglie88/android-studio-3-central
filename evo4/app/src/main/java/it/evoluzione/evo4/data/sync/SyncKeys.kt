package it.evoluzione.evo4.data.sync

/**
 * Chiavi di idempotenza verificate nella mappa schema (hidden_files/schema-supabase.md):
 * - daily_values: unico (parameter_id, record_date)
 * - food_meals: external_request_id unico (nullable)
 * - change_log: watermark incrementale su (changed_at, id)
 * Il motore sync vero e proprio è il lotto successivo; qui solo il contratto.
 */
object SyncKeys {
    const val DAILY_VALUES_NATURAL_KEY = "parameter_id+record_date"
    const val FOOD_MEALS_IDEMPOTENCY_KEY = "external_request_id"
    const val CHANGE_LOG_WATERMARK = "changed_at+id"
    const val SCHEMA = "evoluzione"
    const val SUPABASE_REF = "vpbifqqenekvhgbdeaow"
}
