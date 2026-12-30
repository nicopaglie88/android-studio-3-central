package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.ui.sessioni.MergedSession

/**
 * Cancellazione durevole delle sessioni manuali chiuse — lotto 976
 * (scheda n. 30, E113; richiesta di Nicola dal campo, chat 0,
 * 2026-12-30 07:04), gemella della tombstone pasti (lotto 918,
 * MealDeleteLogic, I-DIA-06) e della protezione E107 (lotto 967).
 *
 * Difetto alla fonte: le sedute Cardio/Camminata registrate vivono nel
 * registro manuale (MergedSession, identita' tipo|inizio|fine), non in
 * Room: il gesto di cancellazione con tap prolungato (specifica di
 * Nicola 2026-12-28 06:25) copriva solo le sedute Pesi, e per le
 * manuali non esisteva NE' gesto NE' percorso di cancellazione —
 * «nessuna tombstone manuale esiste: debito dichiarato del 963»
 * (WorkoutDeleteLogic). Le righe server E107 sono PROTETTE dal piano
 * di cancellazione specchio (lotto 967): la loro cancellazione
 * volontaria passa da QUI, con DELETE dedicata per id deterministico.
 *
 * Disegno (specchio dei pasti):
 * - la cancellazione in app rimuove la sessione dal registro E
 *   registra una tombstone persistente (la chiave manuale) nello
 *   stesso passo: mai l'una senza l'altra;
 * - pull di riconciliazione e guarigione FILTRANO le tombstone: la
 *   sessione cancellata non ricompare e non viene riproposta anche
 *   se la DELETE server fallisce o non e' ancora arrivata;
 * - la DELETE server colpisce SOLO l'id deterministico della riga
 *   E107 cancellata (riuso di WorkoutDeleteLogic.buildDeleteRequest);
 * - esiti onesti: DELETED solo a DELETE accettata (2xx); a fallimento
 *   la tombstone resta attiva e nessun allineamento viene dichiarato.
 */
object ManualDeleteLogic {

    /** Chiave tombstone di una sessione manuale chiusa = sua identita' nel registro. */
    fun tombstoneKey(session: MergedSession): String = ManualSessionSyncLogic.manualKey(session)

    /** Una sessione e' tombstone se la sua chiave e' nell'insieme delle cancellate. */
    fun isTombstoned(session: MergedSession, tombstones: Set<String>): Boolean =
        tombstoneKey(session) in tombstones

    /** Sessioni applicabili da un pull: le tombstone non rientrano mai nel registro. */
    fun filterIncoming(
        incoming: List<MergedSession>,
        tombstones: Set<String>,
    ): List<MergedSession> =
        if (tombstones.isEmpty()) incoming else incoming.filterNot { isTombstoned(it, tombstones) }

    /**
     * Richiesta DELETE PostgREST della riga server della sessione
     * cancellata (tabella workout_sessions, filtro id = id
     * deterministico E107). Null senza JWT o base (nessuna richiesta
     * parte senza sessione, come gli altri canali).
     */
    fun buildDeleteRequest(config: NeonRestConfig, session: MergedSession): NeonHttpRequest? =
        WorkoutDeleteLogic.buildDeleteRequest(
            config,
            WorkoutDeleteOp(
                ManualSessionSyncLogic.TABLE,
                listOf(ManualSessionSyncLogic.serverId(session)),
            ),
        )

    /** Sintesi onesta: DELETED solo se ogni DELETE e' stata accettata (2xx). */
    fun summarize(deleted: Int, total: Int, httpStatus: Int? = null): ManualDeleteResult {
        val outcome = when {
            total == 0 -> ManualDeleteOutcome.NONE
            deleted == total -> ManualDeleteOutcome.DELETED
            deleted > 0 -> ManualDeleteOutcome.PARTIAL
            else -> ManualDeleteOutcome.FAILED
        }
        return ManualDeleteResult(outcome, deleted, total, httpStatus)
    }

    /** Testo di stato: mai «allineato» senza DELETE accettata; la tombstone resta dichiarata. */
    fun statusText(result: ManualDeleteResult): String = when (result.outcome) {
        ManualDeleteOutcome.NO_SESSION ->
            "Cancellazione sessione libera NON propagata: nessuna sessione attiva; la seduta resta nascosta in app (tombstone attiva)."
        ManualDeleteOutcome.NONE ->
            "Cancellazioni sessioni libere: nessuna riga server da rimuovere."
        ManualDeleteOutcome.DELETED ->
            "Sessione libera cancellata anche su Neon (${result.deletedRows} di ${result.totalRows} righe rimosse)."
        ManualDeleteOutcome.PARTIAL ->
            "Cancellazioni sessioni libere PARZIALI su Neon: ${result.deletedRows} di ${result.totalRows} righe rimosse; le sedute restano nascoste in app (tombstone attiva)."
        ManualDeleteOutcome.FAILED ->
            "Cancellazione sessione libera NON riuscita su Neon (HTTP ${result.httpStatus ?: "rete"}): il server conserva la riga, in app resta nascosta (tombstone attiva), nessun allineamento dichiarato."
    }
}

enum class ManualDeleteOutcome { NO_SESSION, NONE, DELETED, PARTIAL, FAILED }

data class ManualDeleteResult(
    val outcome: ManualDeleteOutcome,
    val deletedRows: Int = 0,
    val totalRows: Int = 0,
    val httpStatus: Int? = null,
)
