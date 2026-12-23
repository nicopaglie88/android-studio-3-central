package it.evoluzione.evo4.ui.sessioni

/**
 * Motore di rilevazione automatica delle sessioni — PORTING della logica
 * PROVATA sul campo dall'app sonda «Analisi Fitbit» (specifica viva
 * ~/workspace/fitbit-probes/PROMPT-ANALISI-FITBIT.md, motore v2.14/2.18).
 * Logica pura, verificabile su host. Regole portate, nessuna inventata:
 * - segnale MOVIMENTO: Activity Recognition (WALKING/ON_FOOT/RUNNING/
 *   BICICLETTA) oppure cadenza telefono >= 45 passi/min;
 * - segnale BATTITO (v2.14): media HR degli ultimi 3 min >= soglia
 *   (default 100 bpm) con >= 6 campioni su >= 2 min -> sessione SFORZO
 *   se nessun segnale di movimento (la sala pesi col telefono fermo:
 *   il solo movimento NON l'ha rilevata, prova sul campo 2026-12-23);
 * - candidato -> sessione dopo 5 min di segnale continuo (buchi <= 90 s
 *   tollerati), apertura retroattiva all'inizio del candidato;
 * - chiusura dopo 3 min senza segnali;
 * - candidati morti registrati (inizio, durata, segnali, motivo): servono
 *   a riconoscere i falsi negativi (v2.18);
 * - a chiusura, analisi sforzo: zone HR (minuti <100, 100-119, 120-139,
 *   >=140) e carico stile Edwards (bande assolute pesate 1-5, intervalli
 *   tra campioni cappati a 30 s);
 * - lettura di congruenza dagli indizi (v2.18): etichetta onesta, la
 *   parola finale resta a Nicola.
 * Il motore NON legge sensori: consuma tick gia' campionati dal servizio
 * (cablaggio Android nel lotto successivo, dichiarato in work-state).
 */

enum class MovementKind { WALKING, ON_FOOT, RUNNING, BICYCLE }

enum class DetectedSessionType { CAMMINATA, CORSA, BICICLETTA, SFORZO }

/** Un campione del flusso di monitoraggio: istante + segnali osservati. */
data class DetectionTick(
    val atSec: Long,
    val movement: MovementKind? = null,
    val cadencePerMin: Int? = null,
    val hrBpm: Int? = null,
    /** Respiro (atti/min) da Health Connect, se il tick lo porta (passo 408). */
    val breathPerMin: Double? = null,
)

data class SessionThresholds(
    val confirmAfterSec: Long = 300,
    val gapToleranceSec: Long = 90,
    val closeAfterSilenceSec: Long = 180,
    val cadenceSignalPerMin: Int = 45,
    val hrThresholdBpm: Int = 100,
    val hrWindowSec: Long = 180,
    val hrMinSamples: Int = 6,
    val hrMinSpanSec: Long = 120,
)

data class EffortAnalysis(
    val samples: Int,
    val avgHr: Int?,
    val maxHr: Int?,
    /** Minuti nelle zone <100, 100-119, 120-139, >=140. */
    val zoneMinutes: List<Double>,
    /** Carico Edwards: somma minuti in banda x peso (bande 1-5). */
    val edwardsLoad: Double,
    /** Respiro medio nella finestra (atti/min); null = nessun campione valido (passo 408). */
    val avgBreathPerMin: Double? = null,
    /** FC a riposo di base dichiarata dal chiamante; null = non nota (passo 408). */
    val restingHrBaseBpm: Int? = null,
)

enum class Congruence { CONGRUENTE, CONGRUENTE_PESI, PIU_CARDIO_CHE_PESI, POSSIBILE_FALSO_POSITIVO, DA_VALUTARE }

data class DetectedSession(
    val type: DetectedSessionType,
    val startSec: Long,
    val endSec: Long,
    /** Sorgenti di segnale viste: MOVIMENTO / BATTITO (+ tipo movimento). */
    val signals: Set<String>,
    val avgCadencePerMin: Int?,
    val distanceMeters: Double?,
    val effort: EffortAnalysis,
    val congruence: Congruence,
    val congruenceNote: String,
) {
    val durationSec: Long get() = endSec - startSec
}

data class DiscardedCandidate(
    val startSec: Long,
    val reachedSec: Long,
    val signals: Set<String>,
    val reason: String,
) {
    val durationSec: Long get() = reachedSec - startSec
}

data class DetectionResult(
    val sessions: List<DetectedSession>,
    val discarded: List<DiscardedCandidate>,
)

