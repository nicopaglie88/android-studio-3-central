package it.evoluzione.evo4.ui.seduta

import it.evoluzione.evo4.ui.home.fmtDecIT
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lotto 830 (E78) — calorie PRESUNTE e sforzo per seduta, metodo della
 * chat 5 del 2026-12-28 (vincolante, SPEC in
 * ~/workspace/analisi-dati-evidenze/METODO-CALORIE-SFORZO-SEDUTA-20261228.md):
 * - CARDIO: Keytel et al. 2005 minuto-per-minuto; sotto 90 bpm quota
 *   basale (logica FLEX); copertura FC <50% = niente Keytel, ripiego
 *   dichiarato «stima Fitbit». Sforzo: TRIMP di Banister (AU, mai kcal).
 * - PESI: MAI da FC. MET Compendium 2024 (default 02054 = 3,5;
 *   02052 = 5,0 se dominanti squat/stacco >=50% del volume;
 *   02055 = 5,8 se circuito/superserie o densita >= 250 kg/min —
 *   soglie dichiarate qui, convenzione della linea). Sforzo: volume e
 *   densita; sRPE di Foster solo se un RPE e' stato davvero inserito.
 * - Etichette: sempre «presunte ±30%» o «stima Fitbit»; mai
 *   «bruciate/misurate»; EPOC mai sommato; TRIMP mai sui Pesi.
 * - Le presunte EVO sono ANALISI di dettaglio: non entrano nel Bilancio
 *   giornaliero (che somma le kcal Fitbit) senza decisione di Nicola.
 */

fun fcMaxTanaka(ageYears: Int): Double = 208.0 - 0.7 * ageYears

data class CardioEnergiaResult(
    val kcal: Double,
    /** Minuti con FC reale / durata totale (0..1). */
    val copertura: Double,
    /** "Keytel" oppure "Fitbit" (ripiego dichiarato). */
    val metodo: String,
    val minutiStimati: Int,
    val testo: String,
)

/** Parametri di [cardioKeytel] in un solo oggetto (lotto 832: firma sotto soglia detekt). */
data class CardioKeytelInput(
    val minuteHr: List<Double?>,
    val weightKg: Double,
    val ageYears: Int,
    val male: Boolean,
    val bmrKcal: Double,
    val fitbitKcal: Double?,
    val fcMaxMisurata: Double? = null,
)

fun cardioKeytel(input: CardioKeytelInput): CardioEnergiaResult? {
    val minuteHr = input.minuteHr
    val weightKg = input.weightKg
    val ageYears = input.ageYears
    val male = input.male
    val bmrKcal = input.bmrKcal
    val fitbitKcal = input.fitbitKcal
    if (minuteHr.isEmpty() || weightKg <= 0 || bmrKcal <= 0) return null
    val fcMax = input.fcMaxMisurata ?: fcMaxTanaka(ageYears)
    val valid = minuteHr.map { hr ->
        hr?.takeIf { it in 40.0..(fcMax + 10.0) }
    }
    val realCount = valid.count { it != null }
    if (realCount == 0) return fitbitFallback(fitbitKcal, 0.0)
    val copertura = realCount.toDouble() / minuteHr.size
    if (copertura < 0.5) return fitbitFallback(fitbitKcal, copertura)
    val meanValid = valid.filterNotNull().average()
    // Riempimento buchi: gap <=3 min tra vicini validi = interpolazione
    // lineare; gap piu' lunghi (o bordi) = FC media dei minuti validi.
    val filled = DoubleArray(minuteHr.size)
    var stimati = 0
    for (i in valid.indices) {
        val v = valid[i]
        if (v != null) { filled[i] = v; continue }
        stimati++
        var prev = i - 1; while (prev >= 0 && valid[prev] == null) prev--
        var next = i + 1; while (next < valid.size && valid[next] == null) next++
        filled[i] = if (prev >= 0 && next < valid.size && (next - prev - 1) <= 3) {
            val a = valid[prev]!!; val b = valid[next]!!
            a + (b - a) * (i - prev).toDouble() / (next - prev).toDouble()
        } else meanValid
    }
    val basaleMin = bmrKcal / 1440.0
    var kcal = 0.0
    for (hr in filled) {
        val ee = if (hr >= 90.0) {
            val kj = if (male) {
                -55.0969 + 0.6309 * hr + 0.1988 * weightKg + 0.2017 * ageYears
            } else {
                -20.4022 + 0.4472 * hr - 0.1263 * weightKg + 0.0740 * ageYears
            }
            kj / 4.184
        } else basaleMin
        kcal += max(ee, basaleMin)
    }
    val parziale = if (copertura < 0.7) " · copertura FC parziale" else ""
    return CardioEnergiaResult(
        kcal = kcal, copertura = copertura, metodo = "Keytel", minutiStimati = stimati,
        testo = "Calorie presunte (Keytel): ~${kcal.roundToInt()} kcal · presunte ±30%$parziale",
    )
}

