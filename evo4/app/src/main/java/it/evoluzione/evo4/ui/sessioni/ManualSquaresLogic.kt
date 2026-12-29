package it.evoluzione.evo4.ui.sessioni

/**
 * Quadrati della SESSIONE MANUALE (lotto 494, pacchetto Allenamento+Home
 * dettato da Nicola il 2026-12-24 17:36, punto B):
 * - tre quadrati piu' grandi in riga, titolo «Sessione manuale» centrato
 *   sopra; in ogni quadrato un'icona e sotto la scritta: PESI (manubrio),
 *   CARDIO (tapis roulant), CAMMINATA (figura che cammina) — [iconKey]
 *   nomina l'icona Material piu' vicina disponibile in app
 *   (FitnessCenter / DirectionsRun / DirectionsWalk);
 * - primo tocco su un quadrato: chiede CONFERMA e avvia; tocco sullo
 *   stesso quadrato a sessione attiva: chiede CONFERMA e termina;
 *   tocco su un ALTRO quadrato mentre una sessione e' attiva: bloccato
 *   e dichiarato (prima si chiude quella in corso), mai sostituzione
 *   silenziosa;
 * - durante la sessione, SOTTO i quadrati si vedono i dati di
 *   registrazione in corso ([liveSessionLines]);
 * - a fine sessione un RIQUADRO DI RIEPILOGO ([summaryLines]) che chiude
 *   SOLO Nicola con un suo gesto: nessuna chiusura automatica.
 * Logica pura, verificabile su host; la schermata rende solo questa.
 */
data class ManualSquare(
    val type: ManualSessionType,
    /** Nome dell'icona Material usata nel quadrato. */
    val iconKey: String,
    val label: String,
)

fun manualSquares(): List<ManualSquare> = listOf(
    ManualSquare(ManualSessionType.PESI, "FitnessCenter", "PESI"),
    ManualSquare(ManualSessionType.CARDIO, "DirectionsRun", "CARDIO"),
    ManualSquare(ManualSessionType.CAMMINATA, "DirectionsWalk", "CAMMINATA"),
)

/** Esito del tocco su un quadrato: cosa la schermata deve chiedere/fare. */
enum class SquareTapAction { CONFIRM_START, CONFIRM_STOP, BLOCKED_OTHER_ACTIVE }

fun squareTapAction(state: ManualControlState, tapped: ManualSessionType): SquareTapAction = when {
    !state.isActive -> SquareTapAction.CONFIRM_START
    state.activeType == tapped -> SquareTapAction.CONFIRM_STOP
    else -> SquareTapAction.BLOCKED_OTHER_ACTIVE
}

/** Testo della conferma mostrata prima di avviare/terminare (un solo passaggio, poi l'azione parte). */
fun squareConfirmText(action: SquareTapAction, tapped: ManualSessionType, state: ManualControlState): String = when (action) {
    SquareTapAction.CONFIRM_START -> "Avviare la sessione $tapped?"
    SquareTapAction.CONFIRM_STOP -> "Terminare la sessione $tapped in corso?"
    SquareTapAction.BLOCKED_OTHER_ACTIVE -> "Sessione ${state.activeType} in corso: terminala prima di avviare $tapped"
}

/**
 * Lotto 903 (E90/T6-34): sede UNICA della formattazione oraria da
 * epoch-secondi nel pacchetto sessioni — HH:mm in Europe/Rome (DST
 * gestito da java.time), come la linea Oggi (OggiLineaLogic). Prima
 * del lotto due sedi formattavano l'epoca in UTC (modulo giorno): banner e
 * riepilogo mostravano un'ora indietro rispetto all'ora vera.
 */
internal fun hhmmRome(sec: Long): String {
    val local = java.time.Instant.ofEpochSecond(sec)
        .atZone(java.time.ZoneId.of("Europe/Rome"))
    return "%02d:%02d".format(local.hour, local.minute)
}

