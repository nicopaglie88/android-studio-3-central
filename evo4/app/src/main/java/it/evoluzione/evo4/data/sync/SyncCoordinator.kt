package it.evoluzione.evo4.data.sync

import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Orchestrazione sync (logica pura): quali date sincronizzare e come
 * riassumere l'esito in modo onesto.
 *
 * - Finestra: al massimo [MAX_DAYS] giorni che terminano a [endIso]
 *   (inclusa), in ordine crescente; data non ISO o finestra fuori
 *   1..[MAX_DAYS] = nessuna data (il chiamante dichiara il rifiuto,
 *   mai una sync parziale silenziosa su date inventate).
 * - Totali: somma dei [ApplyResult] daily+pasti di tutte le date piu'
 *   gli eventi change_log consumati; replay di una sync gia' fatta =
 *   inserted/updated 0, solo skipped.
 * - Riepilogo: sorgente non collegata != "gia' aggiornato": senza
 *   collegamento la sync NON e' eseguita e va dichiarato, mai
 *   presentata come successo a vuoto.
 */
object SyncCoordinator {
    const val MAX_DAYS: Int = 31

    fun recentDates(endIso: String, days: Int): List<String> {
        if (days < 1 || days > MAX_DAYS) return emptyList()
        val end = try {
            LocalDate.parse(endIso)
        } catch (e: DateTimeParseException) {
            return emptyList()
        }
        return (days - 1 downTo 0).map { end.minusDays(it.toLong()).toString() }
    }

    fun summarize(totals: SyncTotals, remoteConnected: Boolean): String = when {
        !remoteConnected ->
            "Sync non eseguita: sorgente remota non collegata (nessun dato scaricato, watermark invariato)"
        totals.dates == 0 ->
            "Sync rifiutata: data o finestra non valide (nessuna data sincronizzata)"
        totals.inserted == 0 && totals.updated == 0 ->
            "Gia' aggiornato: ${totals.dates} giorni controllati, nessun duplicato (${totals.skipped} gia' presenti)"
        else ->
            "Sync completata: ${totals.inserted} nuovi, ${totals.updated} aggiornati, " +
                "${totals.skipped} gia' presenti su ${totals.dates} giorni, " +
                "${totals.changeLogEvents} eventi change_log"
    }
}

data class SyncTotals(
    val dates: Int = 0,
    val inserted: Int = 0,
    val updated: Int = 0,
    val skipped: Int = 0,
    val changeLogEvents: Int = 0,
) {
    operator fun plus(result: ApplyResult): SyncTotals = copy(
        inserted = inserted + result.inserted,
        updated = updated + result.updated,
        skipped = skipped + result.skipped,
    )
}