private fun fitbitFallback(fitbitKcal: Double?, copertura: Double): CardioEnergiaResult? {
    val kcal = fitbitKcal ?: return null
    return CardioEnergiaResult(
        kcal = kcal, copertura = copertura, metodo = "Fitbit", minutiStimati = 0,
        testo = "Calorie: ~${kcal.roundToInt()} kcal · stima Fitbit (copertura FC insufficiente)",
    )
}

/**
 * TRIMP di Banister: unita arbitrarie AU, mai convertito in kcal.
 * Coefficienti sesso-specifici (lotto 857): uomini 0,64·e^(1,92·d),
 * donne 0,86·e^(1,67·d); prima la funzione era solo «uomini» senza
 * parametro e senza chiamanti.
 */
fun cardioTrimp(
    minuteHr: List<Double>,
    restingHr: Double,
    fcMaxMisurata: Double?,
    ageYears: Int,
    male: Boolean = true,
): Double {
    val fcMax = fcMaxMisurata ?: fcMaxTanaka(ageYears)
    val range = fcMax - restingHr
    if (range <= 0) return 0.0
    val (k, b) = if (male) 0.64 to 1.92 else 0.86 to 1.67
    return minuteHr.sumOf { hr ->
        val d = ((hr - restingHr) / range).coerceIn(0.0, 1.0)
        d * k * exp(b * d)
    }
}

data class PesiMetResult(
    val kcal: Double,
    val met: Double,
    val codice: String,
    val testo: String,
)

/** Parametri di [pesiMet] in un solo oggetto (lotto 832: firma sotto soglia detekt). */
data class PesiMetInput(
    val durationMin: Double,
    val weightKg: Double,
    val volumeKg: Double?,
    val exerciseNames: List<String>,
    val circuit: Boolean,
    val volumePerEsercizio: Map<String, Double>? = null,
)

fun pesiMet(input: PesiMetInput): PesiMetResult {
    val durationMin = input.durationMin
    val weightKg = input.weightKg
    val volumeKg = input.volumeKg
    val circuit = input.circuit
    val volumePerEsercizio = input.volumePerEsercizio
    val density = if (volumeKg != null && durationMin > 0) volumeKg / durationMin else 0.0
    val heavyShare = if (volumePerEsercizio != null && volumeKg != null && volumeKg > 0) {
        volumePerEsercizio.filterKeys { name ->
            val n = name.lowercase()
            n.contains("squat") || n.contains("stacco") || n.contains("deadlift")
        }.values.sum() / volumeKg
    } else 0.0
    val (codice, met) = when {
        circuit || density >= 250.0 -> "02055" to 5.8
        heavyShare >= 0.5 -> "02052" to 5.0
        else -> "02054" to 3.5
    }
    val kcal = met * 3.5 * weightKg / 200.0 * durationMin
    val nota = if (volumeKg == null || volumeKg <= 0.0) " · scheda senza carichi: stima ridotta" else ""
    return PesiMetResult(
        kcal = kcal, met = met, codice = codice,
        // Lotto 966 (E110, ricollaudo 1167 oss. 4b): il codice
        // Compendium (02054 ecc.) e' un DATO interno (campo codice),
        // mai un'etichetta: il testo utente mostra solo «MET · valore».
        testo = "Calorie presunte (MET · ${fmtDecIT(met, 1)}): " +
            "~${kcal.roundToInt()} kcal · presunte ±30%$nota",
    )
}