/** Media HR sulla finestra: vera solo con abbastanza campioni e arco. */
fun hrElevated(samples: List<Pair<Long, Int>>, nowSec: Long, th: SessionThresholds): Boolean {
    val win = samples.filter { it.first in (nowSec - th.hrWindowSec)..nowSec }
    if (win.size < th.hrMinSamples) return false
    val span = win.maxOf { it.first } - win.minOf { it.first }
    if (span < th.hrMinSpanSec) return false
    return win.sumOf { it.second }.toDouble() / win.size >= th.hrThresholdBpm
}

/** Minimo campioni respiro e arco per dichiarare un respiro medio (passo 408). */
const val BREATH_MIN_SAMPLES: Int = 3
const val BREATH_MIN_SPAN_SEC: Long = 60L

/**
 * Analisi sforzo dai campioni HR nella finestra (intervalli cappati 30 s).
 * Passo 408 (porting sonda v2.14): respiro medio SOLO da campioni reali
 * nella finestra (>= [BREATH_MIN_SAMPLES] campioni su >= [BREATH_MIN_SPAN_SEC] s),
 * altrimenti null = dichiarato n.d. dal testo, mai stimato; la FC a riposo
 * di base e' quella dichiarata dal chiamante, mai calcolata qui.
 */
fun effortAnalysis(
    samples: List<Pair<Long, Int>>,
    breathSamples: List<Pair<Long, Double>> = emptyList(),
    restingHrBaseBpm: Int? = null,
): EffortAnalysis {
    val breathAvg = if (breathSamples.size >= BREATH_MIN_SAMPLES &&
        breathSamples.maxOf { it.first } - breathSamples.minOf { it.first } >= BREATH_MIN_SPAN_SEC
    ) breathSamples.sumOf { it.second } / breathSamples.size else null
    if (samples.isEmpty()) return EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0, breathAvg, restingHrBaseBpm)
    val sorted = samples.sortedBy { it.first }
    val zones = DoubleArray(4)
    var load = 0.0
    for (i in sorted.indices) {
        val next = if (i + 1 < sorted.size) sorted[i + 1].first else sorted[i].first
        val dtSec = minOf(next - sorted[i].first, 30L).coerceAtLeast(0L)
        val minutes = dtSec / 60.0
        val bpm = sorted[i].second
        val zone = when {
            bpm < 100 -> 0
            bpm < 120 -> 1
            bpm < 140 -> 2
            else -> 3
        }
        zones[zone] += minutes
        val bandWeight = when {
            bpm < 100 -> 1
            bpm < 120 -> 2
            bpm < 140 -> 3
            bpm < 160 -> 4
            else -> 5
        }
        load += minutes * bandWeight
    }
    return EffortAnalysis(
        samples = sorted.size,
        avgHr = sorted.sumOf { it.second } / sorted.size,
        maxHr = sorted.maxOf { it.second },
        zoneMinutes = zones.toList(),
        edwardsLoad = load,
        avgBreathPerMin = breathAvg,
        restingHrBaseBpm = restingHrBaseBpm,
    )
}

/** Testo onesto dell'analisi sforzo per la vista Rilevamenti (passo 408). */
fun effortSummaryText(e: EffortAnalysis): String {
    if (e.samples == 0 || e.avgHr == null) return "sforzo n.d. (nessun campione HR nella finestra)"
    val it_loc = java.util.Locale.ITALY
    val zones = e.zoneMinutes.joinToString("/") { "%.0f".format(it_loc, it) }
    val breath = e.avgBreathPerMin?.let { "respiro medio %.1f/min".format(it_loc, it) }
        ?: "respiro n.d. (nessun campione nella finestra)"
    val base = e.restingHrBaseBpm?.let { " · FC riposo base $it bpm" } ?: ""
    return "sforzo: FC media ${e.avgHr}, max ${e.maxHr} · carico %.0f · zone $zones min · $breath$base".format(it_loc, e.edwardsLoad)
}

/** Lettura di congruenza dagli indizi (regole v2.18), mai un verdetto. */
fun congruenceOf(type: DetectedSessionType, avgCadence: Int?, distanceMeters: Double?, avgHr: Int?): Pair<Congruence, String> {
    val cad = avgCadence ?: -1
    return when (type) {
        DetectedSessionType.CAMMINATA -> when {
            cad in 70..140 && (distanceMeters == null || distanceMeters >= 150.0) ->
                Congruence.CONGRUENTE to "cadenza in fascia camminata e percorso coerente"
            cad in 0..49 ->
                Congruence.POSSIBILE_FALSO_POSITIVO to "cadenza sotto 50 passi/min: possibile falso positivo"
            else -> Congruence.DA_VALUTARE to "indizi non conclusivi per la camminata"
        }
        DetectedSessionType.SFORZO -> when {
            (avgHr ?: 0) >= 100 && cad in 0..49 ->
                Congruence.CONGRUENTE_PESI to "battito alto e telefono quasi fermo: congruente con sala pesi"
            (avgHr ?: 0) >= 100 ->
                Congruence.PIU_CARDIO_CHE_PESI to "battito alto con passi: piu' cardio che pesi"
            else -> Congruence.DA_VALUTARE to "indizi non conclusivi per lo sforzo"
        }
        DetectedSessionType.CORSA -> when {
            cad >= 140 -> Congruence.CONGRUENTE to "cadenza in fascia corsa"
            else -> Congruence.DA_VALUTARE to "indizi non conclusivi per la corsa"
        }
        DetectedSessionType.BICICLETTA -> when {
            (distanceMeters ?: 0.0) >= 150.0 -> Congruence.CONGRUENTE to "percorso coerente con la bicicletta"
            else -> Congruence.DA_VALUTARE to "indizi non conclusivi per la bicicletta"
        }
    }
}

