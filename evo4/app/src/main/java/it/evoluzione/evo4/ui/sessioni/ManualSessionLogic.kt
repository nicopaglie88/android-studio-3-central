package it.evoluzione.evo4.ui.sessioni

/**
 * Sessioni MANUALI in Allenamento (Nicola, 2026-12-23 13:53, parte del
 * fronte 7): avvio/stop manuali per PESI, CARDIO e CAMMINATA, affiancati
 * al rilevamento automatico. A chiusura il motore CONFRONTA la sessione
 * manuale con quella automatica sulla stessa finestra (combacio):
 * - combaciano (copertura >= 50%, soglia del verdetto RILEVATA della
 *   sonda) e tipo compatibile -> UNA sola sessione registrata con
 *   entrambi i riscontri, mai doppie sessioni sulla stessa finestra;
 * - divergono (inizio/fine o tipo diversi) -> la divergenza e' DICHIARATA
 *   nella sessione e vale il controllo di Nicola (finestra manuale);
 * - nessuna automatica sulla finestra -> sessione solo manuale,
 *   dichiarata NON rilevata dall'automatico (come il verdetto della sonda).
 * I controlli della sessione manuale sono gli stessi dell'automatica:
 * l'analisi sforzo si calcola con la stessa funzione del motore.
 */

enum class ManualSessionType { PESI, CARDIO, CAMMINATA }

data class ManualSession(
    val type: ManualSessionType,
    val startSec: Long,
    val endSec: Long,
) {
    val durationSec: Long get() = endSec - startSec
    val isValid: Boolean get() = endSec > startSec
}

enum class MatchVerdict { COMBACIA, DIVERGE_TIPO, DIVERGE_FINESTRA, NON_RILEVATA }

data class MergedSession(
    val type: ManualSessionType,
    val startSec: Long,
    val endSec: Long,
    /** MANUALE sempre presente; AUTOMATICA aggiunta solo se combacia. */
    val sources: Set<String>,
    val verdict: MatchVerdict,
    /** Copertura della finestra manuale da parte dell'automatica (0..1). */
    val coverage: Double,
    val divergenceNote: String?,
    val effort: EffortAnalysis,
    /**
     * Lotto 903 (E90/T6-34): valori veri della sessione automatica
     * COMBACIANTE (distanza e cadenza media rilevate alla fonte),
     * popolati solo nel ramo COMBACIA del merge; null altrimenti —
     * il riepilogo li mostra o dichiara la non-rilevazione, mai li inventa.
     */
    val autoDistanceMeters: Double? = null,
    val autoAvgCadencePerMin: Int? = null,
) {
    val durationSec: Long get() = endSec - startSec
}

/** Tipo automatico atteso per ogni tipo manuale (mappa dichiarata). */
fun expectedAutoTypes(manual: ManualSessionType): Set<DetectedSessionType> = when (manual) {
    ManualSessionType.PESI -> setOf(DetectedSessionType.SFORZO)
    ManualSessionType.CARDIO -> setOf(DetectedSessionType.CORSA, DetectedSessionType.BICICLETTA)
    ManualSessionType.CAMMINATA -> setOf(DetectedSessionType.CAMMINATA)
}

fun overlapSec(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Long =
    maxOf(0L, minOf(aEnd, bEnd) - maxOf(aStart, bStart))

/**
 * Confronto manuale/automatica e fusione in UNA sessione. Restituisce null
 * se la manuale non e' valida (fine <= inizio): rifiutata, mai corretta
 * in silenzio. La finestra registrata e' sempre quella manuale (vale il
 * controllo di Nicola); l'automatica non crea mai una seconda sessione.
 */
fun mergeManualWithAuto(
    manual: ManualSession,
    autoSessions: List<DetectedSession>,
    hrSamples: List<Pair<Long, Int>> = emptyList(),
    coverageThreshold: Double = 0.5,
    breathSamples: List<Pair<Long, Double>> = emptyList(),
    restingHrBaseBpm: Int? = null,
): MergedSession? {
    if (!manual.isValid) return null
    val effort = effortAnalysis(
        hrSamples.filter { it.first in manual.startSec..manual.endSec },
        breathSamples.filter { it.first in manual.startSec..manual.endSec },
        restingHrBaseBpm,
    )
    val overlapping = autoSessions
        .map { it to overlapSec(manual.startSec, manual.endSec, it.startSec, it.endSec) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }

    if (overlapping.isEmpty()) {
        return MergedSession(
            type = manual.type, startSec = manual.startSec, endSec = manual.endSec,
            sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA,
            coverage = 0.0,
            divergenceNote = "non rilevata dall'automatico sulla stessa finestra",
            effort = effort,
        )
    }
    val (best, overlap) = overlapping.first()
    val coverage = overlap.toDouble() / manual.durationSec.toDouble()
    val typeOk = best.type in expectedAutoTypes(manual.type)
    return when {
        coverage >= coverageThreshold && typeOk -> MergedSession(
            type = manual.type, startSec = manual.startSec, endSec = manual.endSec,
            sources = setOf("MANUALE", "AUTOMATICA"), verdict = MatchVerdict.COMBACIA,
            coverage = coverage, divergenceNote = null, effort = effort,
            autoDistanceMeters = best.distanceMeters,
            autoAvgCadencePerMin = best.avgCadencePerMin,
        )
        !typeOk -> MergedSession(
            type = manual.type, startSec = manual.startSec, endSec = manual.endSec,
            sources = setOf("MANUALE"), verdict = MatchVerdict.DIVERGE_TIPO,
            coverage = coverage,
            divergenceNote = "tipo diverso: manuale ${manual.type} contro automatica ${best.type}; vale il controllo di Nicola",
            effort = effort,
        )
        else -> MergedSession(
            type = manual.type, startSec = manual.startSec, endSec = manual.endSec,
            sources = setOf("MANUALE"), verdict = MatchVerdict.DIVERGE_FINESTRA,
            coverage = coverage,
            divergenceNote = "finestra diversa: copertura automatica sotto il 50%; vale il controllo di Nicola",
            effort = effort,
        )
    }
}
