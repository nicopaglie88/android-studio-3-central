package it.evoluzione.evo4.ui.sessioni

/**
 * Vista «Rilevamenti» (passo 356, fronte 7): righe oneste per sessioni
 * automatiche rilevate, candidati scartati e sessioni manuali fuse.
 * Il monitoraggio reale e' cablato (controller 357, BLE 359, servizio
 * foreground 360, robustezza BLE 381), ma lo stato dichiarato resta
 * distinto in tre casi (passo 382): mai collegato, collegato e IN
 * ESECUZIONE, collegato ma FERMO — in quest'ultimo caso la vista
 * mostra solo il registro gia' calcolato e dichiara che nessuna
 * sessione nuova viene rilevata finche' il monitoraggio non riparte;
 * mai rilevamenti presentati come live quando non lo sono.
 */

data class SessionsViewState(
    val monitoringConnected: Boolean,
    val monitoringRunning: Boolean,
    val monitoringNote: String,
    val autoRows: List<String>,
    val discardedRows: List<String>,
    val manualRows: List<String>,
    val emptyText: String?,
    // Lotto 985 (E123): righe-verdetto server SEMPRE raggiungibili in
    // Allenamento (blocco dedicato, indipendente da «fatto oggi»);
    // vuote senza righe server. Default per i chiamanti esistenti.
    val verdictRows: List<String> = emptyList(),
    // Lotto 988 (Serie 2 Coppia A A1, R11): vista «Sessioni
    // riconciliate» — TUTTE le righe session_matches (autonome
    // incluse); senza righe server, stato vuoto DICHIARATO in
    // reconciledEmptyText invece delle righe. Default per i
    // chiamanti esistenti.
    val reconciledRows: List<String> = emptyList(),
    val reconciledEmptyText: String? = null,
)

// Lotto 903 (E90/T6-34): gli orari delle righe usano la sede unica
// hhmmRome (ManualSquaresLogic, Europe/Rome) — rimossa la formattazione
// locale da epoca in UTC (fratello dello stesso difetto del banner).

private fun durText(sec: Long): String = "${sec / 60} min"

fun buildSessionsView(
    detection: DetectionResult?,
    manual: List<MergedSession>,
    monitoringConnected: Boolean,
    monitoringRunning: Boolean = false,
    // Lotto 981 (E121): righe della riconciliazione server
    // (session_matches) gia' lette dal ViewModel; vuote = solo
    // verdetto locale, comportamento storico invariato.
    serverMatches: List<it.evoluzione.evo4.data.sync.SessionMatch> = emptyList(),
): SessionsViewState {
    val note = when {
        monitoringConnected && monitoringRunning ->
            "monitoraggio collegato e attivo: rilevamenti dal motore sui campioni reali"
        monitoringConnected ->
            "monitoraggio collegato ma FERMO: qui vedi solo i rilevamenti gia' calcolati dal registro; nessuna sessione nuova viene rilevata finche' non lo riavvii"
        else ->
            "monitoraggio mai avviato: qui vedi solo il registro manuale; le sessioni automatiche arrivano solo con il monitoraggio attivo"
    }
    val autoRows = detection?.sessions?.map { s ->
        "${s.type} ${hhmmRome(s.startSec)}–${hhmmRome(s.endSec)} (${durText(s.durationSec)}) · segnali ${s.signals.joinToString("+")} · congruenza: ${s.congruenceNote} · ${effortSummaryText(s.effort)}"
    } ?: emptyList()
    val discardedRows = detection?.discarded?.map { d ->
        "candidato scartato ${hhmmRome(d.startSec)} (${durText(d.durationSec)}): ${d.reason}"
    } ?: emptyList()
    val manualRows = manual.map { m ->
        // Lotto 981 (E121): con la riga server presente vince l'esito
        // della riconciliazione (SessionMatchLogic.verdictTextFor).
        "${m.type} ${hhmmRome(m.startSec)}–${hhmmRome(m.endSec)} (${durText(m.durationSec)}) · ${it.evoluzione.evo4.data.sync.SessionMatchLogic.verdictTextFor(m, serverMatches)} · ${effortSummaryText(m.effort)}"
    }
    val empty = if (autoRows.isEmpty() && manualRows.isEmpty())
        if (monitoringConnected && !monitoringRunning)
            "nessuna sessione registrata: riavvia il monitoraggio o avvia una sessione manuale"
        else
            "nessuna sessione registrata: avvia il monitoraggio o una sessione manuale"
    else null
    // Lotto 985 (E123): verdetti server come superficie a se', non solo
    // dentro le righe del registro (la «Ultima:» in facciata e' gated).
    val verdictRows = it.evoluzione.evo4.data.sync.SessionMatchLogic.verdictRowsForSessions(serverMatches, manual)
    // Lotto 988: vista «Sessioni riconciliate» (R11) dagli stessi
    // serverMatches — tutte le righe, o stato vuoto dichiarato.
    val reconciledRows = it.evoluzione.evo4.data.sync.SessionMatchLogic.reconciledRows(serverMatches)
    val reconciledEmptyText = it.evoluzione.evo4.data.sync.SessionMatchLogic.reconciledEmptyText(serverMatches)
    return SessionsViewState(monitoringConnected, monitoringRunning, note, autoRows, discardedRows, manualRows, empty, verdictRows, reconciledRows, reconciledEmptyText)
}