/**
 * Lotto 845 (E78 residuo — PERSISTENZA): alla chiusura della seduta
 * Pesi calcola il risultato presunte MET e lo SALVA sulla seduta
 * (metodo chat 5: «calcolo alla chiusura/prima sync e risultato
 * salvato per seduta» — il peso corporeo di domani non deve cambiare
 * il risultato di ieri). Condizioni, tutte necessarie: seduta
 * COMPLETED, risultato non ancora salvato, durata vera e peso > 0.
 * In ogni altro caso la seduta torna invariata. Stessi input di
 * `sessionAnalysisLines` (lotto 831): un solo metodo di calcolo.
 */
fun presuntePesiAtClosure(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
    bodyWeightKg: Double?,
): it.evoluzione.evo4.data.model.WorkoutSessionRecord {
    if (session.status != it.evoluzione.evo4.data.model.SessionStatus.COMPLETED) return session
    if (session.presunteKcal != null || session.presunteTesto != null) return session
    val durationMin = sessionDurationMinutes(session) ?: return session
    val weightKg = bodyWeightKg ?: return session
    if (durationMin <= 0 || weightKg <= 0) return session
    val result = pesiMet(
        PesiMetInput(
            durationMin, weightKg, session.totalVolumeKg,
            session.exercises.map { it.exerciseName }, circuit = false,
            volumePerEsercizio = session.exercises.associate { it.exerciseName to it.volumeKg },
        ),
    )
    return session.copy(presunteKcal = result.kcal, presunteTesto = result.testo)
}

/**
 * Lotto 889 (scheda n. 9, decisione della principale 2026-12-29 07:31
 * sullo storico): il testo derivato delle sedute Pesi gia' chiuse si
 * RICALCOLA dai set salvati con la regola corrente (il volume
 * singolo-manubrio x2 puo' spostare la classe di densita' e quindi il
 * MET). Deterministico dai set: i set restano intatti, cambia solo il
 * derivato. Guardie di presuntePesiAtClosure (COMPLETED, durata vera,
 * peso > 0); in ogni altro caso la seduta torna invariata col testo
 * salvato. Il peso corporeo e' quello disponibile al ricalcolo
 * (caveat dichiarato in scheda n. 9, come per il Diario).
 */
fun presuntePesiRicalcolate(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
    bodyWeightKg: Double?,
): it.evoluzione.evo4.data.model.WorkoutSessionRecord {
    if (session.status != it.evoluzione.evo4.data.model.SessionStatus.COMPLETED) return session
    if (session.presunteTesto == null) return session
    val durationMin = sessionDurationMinutes(session) ?: return session
    val weightKg = bodyWeightKg ?: return session
    if (durationMin <= 0 || weightKg <= 0) return session
    val result = pesiMet(
        PesiMetInput(
            durationMin, weightKg, session.totalVolumeKg,
            session.exercises.map { it.exerciseName }, circuit = false,
            volumePerEsercizio = session.exercises.associate { it.exerciseName to it.volumeKg },
        ),
    )
    return session.copy(presunteKcal = result.kcal, presunteTesto = result.testo)
}

/**
 * MET salvato nel testo presunte Pesi; null se assente.
 * Formati riconosciuti, in ordine: testi storici col codice
 * Compendium («MET 02054» ecc., salvati prima del lotto 966) e
 * formato corrente senza codice («MET · 3,5», lotto 966/E110: il
 * valore numerico dichiarato in etichetta). Retrocompatibile: le
 * sedute gia' chiuse col codice si leggono come prima.
 */
private fun storedMetValue(presunteTesto: String): Double? = when {
    presunteTesto.contains("02055") -> 5.8
    presunteTesto.contains("02052") -> 5.0
    presunteTesto.contains("02054") -> 3.5
    else -> Regex("""MET · ([0-9]+[.,][0-9]+)""").find(presunteTesto)
        ?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
}

