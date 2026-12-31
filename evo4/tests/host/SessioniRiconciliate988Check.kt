import it.evoluzione.evo4.data.sync.SessionMatchLogic
import it.evoluzione.evo4.ui.sessioni.buildSessionsView

/**
 * Test del lotto 988 (Serie 2 · Coppia A · A1, R11) — scritto PRIMA
 * dell'implementazione. Regola: la vista «Sessioni riconciliate»
 * rende OGNI riga session_matches (anche le fitbit_autonoma, che i
 * lotti 981/985 escludevano), una riga per sessione con l'esito
 * server; senza righe server lo stato vuoto e' DICHIARATO (testo
 * esplicito), mai righe inventate ne' valori di ripiego.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    val json = """
    [
      {"id":"a1","session_date":"2026-12-30","evo_session_id":"evo-cardio-1","fitbit_session_key":"2026-12-30|exercise|1","classe":"Cardio","esito":"evo_vigente","regola":"finestra EVO vigente","kcal_vigente":499.69,"kcal_metodo":"Keytel","minuti_vigenti":49.1,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a2","session_date":"2026-12-30","evo_session_id":"evo-pesi-1","fitbit_session_key":"2026-12-30|exercise|2","classe":"Pesi","esito":"evo_vigente","regola":"finestra EVO vigente","kcal_vigente":null,"kcal_metodo":"non_calcolabile_attesa_sync_scheda8","minuti_vigenti":55.7,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a3","session_date":"2026-12-30","evo_session_id":null,"fitbit_session_key":"2026-12-30|exercise|3","classe":"Cardio","esito":"fitbit_autonoma","regola":"nessuna sessione EVO abbinata: vige Fitbit","kcal_vigente":201,"kcal_metodo":"Fitbit","minuti_vigenti":28.5,"annotazioni":null,"computed_at":"2026-12-30T10:12:00Z"},
      {"id":"a0","session_date":"2026-12-29","evo_session_id":"evo-cardio-0","fitbit_session_key":"2026-12-29|exercise|1","classe":"Cardio","esito":"assorbita","regola":"frammento assorbito","kcal_vigente":310,"kcal_metodo":"Keytel","minuti_vigenti":35.0,"annotazioni":null,"computed_at":"2026-12-29T10:12:00Z"}
    ]
    """.trimIndent()
    val matches = SessionMatchLogic.parseMatches(json)!!.matches

    // 1) Funzione pura: TUTTE le righe, autonoma inclusa, ordine
    // deterministico per data (la 2026-12-29 prima delle 2026-12-30).
    val rows = SessionMatchLogic.reconciledRows(matches)
    ck(rows.size == 4, "reconciledRows: 4 righe attese, trovate ${rows.size}: $rows")
    ck(rows.first().startsWith("2026-12-29"), "reconciledRows: prima riga = data piu' vecchia: ${rows.first()}")
    ck(rows.any { it.contains("Cardio") && it.contains("fitbit_autonoma") || it.contains("vige Fitbit") },
        "reconciledRows: riga autonoma presente col suo esito: $rows")
    ck(rows.any { it.contains("Pesi") && it.contains("non calcolabili") },
        "reconciledRows: riga Pesi con non-calcolabilita' dichiarata: $rows")
    ck(rows.any { it.contains("assorbito") }, "reconciledRows: esito assorbita reso (testo server «automatico assorbito»): $rows")

    // 2) Stato vuoto: con righe presenti nessun testo vuoto; senza
    // righe, testo dichiarato e nessuna riga.
    ck(SessionMatchLogic.reconciledEmptyText(matches) == null, "emptyText: null con righe presenti")
    val emptyText = SessionMatchLogic.reconciledEmptyText(emptyList())
    ck(emptyText != null && emptyText.contains("nessuna sessione riconciliata"),
        "emptyText: stato vuoto dichiarato senza righe server: $emptyText")
    ck(SessionMatchLogic.reconciledRows(emptyList()).isEmpty(), "reconciledRows: vuota senza righe")

    // 3) Vista: campi popolati da buildSessionsView; senza server,
    // stato vuoto dichiarato e verdictRows 985 invariate (vuote).
    val view = buildSessionsView(null, emptyList(), monitoringConnected = false, serverMatches = matches)
    ck(view.reconciledRows == rows, "vista: reconciledRows = righe pure")
    ck(view.reconciledEmptyText == null, "vista: emptyText null con righe")
    val viewEmpty = buildSessionsView(null, emptyList(), monitoringConnected = false)
    ck(viewEmpty.reconciledRows.isEmpty() && viewEmpty.reconciledEmptyText == emptyText,
        "vista senza server: stato vuoto dichiarato")
    ck(viewEmpty.verdictRows.isEmpty(), "vista senza server: verdictRows 985 invariate")

    println("SessioniRiconciliate988Check OK")
}
