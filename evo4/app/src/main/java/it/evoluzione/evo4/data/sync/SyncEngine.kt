package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Nucleo del motore sync idempotente (logica pura, nessuna dipendenza Android).
 * Contratto verificato sul backend reale il 2026-12-19:
 * - daily_values: unico (parameter_id, record_date) -> upsert su chiave naturale, mai duplicati.
 * - change_log: watermark incrementale su id monotono (max id osservato 14660 su 14601 righe
 *   al 2026-12-19 11:07:59 UTC); changed_at tenuto come riscontro secondario.
 * - food_meals: idempotenza su external_request_id.
 * Applicare due volte lo stesso lotto deve dare inserted=0, updated=0 alla seconda passata.
 */
data class ChangeLogEntry(
    val id: Long,
    val changedAt: String,
    val tableName: String,
    val operation: String,
    val rowId: String?,
)

data class Watermark(val lastId: Long = 0L, val lastChangedAt: String = "") {
    fun advance(entry: ChangeLogEntry): Watermark =
        if (entry.id > lastId) Watermark(entry.id, entry.changedAt) else this

    /** Un evento e' nuovo solo se il suo id supera il watermark: i replay non riapplicano nulla. */
    fun isNewer(entry: ChangeLogEntry): Boolean = entry.id > lastId
}

data class ApplyResult(val inserted: Int, val updated: Int, val skipped: Int)

object SyncEngine {
    fun applyDailyValues(
        store: MutableMap<String, DailyValueRecord>,
        incoming: List<DailyValueRecord>,
    ): ApplyResult {
        var inserted = 0; var updated = 0; var skipped = 0
        for (rec in incoming) {
            val prev = store[rec.naturalKey]
            when {
                prev == null -> { store[rec.naturalKey] = rec; inserted++ }
                prev == rec -> skipped++
                else -> { store[rec.naturalKey] = rec; updated++ }
            }
        }
        return ApplyResult(inserted, updated, skipped)
    }

    /** Filtra un lotto change_log ai soli eventi oltre il watermark, in ordine di id. */
    fun newEvents(watermark: Watermark, batch: List<ChangeLogEntry>): List<ChangeLogEntry> =
        batch.filter { watermark.isNewer(it) }.sortedBy { it.id }
}