/**
 * Lotto 925 (A6/T6-37, dossier unico — FORNITORE UNICO delle presunte
 * di seduta): hub Allenamento, Dashboard e dettaglio mostravano DUE
 * istantanee diverse (salvato alla chiusura contro ricalcolo col peso
 * corrente del lotto 889: 391 contro 385 kcal sulla stessa seduta).
 * Qui l'unica sede di lettura: il valore è ancorato all'istantanea di
 * CHIUSURA (principio lotto 845). Il ricalcolo 889 con la regola
 * corrente dai set (classe di densità/MET) resta, ma il peso è quello
 * DI CHIUSURA, ricavato invertendo la formula MET dal valore salvato
 * (presunteKcal è il Double non arrotondato): classe invariata →
 * valore salvato; classe cambiata → ricalcolo a peso di chiusura.
 * Testo non-MET (Cardio Keytel/Fitbit, già congelato alla chiusura):
 * restituito invariato. Nessun risultato salvato: null.
 */
fun presunteUnicaSessione(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
): it.evoluzione.evo4.data.model.WorkoutSessionRecord? {
    val testo = session.presunteTesto?.takeIf { it.isNotBlank() } ?: return null
    if (!testo.startsWith("Calorie presunte (MET")) return session
    val kcal = session.presunteKcal ?: return session
    val durationMin = sessionDurationMinutes(session) ?: return session
    val met = storedMetValue(testo) ?: return session
    if (kcal <= 0 || durationMin <= 0) return session
    val closureWeightKg = kcal * 200.0 / (met * 3.5 * durationMin)
    if (closureWeightKg <= 0) return session
    return presuntePesiRicalcolate(session, closureWeightKg)
}

/** Testo presunte UNICO della seduta (lotto 925): stessa riga su ogni superficie. */
fun presunteUnicaTesto(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
): String? = presunteUnicaSessione(session)?.presunteTesto

/** Kcal presunte UNICHE della seduta (lotto 925): stesso numero su ogni superficie. */
fun presunteUnicaKcal(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
): Double? = presunteUnicaSessione(session)?.presunteKcal

/**
 * Lotto 852 (E78 residuo — presunte CARDIO alla chiusura): con la
 * serie FC per-minuto del canale BLE in app (lotto 851,
 * BleHrMinuteSeries) il risultato Keytel viene calcolato e SALVATO
 * sulla seduta, come per i Pesi (lotto 845). Guardie oneste: solo
 * seduta COMPLETED, mai se un risultato è già salvato (congelato),
 * serie FC non vuota (una seduta senza serie — es. Pesi — non viene
 * toccata: i Pesi MAI dalla FC, metodo chat 5), durata vera, peso e
 * BMR disponibili. Senza copertura FC sufficiente cardioKeytel
 * dichiara il ripiego «stima Fitbit» o null: in quel caso la seduta
 * resta invariata, mai kcal inventate. Il risultato è SOLO analisi
 * di dettaglio: non entra nel Bilancio (decisione E78 invariata).
 * Il cablaggio serie→chiusura dal servizio di monitoraggio resta
 * dichiarato non provato nel manifesto 851-852.
 */
/** Parametri di [presunteCardioAtClosure] in un solo oggetto (firma sotto soglia detekt, come il lotto 832). */
data class PresunteCardioInput(
    val minuteHr: List<Double?>,
    val bodyWeightKg: Double?,
    val ageYears: Int,
    val male: Boolean,
    val bmrKcal: Double?,
    val fitbitKcal: Double?,
    /** Lotto 857: FC a riposo REALE (base passo 411) per lo sforzo TRIMP; null = nessun TRIMP. */
    val restingHrBpm: Double? = null,
)

/**
 * Lotto 859 (riparazione CI 1068/1069, ComplexCondition del lotto 857):
 * FC a riposo valida per il TRIMP — reale (> 0) e sotto la FCmax Tanaka;
 * null = nessun TRIMP, mai inventata. Estratta da [presunteCardioAtClosure].
 */
