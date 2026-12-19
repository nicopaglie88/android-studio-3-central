import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.sync.ChangeLogEntry
import it.evoluzione.evo4.data.sync.SyncEngine
import it.evoluzione.evo4.data.sync.Watermark

/** Host check con dati reali letti dal backend il 2026-12-19 (giorno 2026-12-18, source health_connect). */
fun main() {
    val day = listOf(
        DailyValueRecord("steps", "2026-12-18", 24110.0, "passi", "health_connect"),
        DailyValueRecord("cardio_training_min", "2026-12-18", 179.0, "min", "health_connect"),
        DailyValueRecord("strength_training_min", "2026-12-18", 51.0, "min", "health_connect"),
        DailyValueRecord("sleep_duration_min", "2026-12-18", 370.0, "min", "health_connect"),
    )
    val store = mutableMapOf<String, DailyValueRecord>()
    val first = SyncEngine.applyDailyValues(store, day)
    check(first.inserted == 4 && first.updated == 0 && first.skipped == 0) { "prima passata: $first" }
    val replay = SyncEngine.applyDailyValues(store, day)
    check(replay.inserted == 0 && replay.updated == 0 && replay.skipped == 4) { "replay non idempotente: $replay" }
    val corrected = SyncEngine.applyDailyValues(store, listOf(day[0].copy(valueNumeric = 24115.0)))
    check(corrected.updated == 1 && store.size == 4) { "correzione stesso giorno: $corrected" }

    val snap = DaySnapshot.from(store.values.toList(), "2026-12-18")
    check(snap.steps == 24115.0 && snap.cardioTrainingMin == 179.0 && snap.strengthTrainingMin == 51.0) { "snapshot: $snap" }

    var wm = Watermark()
    val batch = listOf(
        ChangeLogEntry(14659L, "2026-12-19 11:07:58+00", "daily_values", "UPDATE", "x"),
        ChangeLogEntry(14660L, "2026-12-19 11:07:59.439429+00", "daily_values", "UPDATE", "y"),
    )
    val fresh = SyncEngine.newEvents(wm, batch)
    check(fresh.size == 2)
    for (e in fresh) wm = wm.advance(e)
    check(wm.lastId == 14660L)
    check(SyncEngine.newEvents(wm, batch).isEmpty()) { "replay change_log deve essere vuoto" }
    println("SyncCheck OK: upsert idempotente su (parameter_id, record_date), watermark change_log id=14660, snapshot 2026-12-18 passi=${snap.steps}")
}
