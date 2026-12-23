package it.evoluzione.evo4.ui.sessioni

/**
 * Vista «Rilevamenti» (passo 356, fronte 7): righe oneste per sessioni
 * automatiche rilevate, candidati scartati e sessioni manuali fuse.
 * Il monitoraggio reale (sensori AR/cadenza/BLE) NON e' ancora cablato:
 * finche' [monitoringConnected] e' false la vista lo dichiara e non
 * mostra mai rilevamenti come se fossero live. I dati mostrati sono
 * solo quelli passati dal chiamante (registro persistito / motore).
 */

data class SessionsViewState(
    val monitoringConnected: Boolean,
    val monitoringNote: String,
    val autoRows: List<String>,
    val discardedRows: List<String>,
    val manualRows: List<String>,
    val emptyText: String?,
)

private fun hhmm(sec: Long): String {
    val s = ((sec % 86400) + 86400) % 86400
    return "%02d:%02d".format(s / 3600, (s % 3600) / 60)
}

private fun durText(sec: Long): String = "${sec / 60} min"

fun buildSessionsView(
    detection: DetectionResult?,
    manual: List<MergedSession>,
    monitoringConnected: Boolean,
): SessionsViewState {
    val note = if (monitoringConnected)
        "monitoraggio collegato: rilevamenti dal motore del passo 355"
    else
        "monitoraggio NON ancora collegato: sensori e battito reali entrano col cablaggio del servizio; qui vedi solo il registro manuale e i rilevamenti gia' calcolati"
    val autoRows = detection?.sessions?.map { s ->
        "${s.type} ${hhmm(s.startSec)}–${hhmm(s.endSec)} (${durText(s.durationSec)}) · segnali ${s.signals.joinToString("+")} · congruenza: ${s.congruenceNote}"
    } ?: emptyList()
    val discardedRows = detection?.discarded?.map { d ->
        "candidato scartato ${hhmm(d.startSec)} (${durText(d.durationSec)}): ${d.reason}"
    } ?: emptyList()
    val manualRows = manual.map { m ->
        "${m.type} ${hhmm(m.startSec)}–${hhmm(m.endSec)} (${durText(m.durationSec)}) · ${verdictText(m)}"
    }
    val empty = if (autoRows.isEmpty() && manualRows.isEmpty())
        if (monitoringConnected)
            "nessuna sessione registrata: avvia il monitoraggio o una sessione manuale"
        else
            "nessuna sessione registrata: avvia una sessione manuale oppure attendi il cablaggio del monitoraggio"
    else null
    return SessionsViewState(monitoringConnected, note, autoRows, discardedRows, manualRows, empty)
}