fun runDetection(
    ticks: List<DetectionTick>,
    th: SessionThresholds = SessionThresholds(),
    distanceMeters: Double? = null,
    restingHrBaseBpm: Int? = null,
): DetectionResult {
    val ordered = ticks.sortedBy { it.atSec }
    val hrSamples = mutableListOf<Pair<Long, Int>>()
    val breathSamples = mutableListOf<Pair<Long, Double>>()
    val sessions = mutableListOf<DetectedSession>()
    val discarded = mutableListOf<DiscardedCandidate>()

    var candStart: Long? = null
    var candSignals = mutableSetOf<String>()
    var candCadences = mutableListOf<Int>()
    var lastSignalSec: Long = Long.MIN_VALUE
    var confirmed = false

    fun closeCandidate(reason: String, endSec: Long) {
        val start = candStart ?: return
        if (confirmed) {
            val winSamples = hrSamples.filter { it.first in start..endSec }
            val effort = effortAnalysis(
                winSamples,
                breathSamples.filter { it.first in start..endSec },
                restingHrBaseBpm,
            )
            val type = when {
                "BICICLETTA" in candSignals -> DetectedSessionType.BICICLETTA
                "CORSA" in candSignals -> DetectedSessionType.CORSA
                "MOVIMENTO" in candSignals -> DetectedSessionType.CAMMINATA
                else -> DetectedSessionType.SFORZO
            }
            val avgCad = if (candCadences.isEmpty()) null else candCadences.sum() / candCadences.size
            val (cong, note) = congruenceOf(type, avgCad, distanceMeters, effort.avgHr)
            sessions += DetectedSession(type, start, endSec, candSignals.toSet(), avgCad, distanceMeters, effort, cong, note)
        } else {
            discarded += DiscardedCandidate(start, endSec, candSignals.toSet(), reason)
        }
        candStart = null
        candSignals = mutableSetOf()
        candCadences = mutableListOf()
        confirmed = false
    }

    for (tick in ordered) {
        if (tick.hrBpm != null) hrSamples += tick.atSec to tick.hrBpm
        if (tick.breathPerMin != null) breathSamples += tick.atSec to tick.breathPerMin
        val movementSignal = tick.movement != null || (tick.cadencePerMin ?: 0) >= th.cadenceSignalPerMin
        val hrSignal = tick.hrBpm != null && hrElevated(hrSamples, tick.atSec, th)
        val anySignal = movementSignal || hrSignal

        if (candStart != null && !anySignal) {
            val silence = tick.atSec - lastSignalSec
            if (confirmed && silence > th.closeAfterSilenceSec) {
                closeCandidate("chiusura", lastSignalSec)
            } else if (!confirmed && silence > th.gapToleranceSec) {
                closeCandidate("segnale cessato prima della conferma (5 min)", lastSignalSec)
            }
        }
        if (!anySignal) continue

        if (candStart == null) {
            candStart = tick.atSec
            candSignals = mutableSetOf()
            candCadences = mutableListOf()
            confirmed = false
        }
        lastSignalSec = tick.atSec
        if (movementSignal) {
            candSignals += "MOVIMENTO"
            when (tick.movement) {
                MovementKind.BICYCLE -> candSignals += "BICICLETTA"
                MovementKind.RUNNING -> candSignals += "CORSA"
                else -> {}
            }
            if ((tick.cadencePerMin ?: 0) >= 160) candSignals += "CORSA"
        }
        if (hrSignal) candSignals += "BATTITO"
        if (tick.cadencePerMin != null) candCadences += tick.cadencePerMin
        if (!confirmed && tick.atSec - candStart!! >= th.confirmAfterSec) confirmed = true
    }
    if (candStart != null) {
        if (confirmed) closeCandidate("chiusura", lastSignalSec)
        else closeCandidate("fine dei dati prima della conferma (5 min)", lastSignalSec)
    }
    return DetectionResult(sessions, discarded)
}
