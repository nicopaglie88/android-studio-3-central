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
 *   da '+'); dal lotto 963 la riga chiusa porta in coda anche l'analisi
 *   di chiusura completa (16 campi; la forma storica a 7 resta leggibile);
 *   righe corrotte ignorate e conteggiate, mai eccezioni.
 */

data class ManualControlState(
    val activeType: ManualSessionType? = null,
    val activeStartSec: Long? = null,
    val closed: List<MergedSession> = emptyList(),
    val rejectedLines: Int = 0,
    /** Lotto 914 (E96): modalita'/obiettivo della sessione Cardio attiva
     *  (CardioModeLogic); null per gli altri tipi e per avvii senza scelta. */
    val activeCardio: CardioModeChoice? = null,
    /**
     * Lotto 976 (scheda n. 30, E113): tombstone delle sessioni chiuse
     * CANCELLATE da Nicola — chiavi manualKey (tipo|inizio|fine),
     * persistite come righe «D|TIPO|start|end». Pull e guarigione le
     * filtrano: una sessione cancellata non ricompare mai (pattern
     * pasti, lotto 918). Nascono SOLO da deleteClosedManual, insieme
     * alla rimozione dalla lista chiuse.
     */
    val deletedKeys: Set<String> = emptySet(),
) {
    val isActive: Boolean get() = activeType != null && activeStartSec != null
}

data class ManualControlResult(
    val state: ManualControlState,
    val reason: String? = null,
    val closedNow: MergedSession? = null,
)

fun startManual(
    state: ManualControlState, type: ManualSessionType, nowSec: Long,
    cardio: CardioModeChoice? = null,
): ManualControlResult {
    if (state.isActive) return ManualControlResult(state,
        "sessione manuale gia' in corso (${state.activeType}); stop prima di avviarne un'altra")
    if (nowSec <= 0) return ManualControlResult(state, "istante di avvio non valido")
    // La scelta modalita' vale SOLO per il Cardio (lotto 914): sugli altri
    // tipi viene ignorata, mai applicata in silenzio a una sessione diversa.
    return ManualControlResult(state.copy(
        activeType = type, activeStartSec = nowSec,
        activeCardio = if (type == ManualSessionType.CARDIO) cardio else null))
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
        state.copy(activeType = null, activeStartSec = null, activeCardio = null, closed = state.closed + merged),
        closedNow = merged,
    )
}

fun serializeManualControl(state: ManualControlState): String {
    val lines = mutableListOf<String>()
    if (state.isActive) {
        // Lotto 914: con scelta Cardio la riga attiva si estende a 5 campi
        // («A|TIPO|start|MODO|TARGET»); senza scelta resta la forma a 3.
        val choice = state.activeCardio
        lines += if (choice == null) "A|${state.activeType!!.name}|${state.activeStartSec}"
            else "A|${state.activeType!!.name}|${state.activeStartSec}|${serializeCardioChoice(choice)}"
    }
    // Lotto 976: righe tombstone «D|TIPO|start|end», una per chiave
    // cancellata, in ordine stabile (la chiave e' tipo|inizio|fine).
    state.deletedKeys.sorted().forEach { key ->
        val p = key.split("|")
        if (p.size == 3) lines += "D|${p[0]}|${p[1]}|${p[2]}"
    }
    state.closed.forEach { m ->
        val cov = (m.coverage * 1000).toInt()
        // Lotto 963 (E107): coda analisi di chiusura (campi 8-16):
        // campioni, FC media/max, minuti di zona, carico Edwards, respiro
        // medio, base FC a riposo, distanza/cadenza dell'automatica
        // combaciante. Prima la riga si fermava alle fonti e l'analisi
        // veniva ricostruita vuota alla rilettura: dopo un riavvio era
        // persa. Le righe storiche a 7 campi restano leggibili (parse).
        val e = m.effort
        lines += "M|${m.type.name}|${m.startSec}|${m.endSec}|${m.verdict.name}|$cov|${m.sources.joinToString("+")}" +
            "|${e.samples}|${e.avgHr ?: "-"}|${e.maxHr ?: "-"}|${e.zoneMinutes.joinToString(",")}|${e.edwardsLoad}" +
            "|${e.avgBreathPerMin ?: "-"}|${e.restingHrBaseBpm ?: "-"}|${m.autoDistanceMeters ?: "-"}|${m.autoAvgCadencePerMin ?: "-"}"
    }
    return lines.joinToString("\n")
}