private fun durationText(sec: Long): String {
    val t = sec.coerceAtLeast(0)
    return "${t / 3600}h${((t % 3600) / 60).toString().padStart(2, '0')}"
}

/**
 * Dati di registrazione VISIBILI durante la sessione, sotto i quadrati:
 * tipo, ora di avvio, durata maturata finora. Vuoto = nessuna sessione.
 */
fun liveSessionLines(state: ManualControlState, nowSec: Long): List<String> {
    if (!state.isActive) return emptyList()
    val start = state.activeStartSec ?: return emptyList()
    return listOf(
        "In corso: ${state.activeType}",
        "Avviata alle ${hhmmRome(start)} · durata finora ${durationText(nowSec - start)}",
        // Lotto 822 (E75, segnalazione di Nicola 2026-12-28 08:04 sullo
        // stato cardio poco chiaro): COME fermarla, detto in facciata.
        "Tocca il quadrato ${state.activeType} per terminarla",
    )
}

/**
 * Lotto 903 (E90/T6-34): riga «Passi e velocità» del riepilogo finale,
 * promessa in sessione dalla forma della scheda n. 12 (lotto 896:
 * «a fine sessione, dai dati della fonte»). Solo CARDIO/CAMMINATA.
 * Mostra SOLO i valori veri della sessione automatica combaciante
 * (cadenza media e distanza rilevate; la velocità media è aritmetica
 * su quei valori e sulla durata manuale); senza rilevazione, la riga
 * dichiara onestamente che la fonte non li ha consegnati. Mai numeri
 * inventati.
 */
private fun passiVelocitaLine(m: MergedSession): String? {
    if (m.type == ManualSessionType.PESI) return null
    val parts = mutableListOf<String>()
    m.autoAvgCadencePerMin?.let { parts += "cadenza media $it passi/min" }
    m.autoDistanceMeters?.let { d ->
        parts += "distanza ${"%.2f".format(java.util.Locale.ITALIAN, d / 1000.0)} km"
        if (m.durationSec > 0) {
            val kmh = d / 1000.0 / (m.durationSec / 3600.0)
            parts += "velocità media ${"%.1f".format(java.util.Locale.ITALIAN, kmh)} km/h"
        }
    }
    return if (parts.isEmpty()) {
        "Passi e velocità: non rilevati in questa sessione — la fonte li consegna con la sincronizzazione"
    } else {
        "Passi e velocità: " + parts.joinToString(" · ")
    }
}

/**
 * Righe del RIQUADRO DI RIEPILOGO di fine sessione: solo cio' che la
 * sessione ha registrato davvero (durata, finestra, combacio con
 * l'automatica, analisi sforzo se ci sono campioni battito); cio' che
 * non e' stato registrato e' dichiarato, mai inventato (niente kcal
 * stimate: il motore sessioni non le calcola).
 */
fun summaryLines(m: MergedSession): List<String> {
    val lines = mutableListOf<String>()
    lines += "Sessione ${m.type} · durata ${durationText(m.durationSec)}"
    lines += "Dalle ${hhmmRome(m.startSec)} alle ${hhmmRome(m.endSec)}"
    passiVelocitaLine(m)?.let { lines += it }
    lines += verdictText(m)
    val e = m.effort
    if (e.samples > 0) {
        lines += "Battito: ${e.samples} campioni · media ${e.avgHr ?: "N/D"} bpm · max ${e.maxHr ?: "N/D"} bpm"
        lines += "Carico sforzo (Edwards): ${"%.1f".format(java.util.Locale.ITALIAN, e.edwardsLoad)}"
        e.avgBreathPerMin?.let { lines += "Respiro medio: ${"%.1f".format(java.util.Locale.ITALIAN, it)} /min" }
    } else {
        lines += "Battito non registrato in questa sessione (nessun campione nella finestra)"
    }
    return lines
}