private fun restingHrForTrimp(restingHrBpm: Double?, ageYears: Int): Double? {
    val resting = restingHrBpm ?: return null
    return if (resting > 0 && resting < fcMaxTanaka(ageYears)) resting else null
}

fun presunteCardioAtClosure(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
    input: PresunteCardioInput,
): it.evoluzione.evo4.data.model.WorkoutSessionRecord {
    if (session.status != it.evoluzione.evo4.data.model.SessionStatus.COMPLETED) return session
    if (session.presunteKcal != null || session.presunteTesto != null) return session
    if (input.minuteHr.isEmpty()) return session
    val weightKg = input.bodyWeightKg ?: return session
    val bmr = input.bmrKcal ?: return session
    if (weightKg <= 0 || bmr <= 0) return session
    val result = cardioKeytel(
        CardioKeytelInput(
            input.minuteHr, weightKg, input.ageYears, input.male, bmr, input.fitbitKcal,
        ),
    ) ?: return session
    // Lotto 857 (E78 residuo — sforzo TRIMP con chiamante): solo col
    // metodo Keytel (serie FC sufficiente per definizione) e con una
    // FC a riposo reale valida, il testo salvato dichiara anche lo
    // sforzo TRIMP in AU — solo dettaglio, mai kcal, mai Bilancio.
    // Col ripiego Fitbit la serie è insufficiente: nessun TRIMP.
    val resting = restingHrForTrimp(input.restingHrBpm, input.ageYears)
    val testo = if (result.metodo == "Keytel" && resting != null) {
        val trimp = cardioTrimp(
            input.minuteHr.filterNotNull(), resting, null, input.ageYears, input.male)
        if (trimp > 0) result.testo + " · Sforzo TRIMP: ${trimp.roundToInt()} AU" else result.testo
    } else result.testo
    return session.copy(presunteKcal = result.kcal, presunteTesto = testo)
}

/** Parametri di [presunteCardioFromSamples] in un solo oggetto (firma sotto soglia detekt, come i lotti 832/852). */
data class PresunteCardioSamplesInput(
    val bodyWeightKg: Double?,
    val ageYears: Int,
    val male: Boolean,
    val bmrKcal: Double?,
    val fitbitKcal: Double?,
    /** Lotto 857: inoltro della FC a riposo per il TRIMP (vedi [PresunteCardioInput]). */
    val restingHrBpm: Double? = null,
)

/**
 * Lotto 853 (E78 residuo — composizione pura campioni→chiusura):
 * anello che mancava tra i campioni BLE del monitoraggio e la
 * chiusura Cardio del lotto 852. Dai campioni (atSec, bpm) — in app
 * estratti dai tick persistiti con `SessionMonitorLogic.hrSamplesIn`
 * — costruisce la serie per-minuto (lotto 851) sulla finestra VERA
 * della seduta (startedAt/endedAt) e delega a
 * [presunteCardioAtClosure], di cui valgono tutte le guardie (solo
 * COMPLETED, mai se già salvato, peso/BMR richiesti, copertura
 * scarsa senza stima Fitbit = invariata). Finestra assente, non
 * parsabile o non positiva: seduta invariata, mai kcal inventate.
 * Il chiamante Android (lettura dei tick in SedutaViewModel) resta
 * dichiarato non cablato nel manifesto 853-854.
 */
fun presunteCardioFromSamples(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
    hrSamples: List<Pair<Long, Int>>,
    input: PresunteCardioSamplesInput,
): it.evoluzione.evo4.data.model.WorkoutSessionRecord {
    val startIso = session.startedAt ?: return session
    val endIso = session.endedAt ?: return session
    val startSec: Long
    val endSec: Long
    try {
        startSec = java.time.Instant.parse(startIso).epochSecond
        endSec = java.time.Instant.parse(endIso).epochSecond
    } catch (e: java.time.format.DateTimeParseException) {
        return session
    }
    if (endSec <= startSec) return session
    val minutes = ((endSec - startSec + 59) / 60).toInt().coerceAtLeast(1)
    val series = it.evoluzione.evo4.data.ble.BleHrMinuteSeries.minuteAverages(hrSamples, startSec, minutes)
    return presunteCardioAtClosure(
        session,
        PresunteCardioInput(
            series, input.bodyWeightKg, input.ageYears, input.male, input.bmrKcal, input.fitbitKcal,
            input.restingHrBpm),
    )
}

