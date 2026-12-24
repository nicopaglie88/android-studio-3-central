package it.evoluzione.evo4.data.sync

import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Scarico STORICO dei valori giornalieri (lotto 507, correzione
 * misure corpo da collaudo 2026-12-24 19:59, punto (a)).
 *
 * DIAGNOSI (verificata nel codice e sui dati veri):
 * - la sync ordinaria (syncRecent / EvoSyncWorker) copre SOLO gli
 *   ultimi 7 giorni per data: le righe daily_values piu' vecchie —
 *   in particolare la famiglia CORPO, ultimo set BIA reale del
 *   2026-12-15 — non scendono MAI nello store locale, anche se su
 *   Neon ci sono e sono complete (anche in change_log);
 * - advanceWatermarkFromRemote consumava UNA sola pagina
 *   change_log (500 eventi) per giro e avanzava il watermark senza
 *   applicare righe: osservato sul campo «fino a id 533».
 *
 * Correzione: uno scarico storico PER DATA su tutta la finestra
 * reale di Nicola (da [HISTORY_START_ISO], ottobre 2026, a oggi),
 * riusando la lettura per data gia' esistente (una richiesta
 * piccola per giorno, idempotente su chiave naturale: replay =
 * tutto skipped, nessun duplicato). La finestra e' ancorata ai
 * dati reali, mai a blocchi di calendario astratti.
 */
object DailyHistorySyncLogic {
    /** Inizio della finestra dati reale di Nicola (ottobre 2026). */
    const val HISTORY_START_ISO: String = "2026-10-01"

    /** Tetto di sicurezza dichiarato: un anno di giorni per giro. */
    const val MAX_HISTORY_DAYS: Int = 366

    /**
     * Date dello scarico storico in ordine crescente, da
     * [fromIso] a [toIso] incluse. Date non ISO, intervallo
     * invertito o oltre il tetto = lista vuota (il chiamante
     * dichiara il rifiuto, mai date inventate).
     */
    fun historyDates(fromIso: String, toIso: String): List<String> {
        val from = try { LocalDate.parse(fromIso) } catch (e: DateTimeParseException) { return emptyList() }
        val to = try { LocalDate.parse(toIso) } catch (e: DateTimeParseException) { return emptyList() }
        if (to.isBefore(from)) return emptyList()
        val days = java.time.temporal.ChronoUnit.DAYS.between(from, to).toInt() + 1
        if (days > MAX_HISTORY_DAYS) return emptyList()
        return (0 until days).map { from.plusDays(it.toLong()).toString() }
    }

    /** Testo onesto dell'esito dello scarico storico daily. */
    fun statusText(totals: SyncTotals, remoteConnected: Boolean): String = when {
        !remoteConnected ->
            "Storico valori non scaricato: sorgente remota non collegata"
        totals.dates == 0 ->
            "Storico valori rifiutato: finestra non valida (nessuna data sincronizzata)"
        totals.inserted == 0 && totals.updated == 0 ->
            "Storico valori gia' presente: ${totals.dates} giorni controllati, nessun duplicato (${totals.skipped} gia' presenti)"
        else ->
            "Storico valori scaricato: ${totals.inserted} nuovi, ${totals.updated} aggiornati, " +
                "${totals.skipped} gia' presenti su ${totals.dates} giorni"
    }
}
