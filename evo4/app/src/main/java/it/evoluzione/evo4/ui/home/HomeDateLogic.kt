package it.evoluzione.evo4.ui.home

/**
 * Lotto 518 (correzione da collaudo 2026-12-24 23:21): la Home non deve
 * restare ferma su un giorno passato quando torna in primo piano.
 * Logica pura di decisione, provata su host:
 * - giorno selezionato diverso da oggi -> al resume si torna a OGGI;
 * - il giorno di calendario e' cambiato dall'ultimo caricamento (app
 *   rimasta in memoria a cavallo di mezzanotte) -> si torna a OGGI
 *   anche se il giorno selezionato era "oggi" al caricamento;
 * - dentro la stessa sessione e lo stesso giorno la navigazione per
 *   data resta libera: nessun reset.
 */
object HomeDateLogic {

    fun shouldResetToToday(
        selectedIso: String?,
        todayIso: String,
        loadedForTodayIso: String?,
    ): Boolean {
        if (loadedForTodayIso != null && loadedForTodayIso != todayIso) return true
        return selectedIso != null && selectedIso != todayIso
    }

    /** Giorno da caricare al resume: oggi se scatta il reset, altrimenti il selezionato. */
    fun dateToLoadOnResume(
        selectedIso: String?,
        todayIso: String,
        loadedForTodayIso: String?,
    ): String =
        if (shouldResetToToday(selectedIso, todayIso, loadedForTodayIso)) todayIso
        else selectedIso ?: todayIso
}