fun pesiSforzoLines(volumeKg: Double, durationMin: Double, sessionRpe: Double?): List<String> {
    val lines = mutableListOf<String>()
    if (volumeKg > 0) {
        lines += "Volume di carico: ${fmtDecIT(volumeKg, if (volumeKg % 1.0 == 0.0) 0 else 1)} kg"
        if (durationMin > 0) {
            val d = volumeKg / durationMin
            lines += "Sforzo: densità ${fmtDecIT(d, if (d % 1.0 == 0.0) 0 else 1)} kg/min"
        }
    }
    if (sessionRpe != null && durationMin > 0) {
        val srpe = sessionRpe * durationMin
        lines += "Sforzo percepito: sRPE ${srpe.roundToInt()} AU " +
            "(RPE ${fmtDecIT(sessionRpe, if (sessionRpe % 1.0 == 0.0) 0 else 1)} × ${durationMin.roundToInt()} min)"
    }
    return lines
}

/** Profilo minimo per la via Cardio alla chiusura (dal Profilo in app, lotto 856). */
data class CardioProfileInput(
    val ageYears: Int,
    val male: Boolean,
    val heightCm: Int?,
    /** Lotto 857: FC a riposo reale (base passo 411) per il TRIMP; null = nessun TRIMP. */
    val restingHrBpm: Double? = null,
)

/**
 * Lotto 855 (E78 residuo — ORCHESTRATORE PURO di chiusura dai tick):
 * l'anello che il lotto 853 dichiarava non cablato, in forma pura.
 * Discriminatore nel record stesso: una seduta CON esercizi è Pesi →
 * via MET del lotto 845, tick ignorati (i Pesi MAI dalla FC, metodo
 * chat 5); una seduta SENZA esercizi è Cardio → BMR Mifflin dal peso
 * corrente e dal profilo (I-DAT-05), campioni FC estratti dai tick del
 * monitoraggio sulla finestra vera della seduta e delega alla
 * composizione 853 (guardie 852 invariate). Profilo assente, finestra
 * non parsabile o non positiva: seduta invariata, mai kcal inventate.
 */
fun presunteAtClosureFromTicks(
    session: it.evoluzione.evo4.data.model.WorkoutSessionRecord,
    ticks: List<it.evoluzione.evo4.ui.sessioni.DetectionTick>,
    bodyWeightKg: Double?,
    profile: CardioProfileInput?,
): it.evoluzione.evo4.data.model.WorkoutSessionRecord {
    if (session.exercises.isNotEmpty()) return presuntePesiAtClosure(session, bodyWeightKg)
    val prof = profile ?: return session
    val startIso = session.startedAt ?: return session
    val endIso = session.endedAt ?: return session
    val startSec: Long
    val endSec: Long
    try {
        startSec = java.time.Instant.parse(startIso).epochSecond
        endSec = java.time.Instant.parse(endIso).epochSecond
    } catch (e: java.time.format.DateTimeParseException) {
        return session
    }
    if (endSec <= startSec) return session
    val bmr = it.evoluzione.evo4.ui.home.mifflinStJeorBmr(
        bodyWeightKg, prof.heightCm, prof.ageYears, if (prof.male) "M" else "F")
    val samples = it.evoluzione.evo4.ui.sessioni.SessionMonitorLogic.hrSamplesIn(ticks, startSec, endSec)
    return presunteCardioFromSamples(
        session, samples,
        PresunteCardioSamplesInput(bodyWeightKg, prof.ageYears, prof.male, bmr, null, prof.restingHrBpm),
    )
}
