package it.evoluzione.evo4.ui.sessioni

/**
 * Controllo avvio/stop delle sessioni MANUALI (passo 356, fronte 7):
 * stato puro della sessione manuale in corso + registro delle sessioni
 * manuali chiuse e fuse (MergedSession del passo 355). Regole:
 * - una sola sessione manuale attiva alla volta: un secondo avvio e'
 *   rifiutato con motivo dichiarato, mai sostituita in silenzio;
 * - stop senza sessione attiva o con fine <= inizio: rifiutato;
 * - la chiusura fonde SEMPRE con mergeManualWithAuto (passo 355):
 *   una sola sessione registrata, divergenze dichiarate;
 * - persistenza tollerante riga per riga: attiva «A|TIPO|start»,
 *   chiuse «M|TIPO|start|end|VERDETTO|copertura%|fonti» (fonti separate
 *   da '+'); righe corrotte ignorate e conteggiate, mai eccezioni.
 */

data class ManualControlState(
    val activeType: ManualSessionType? = null,
    val activeStartSec: Long? = null,
    val closed: List<MergedSession> = emptyList(),
    val rejectedLines: Int = 0,
) {
    val isActive: Boolean get() = activeType != null && activeStartSec != null
}

data class ManualControlResult(
    val state: ManualControlState,
    val reason: String? = null,
    val closedNow: MergedSession? = null,
)

fun startManual(state: ManualControlState, type: ManualSessionType, nowSec: Long): ManualControlResult {
    if (state.isActive) return ManualControlResult(state,
        "sessione manuale gia' in corso (${state.activeType}); stop prima di avviarne un'altra")
    if (nowSec <= 0) return ManualControlResult(state, "istante di avvio non valido")
    return ManualControlResult(state.copy(activeType = type, activeStartSec = nowSec))
}

fun stopManual(
    state: ManualControlState,
    nowSec: Long,
    autoSessions: List<DetectedSession> = emptyList(),
    hrSamples: List<Pair<Long, Int>> = emptyList(),
    breathSamples: List<Pair<Long, Double>> = emptyList(),
    restingHrBaseBpm: Int? = null,
): ManualControlResult {
    val type = state.activeType ?: return ManualControlResult(state, "nessuna sessione manuale in corso")
    val start = state.activeStartSec ?: return ManualControlResult(state, "nessuna sessione manuale in corso")
    val manual = ManualSession(type, start, nowSec)
    val merged = mergeManualWithAuto(manual, autoSessions, hrSamples, breathSamples = breathSamples, restingHrBaseBpm = restingHrBaseBpm)
        ?: return ManualControlResult(state, "fine non valida (fine <= inizio): sessione non chiusa")
    return ManualControlResult(
        state.copy(activeType = null, activeStartSec = null, closed = state.closed + merged),
        closedNow = merged,
    )
}

fun serializeManualControl(state: ManualControlState): String {
    val lines = mutableListOf<String>()
    if (state.isActive) lines += "A|${state.activeType!!.name}|${state.activeStartSec}"
    state.closed.forEach { m ->
        val cov = (m.coverage * 1000).toInt()
        lines += "M|${m.type.name}|${m.startSec}|${m.endSec}|${m.verdict.name}|$cov|${m.sources.joinToString("+")}"
    }
    return lines.joinToString("\n")
}

fun parseManualControl(raw: String?): ManualControlState {
    if (raw.isNullOrBlank()) return ManualControlState()
    var activeType: ManualSessionType? = null
    var activeStart: Long? = null
    val closed = mutableListOf<MergedSession>()
    var rejected = 0
    raw.lines().filter { it.isNotBlank() }.forEach { line ->
        val p = line.split("|")
        try {
            when (p[0]) {
                "A" -> {
                    if (p.size != 3 || activeType != null) { rejected++; return@forEach }
                    activeType = ManualSessionType.valueOf(p[1]); activeStart = p[2].toLong()
                }
                "M" -> {
                    if (p.size != 7) { rejected++; return@forEach }
                    val type = ManualSessionType.valueOf(p[1])
                    val start = p[2].toLong(); val end = p[3].toLong()
                    if (end <= start) { rejected++; return@forEach }
                    closed += MergedSession(
                        type = type, startSec = start, endSec = end,
                        sources = p[6].split("+").filter { it.isNotBlank() }.toSet().ifEmpty { setOf("MANUALE") },
                        verdict = MatchVerdict.valueOf(p[4]),
                        coverage = p[5].toInt() / 1000.0,
                        divergenceNote = null,
                        effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0),
                    )
                }
                else -> rejected++
            }
        } catch (e: Exception) { rejected++ }
    }
    return ManualControlState(activeType, activeStart, closed, rejected)
}

/** Testo onesto del verdetto di combacio per la vista sessioni. */
fun verdictText(m: MergedSession): String = when (m.verdict) {
    MatchVerdict.COMBACIA -> "combacia con l'automatica (copertura ${(m.coverage * 100).toInt()}%): una sola sessione, riscontri MANUALE+AUTOMATICA"
    MatchVerdict.DIVERGE_TIPO -> "DIVERGE per tipo: ${m.divergenceNote ?: "vale il controllo di Nicola"}"
    MatchVerdict.DIVERGE_FINESTRA -> "DIVERGE per finestra: ${m.divergenceNote ?: "vale il controllo di Nicola"}"
    MatchVerdict.NON_RILEVATA -> "non rilevata dall'automatico: registrata solo dal controllo manuale"
}