fun parseManualControl(raw: String?): ManualControlState {
    if (raw.isNullOrBlank()) return ManualControlState()
    var activeType: ManualSessionType? = null
    var activeStart: Long? = null
    var activeCardio: CardioModeChoice? = null
    val closed = mutableListOf<MergedSession>()
    val deletedKeys = mutableSetOf<String>()
    var rejected = 0
    raw.lines().filter { it.isNotBlank() }.forEach { line ->
        val p = line.split("|")
        try {
            when (p[0]) {
                "A" -> {
                    // Forma storica a 3 campi e forma lotto 914 a 5 campi
                    // (con scelta Cardio): entrambe valide, mai mescolate.
                    if ((p.size != 3 && p.size != 5) || activeType != null) { rejected++; return@forEach }
                    activeType = ManualSessionType.valueOf(p[1]); activeStart = p[2].toLong()
                    if (p.size == 5) activeCardio = parseCardioChoice("${p[3]}|${p[4]}")
                }
                "M" -> {
                    // Forma storica a 7 campi (analisi vuota, comportamento
                    // storico) e forma lotto 963 a 16 campi (analisi di
                    // chiusura completa): entrambe valide, mai mescolate.
                    if (p.size != 7 && p.size != 16) { rejected++; return@forEach }
                    val type = ManualSessionType.valueOf(p[1])
                    val start = p[2].toLong(); val end = p[3].toLong()
                    if (end <= start) { rejected++; return@forEach }
                    val effort = if (p.size == 7) {
                        EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0)
                    } else {
                        val zones = p[10].split(",").map { it.toDouble() }
                        if (zones.size != 4) { rejected++; return@forEach }
                        EffortAnalysis(
                            samples = p[7].toInt(),
                            avgHr = p[8].toIntOrNull(), maxHr = p[9].toIntOrNull(),
                            zoneMinutes = zones, edwardsLoad = p[11].toDouble(),
                            avgBreathPerMin = p[12].toDoubleOrNull(),
                            restingHrBaseBpm = p[13].toIntOrNull(),
                        )
                    }
                    closed += MergedSession(
                        type = type, startSec = start, endSec = end,
                        sources = p[6].split("+").filter { it.isNotBlank() }.toSet().ifEmpty { setOf("MANUALE") },
                        verdict = MatchVerdict.valueOf(p[4]),
                        coverage = p[5].toInt() / 1000.0,
                        divergenceNote = null,
                        effort = effort,
                        autoDistanceMeters = if (p.size == 16) p[14].toDoubleOrNull() else null,
                        autoAvgCadencePerMin = if (p.size == 16) p[15].toIntOrNull() else null,
                    )
                }
                "D" -> {
                    // Lotto 976: riga tombstone «D|TIPO|start|end».
                    val key = parseTombstoneLine(p)
                    if (key == null) rejected++ else deletedKeys += key
                }
                else -> rejected++
            }
        } catch (e: Exception) { rejected++ }
    }
    return ManualControlState(activeType, activeStart, closed, rejected,
        activeCardio = if (activeType == ManualSessionType.CARDIO) activeCardio else null,
        deletedKeys = deletedKeys)
}

/**
 * Lotto 976 (scheda n. 30, E113): cancellazione di una sessione
 * manuale CHIUSA dal registro — rimozione dalla lista chiuse E
 * tombstone persistente nello STESSO passo (mai l'una senza l'altra:
 * senza tombstone il pull la reimporterebbe dal server, senza
 * rimozione resterebbe visibile). Sessione assente dal registro:
 * rifiuto dichiarato, stato invariato, nessuna tombstone inventata.
 * La DELETE della riga server e' del canale sync (hook del ViewModel),
 * best-effort e dichiarata: la tombstone copre ogni suo fallimento.
 */
fun deleteClosedManual(
    state: ManualControlState,
    session: MergedSession,
): ManualControlResult {
    val key = "${session.type.name}|${session.startSec}|${session.endSec}"
    if (state.closed.none {
            it.type == session.type && it.startSec == session.startSec && it.endSec == session.endSec
        }
    ) return ManualControlResult(state, "sessione non presente nel registro: nessuna cancellazione")
    return ManualControlResult(state.copy(
        closed = state.closed.filterNot {
            it.type == session.type && it.startSec == session.startSec && it.endSec == session.endSec
        },
        deletedKeys = state.deletedKeys + key,
    ))
}

/** Testo onesto del verdetto di combacio per la vista sessioni. */
fun verdictText(m: MergedSession): String = when (m.verdict) {
    MatchVerdict.COMBACIA -> "combacia con l'automatica (copertura ${(m.coverage * 100).toInt()}%): una sola sessione, riscontri MANUALE+AUTOMATICA"
    MatchVerdict.DIVERGE_TIPO -> "DIVERGE per tipo: ${m.divergenceNote ?: "vale il controllo di Nicola"}"
    MatchVerdict.DIVERGE_FINESTRA -> "DIVERGE per finestra: ${m.divergenceNote ?: "vale il controllo di Nicola"}"
    MatchVerdict.NON_RILEVATA -> "non rilevata dall'automatico: registrata solo dal controllo manuale"
}

/**
 * Lotto 976: chiave tombstone da una riga «D|TIPO|start|end» del
 * registro — null se la riga non e' valida (campi, tipo, fine <=
 * inizio): il chiamante la conta tra le rifiutate, mai eccezioni.
 */
private fun parseTombstoneLine(p: List<String>): String? {
    if (p.size != 4) return null
    val type = runCatching { ManualSessionType.valueOf(p[1]) }.getOrNull() ?: return null
    val start = p[2].toLongOrNull() ?: return null
    val end = p[3].toLongOrNull() ?: return null
    if (end <= start) return null
    return "${type.name}|$start|$end"
}
