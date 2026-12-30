import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.data.sync.ManualDeleteLogic
import it.evoluzione.evo4.data.sync.ManualSessionSyncLogic
import it.evoluzione.evo4.ui.sessioni.EffortAnalysis
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MatchVerdict
import it.evoluzione.evo4.ui.sessioni.MergedSession
import it.evoluzione.evo4.ui.sessioni.deleteClosedManual
import it.evoluzione.evo4.ui.sessioni.parseManualControl
import it.evoluzione.evo4.ui.sessioni.serializeManualControl

// Lotto 976 (scheda n. 30, E113; fuga registrata in REGISTRO-FUGHE,
// metodo N): una seduta Cardio/Camminata REGISTRATA deve poter essere
// cancellata col tap prolungato e la cancellazione deve essere
// DUREVOLE — niente resurrezione da pull di riconciliazione, niente
// riproposizione dalla guarigione, DELETE server per l'id
// deterministico della riga E107. Scenario del campo (Nicola, chat 0,
// 2026-12-30 07:04, in allenamento sulla candidata corrente): le righe
// recentActivity/merged non avevano ne' gesto ne' percorso di
// cancellazione e per le manuali non esisteva tombstone.
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    val effort = EffortAnalysis(
        samples = 37, avgHr = 125, maxHr = 162,
        zoneMinutes = listOf(1.5, 10.0, 20.0, 5.5), edwardsLoad = 42.5,
        avgBreathPerMin = 14.5, restingHrBaseBpm = 58,
    )
    val cardio = MergedSession(
        type = ManualSessionType.CARDIO, startSec = 1767085200L, endSec = 1767088800L,
        sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA,
        coverage = 0.0, divergenceNote = "non rilevata dall'automatico sulla stessa finestra",
        effort = effort,
    )
    val camminata = MergedSession(
        type = ManualSessionType.CAMMINATA, startSec = 1767000000L, endSec = 1767001800L,
        sources = setOf("MANUALE", "AUTOMATICA"), verdict = MatchVerdict.COMBACIA,
        coverage = 0.8, divergenceNote = null, effort = effort,
    )

    // 1) Cancellazione nel registro: la sessione sparisce dalle chiuse
    //    E la tombstone nasce nello stesso passo (mai l'una senza l'altra).
    val state0 = parseManualControl(serializeManualControl(
        it.evoluzione.evo4.ui.sessioni.ManualControlState(closed = listOf(cardio, camminata))))
    ck(state0.closed.size == 2 && state0.deletedKeys.isEmpty(), "registro iniziale: 2 chiuse, 0 tombstone")
    val del = deleteClosedManual(state0, cardio)
    ck(del.reason == null, "cancellazione accettata: ${del.reason}")
    ck(del.state.closed == listOf(camminata), "la Cardio sparisce dalle chiuse, la Camminata resta")
    ck(del.state.deletedKeys == setOf(ManualDeleteLogic.tombstoneKey(cardio)),
        "tombstone registrata per la Cardio cancellata: ${del.state.deletedKeys}")

    // 2) La tombstone SOPRAVVIVE alla serializzazione del registro
    //    (riavvio app/telefono): rilettura = stessa tombstone, e la
    //    sessione cancellata NON e' tra le chiuse rilette.
    val reread = parseManualControl(serializeManualControl(del.state))
    ck(reread.deletedKeys == del.state.deletedKeys, "tombstone persistente al roundtrip")
    ck(reread.closed == listOf(camminata), "chiuse rilette senza la cancellata")

    // 3) Anti-resurrezione dal pull: la sessione cancellata, ancora
    //    presente sul server (DELETE non ancora arrivata), NON viene
    //    reimportata dalla riconciliazione; una sessione nuova si'.
    val nuova = MergedSession(
        type = ManualSessionType.CARDIO, startSec = 1767092400L, endSec = 1767094200L,
        sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA,
        coverage = 0.0, divergenceNote = null, effort = effort,
    )
    val afterPull = ManualSessionSyncLogic.applyReconciled(
        reread.closed, listOf(cardio, nuova), reread.deletedKeys)
    ck(afterPull.none { ManualDeleteLogic.tombstoneKey(it) == ManualDeleteLogic.tombstoneKey(cardio) },
        "pull NON resuscita la sessione cancellata")
    ck(afterPull.any { it.startSec == nuova.startSec }, "pull importa la sessione nuova non tombstone")
    ck(ManualDeleteLogic.filterIncoming(listOf(cardio, nuova), reread.deletedKeys) == listOf(nuova),
        "filterIncoming scarta solo le tombstone")

    // 4) Anti-riproposizione dalla guarigione: una chiusa tombstone
    //    assente sul server NON e' tra le missing da reinviare.
    val missing = ManualSessionSyncLogic.missingOnServer(
        listOf(cardio, camminata), emptyList(), setOf(ManualDeleteLogic.tombstoneKey(cardio)))
    ck(missing == listOf(camminata), "guarigione ripropone solo le non tombstone: $missing")

    // 5) DELETE server: richiesta PostgREST sull'id deterministico
    //    E107 della sessione cancellata; senza JWT nessuna richiesta.
    val config = NeonRestConfig(baseUrl = "https://neon.example/rest/v1", schema = "evoluzione", bearerToken = "jwt-di-prova")
    val req = ManualDeleteLogic.buildDeleteRequest(config, cardio)
    ck(req != null && req.method == "DELETE", "richiesta DELETE costruita")
    ck(req!!.url == "https://neon.example/rest/v1/workout_sessions?id=eq.${ManualSessionSyncLogic.serverId(cardio)}",
        "DELETE per id deterministico: ${req.url}")
    ck(ManualDeleteLogic.buildDeleteRequest(config.copy(bearerToken = ""), cardio) == null,
        "senza JWT nessuna richiesta DELETE")

    // 6) Cancellazione di una sessione NON nel registro: rifiuto
    //    dichiarato, stato invariato, nessuna tombstone inventata.
    val ghost = deleteClosedManual(reread, cardio)
    ck(ghost.reason != null && ghost.state == reread, "sessione assente: rifiuto onesto, stato invariato")

    // 7) Sintesi onesta: DELETED solo a DELETE tutte accettate.
    ck(ManualDeleteLogic.summarize(1, 1).outcome.name == "DELETED", "sintesi DELETED a 1/1")
    ck(ManualDeleteLogic.summarize(0, 1).outcome.name == "FAILED", "sintesi FAILED a 0/1")
    ck(ManualDeleteLogic.statusText(ManualDeleteLogic.summarize(0, 1)).contains("NON riuscita"),
        "testo onesto a DELETE fallita (la tombstone resta, nessun allineamento dichiarato)")

    println("CancellazioneManuale976Check OK")
}
