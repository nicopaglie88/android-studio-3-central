import it.evoluzione.evo4.data.sync.ManualSessionSyncLogic
import it.evoluzione.evo4.data.sync.SessionMatchLogic
import it.evoluzione.evo4.ui.sessioni.EffortAnalysis
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MatchVerdict
import it.evoluzione.evo4.ui.sessioni.MergedSession
import it.evoluzione.evo4.ui.sessioni.buildSessionsView

/**
 * Test di regressione E123 (lotto 985, metodo N — scritto PRIMA della
 * correzione): gli esiti session_matches arrivano in app (lotto 981) ma
 * il testo-verdetto era reso solo nella riga «Ultima:» della card tipo,
 * nascosta quando il tipo e' «fatto oggi» — con Pesi e Cardio entrambi
 * fatti oggi il verdetto non si vedeva da nessuna schermata (ricollaudo
 * chat 6 sulla 1186, punto 2). Regola: la vista sessioni espone
 * verdictRows — una riga per sessione EVO con riga server, indipendente
 * dallo stato «fatto oggi» — e Allenamento la rende senza condizioni.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    val effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0)
    val cardio = MergedSession(
        type = ManualSessionType.CARDIO, startSec = 1767085200L, endSec = 1767088140L,
        sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA,
        coverage = 0.0, divergenceNote = null, effort = effort,
    )
    val pesi = MergedSession(
        type = ManualSessionType.PESI, startSec = 1767078000L, endSec = 1767081340L,
        sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA,
        coverage = 0.0, divergenceNote = null, effort = effort,
    )
    val cardioId = ManualSessionSyncLogic.serverId(cardio)
    val pesiId = ManualSessionSyncLogic.serverId(pesi)
    val json = """
    [
      {"id":"a1","session_date":"2026-12-30","evo_session_id":"$cardioId","fitbit_session_key":"2026-12-30|exercise|1","classe":"Cardio","esito":"evo_vigente","regola":"finestra EVO vigente","kcal_vigente":499.69,"kcal_metodo":"Keytel","minuti_vigenti":49.1,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a2","session_date":"2026-12-30","evo_session_id":"$pesiId","fitbit_session_key":"2026-12-30|exercise|2","classe":"Pesi","esito":"evo_vigente","regola":"finestra EVO vigente","kcal_vigente":null,"kcal_metodo":"non_calcolabile_attesa_sync_scheda8","minuti_vigenti":55.7,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a3","session_date":"2026-12-30","evo_session_id":null,"fitbit_session_key":"2026-12-30|exercise|3","classe":"Cardio","esito":"fitbit_autonoma","regola":"nessuna sessione EVO abbinata: vige Fitbit","kcal_vigente":201,"kcal_metodo":"Fitbit","minuti_vigenti":28.5,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"}
    ]
    """.trimIndent()
    val parsed = SessionMatchLogic.parseMatches(json)!!
    val matches = parsed.matches

    // 1) Funzione pura: una riga per sessione EVO abbinata, col testo
    // server; la riga autonoma (nessuna sessione EVO) resta fuori.
    val rows = SessionMatchLogic.verdictRowsForSessions(matches, listOf(cardio, pesi))
    ck(rows.size == 2, "verdictRows: 2 righe attese, trovate ${rows.size}: $rows")
    ck(rows.any { it.startsWith("CARDIO") && it.contains("riconciliazione server") && it.contains("499,7") },
        "verdictRows: riga Cardio col verdetto server: $rows")
    ck(rows.any { it.startsWith("PESI") && it.contains("non calcolabili") },
        "verdictRows: riga Pesi con non-calcolabilita' dichiarata: $rows")

    // 2) Vista: verdictRows popolate anche con ENTRAMBI i tipi nel
    // registro (il caso «entrambi fatti oggi» del ricollaudo).
    val view = buildSessionsView(null, listOf(cardio, pesi), monitoringConnected = false, serverMatches = matches)
    ck(view.verdictRows == rows, "vista: verdictRows = righe pure: ${view.verdictRows}")

    // 3) Senza righe server: nessuna riga verdetto, manualRows storiche.
    val viewLocal = buildSessionsView(null, listOf(cardio, pesi), monitoringConnected = false)
    ck(viewLocal.verdictRows.isEmpty(), "vista senza server: verdictRows vuote")
    ck(viewLocal.manualRows.size == 2, "vista senza server: manualRows invariate")

    println("VerdettoVisibile985Check OK")
}
