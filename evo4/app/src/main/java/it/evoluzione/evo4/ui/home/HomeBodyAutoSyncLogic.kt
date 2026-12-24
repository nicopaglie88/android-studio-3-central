package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DaySnapshot
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * Innesco automatico dello scarico storico CORPO all'apertura
 * della Home (lotto 511, correzione da collaudo 2026-12-24 20:51).
 *
 * Guasto: la Home legge solo lo store locale e lo scarico storico
 * daily_values (lotto 507) partiva solo dal pulsante in Evoluzione:
 * chi apriva la Home senza passare da Evoluzione vedeva «N/D» in
 * CORPO pur avendo lo storico completo su Neon.
 *
 * Regola pura: lo scarico parte UNA sola volta per sessione, solo
 * con remoto collegato, quando il CORPO locale e' vuoto (nessuna
 * rilevazione BIA reale) oppure l'ultima rilevazione BIA reale e'
 * piu' vecchia di [STALE_DAYS] giorni. Mai a ogni apertura, mai
 * se il remoto non e' collegato (dichiarazione onesta invariata).
 */
object HomeBodyAutoSyncLogic {

    /** Oltre questa eta' l'ultimo BIA e' «vecchio»: banda rossa. */
    const val STALE_DAYS: Long = 7

    /**
     * Data dell'ultima rilevazione BIA REALE negli snapshot:
     * giorni a composizione zero (impedenza fallita, lotto 506)
     * non contano. Null = nessuna rilevazione BIA locale.
     */
    fun latestBiaDate(snapshots: List<DaySnapshot>): String? =
        snapshots
            .filter { snap -> !isZeroCompositionDay(snap) }
            .filter { snap -> BODY_BIA_CODES.any { code -> snap.values[code]?.valueNumeric != null } }
            .maxOfOrNull { it.recordDate }

    fun shouldTrigger(
        remoteConnected: Boolean,
        alreadyAttemptedThisSession: Boolean,
        latestBiaIso: String?,
        todayIso: String,
    ): Boolean {
        if (!remoteConnected || alreadyAttemptedThisSession) return false
        val today = try { LocalDate.parse(todayIso) } catch (e: DateTimeParseException) { return false }
        if (latestBiaIso == null) return true
        val latest = try { LocalDate.parse(latestBiaIso) } catch (e: DateTimeParseException) { return true }
        return ChronoUnit.DAYS.between(latest, today) > STALE_DAYS
    }
}
