package it.evoluzione.evo4.ui.sessioni

/**
 * Orchestrazione del monitoraggio sessioni — PORTING della struttura
 * del MonitorService PROVATO dalla sonda «Analisi Fitbit» (spec. viva
 * §4): il servizio campiona i sensori del telefono e il battito BLE e
 * alimenta il motore di rilevazione (SessionDetectionLogic, passo
 * 355). Qui vive SOLO la logica pura, verificabile su host:
 * - CADENZA dal contapassi del telefono: passi nella finestra mobile
 *   di 120 s (la sonda: «cadenza su 2 min») convertiti in passi/min;
 *   un reset del contatore (riavvio telefono) azzera la base, mai
 *   valori negativi;
 * - TICK: a ogni campione si costruisce il DetectionTick del motore
 *   (movimento AR dichiarato, cadenza calcolata, HR BLE se presente);
 * - STATO DEL MONITORAGGIO dichiarato onesto: attivo solo se avviato
 *   esplicitamente; i tick si accumulano in un registro limitato
 *   (ultimi 2.880 = 24 h a 30 s) e si persistono in modo tollerante
 *   (righe «atSec|movimento|cadenza|hr|respiro» dal passo 409, righe
 *   legacy a 4 campi ancora leggibili; corrotte conteggiate);
 * - a ogni nuovo tick il motore ricalcola sessioni e candidati
 *   scartati sull'intero registro: la vista Rilevamenti (passo 356)
 *   legge da qui, mai da stati inventati.
 * Il campionamento Android reale (sensore contapassi + client BLE)
 * vive in SessionMonitorController; l'Activity Recognition di
 * Google Play NON e' collegata (nessuna dipendenza aggiunta): il
 * movimento arriva dalla cadenza, canale provato dalla sonda.
 */

data class MonitorState(
    val running: Boolean = false,
    val startedAtSec: Long? = null,
    val ticks: List<DetectionTick> = emptyList(),
    val rejectedPersistedRows: Int = 0,
    /** Passo 411: base FC a riposo reale (RestingHrBaseLogic) per l'analisi sforzo; null = non calcolabile dichiarata. */
    val restingHrBaseBpm: Int? = null,
) {
    val result: DetectionResult get() = runDetection(ticks, restingHrBaseBpm = restingHrBaseBpm)
}

object SessionMonitorLogic {
    const val CADENCE_WINDOW_SEC: Long = 120
    const val MAX_TICKS: Int = 2880

    /** Cadenza (passi/min) dai campioni (istante, passi cumulativi) nella finestra. */
    fun cadencePerMin(stepSamples: List<Pair<Long, Long>>, nowSec: Long): Int? {
        val win = stepSamples.filter { it.first in (nowSec - CADENCE_WINDOW_SEC)..nowSec }.sortedBy { it.first }
        if (win.size < 2) return null
        val spanSec = win.last().first - win.first().first
        if (spanSec < 30) return null
        val steps = win.last().second - win.first().second
        if (steps < 0) return null // contatore resettato: nessun valore inventato
        return (steps * 60 / spanSec).toInt()
    }

    fun start(state: MonitorState, atSec: Long): MonitorState =
        if (state.running) state else state.copy(running = true, startedAtSec = atSec)

    fun stop(state: MonitorState): MonitorState = state.copy(running = false)

    /** Aggiunge un tick solo se il monitoraggio e' attivo; registro limitato agli ultimi MAX_TICKS. */
    fun onTick(state: MonitorState, tick: DetectionTick): MonitorState {
        if (!state.running) return state
        val kept = (state.ticks + tick).sortedBy { it.atSec }
        return state.copy(ticks = if (kept.size > MAX_TICKS) kept.takeLast(MAX_TICKS) else kept)
    }

    /** Tick costruito dai campioni grezzi correnti (cadenza gia' calcolata; respiro solo se un campione reale lo porta, passo 409). */
    fun buildTick(atSec: Long, movement: MovementKind?, cadencePerMin: Int?, hrBpm: Int?, breathPerMin: Double? = null): DetectionTick =
        DetectionTick(atSec = atSec, movement = movement, cadencePerMin = cadencePerMin, hrBpm = hrBpm, breathPerMin = breathPerMin)

    // ---- Persistenza tollerante del registro tick ----
    // Formato passo 409: «atSec|movimento|cadenza|hr|respiro» (respiro
    // con punto decimale, mai virgola: indipendente dalla lingua).
    // Le righe legacy a 4 campi (prima del passo 409) restano leggibili:
    // respiro assente = null dichiarato, mai inventato. Un 5° campo
    // presente ma illeggibile scarta la riga, come gli altri campi.

    fun serializeTicks(ticks: List<DetectionTick>): String = ticks.joinToString("\n") { t ->
        "${t.atSec}|${t.movement?.name ?: ""}|${t.cadencePerMin ?: ""}|${t.hrBpm ?: ""}|${t.breathPerMin ?: ""}"
    }

    fun parseTicks(text: String): Pair<List<DetectionTick>, Int> {
        if (text.isBlank()) return emptyList<DetectionTick>() to 0
        val out = mutableListOf<DetectionTick>()
        var rejected = 0
        for (line in text.split("\n")) {
            if (line.isBlank()) continue
            val p = line.split("|")
            val at = p.getOrNull(0)?.toLongOrNull()
            if ((p.size != 4 && p.size != 5) || at == null) { rejected++; continue }
            val mv = p[1].takeIf { it.isNotEmpty() }?.let { runCatching { MovementKind.valueOf(it) }.getOrNull() }
            if (p[1].isNotEmpty() && mv == null) { rejected++; continue }
            val cad = p[2].takeIf { it.isNotEmpty() }?.toIntOrNull()
            if (p[2].isNotEmpty() && cad == null) { rejected++; continue }
            val hr = p[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
            if (p[3].isNotEmpty() && hr == null) { rejected++; continue }
            val breathRaw = p.getOrNull(4) ?: ""
            val breath = breathRaw.takeIf { it.isNotEmpty() }?.toDoubleOrNull()
            if (breathRaw.isNotEmpty() && breath == null) { rejected++; continue }
            out += DetectionTick(at, mv, cad, hr, breath)
        }
        return out to rejected
    }

    /** Campioni HR (istante, bpm) del registro nella finestra [fromSec, toSec]: alimentano l'analisi sforzo alla chiusura manuale (passo 358). */
    fun hrSamplesIn(ticks: List<DetectionTick>, fromSec: Long, toSec: Long): List<Pair<Long, Int>> =
        ticks.filter { it.atSec in fromSec..toSec }.mapNotNull { t -> t.hrBpm?.let { t.atSec to it } }

    /** Campioni respiro (istante, atti/min) del registro nella finestra [fromSec, toSec]: alimentano l'analisi sforzo (passi 408/409). */
    fun breathSamplesIn(ticks: List<DetectionTick>, fromSec: Long, toSec: Long): List<Pair<Long, Double>> =
        ticks.filter { it.atSec in fromSec..toSec }.mapNotNull { t -> t.breathPerMin?.let { t.atSec to it } }

    /** Testo di stato onesto per la vista: mai «attivo» senza avvio esplicito. */
    fun statusText(state: MonitorState): String = when {
        !state.running -> "Monitoraggio non attivo: le sessioni automatiche non vengono rilevate"
        state.ticks.isEmpty() -> "Monitoraggio attivo: in attesa dei primi campioni"
        else -> "Monitoraggio attivo: ${state.ticks.size} campioni, " +
            "${state.result.sessions.size} sessioni rilevate, ${state.result.discarded.size} candidati scartati"
    }
}
