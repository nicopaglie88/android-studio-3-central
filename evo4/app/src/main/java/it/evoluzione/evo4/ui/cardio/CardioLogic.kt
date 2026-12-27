package it.evoluzione.evo4.ui.cardio

import kotlin.math.roundToInt

/**
 * Logica pura del CARDIO (checklist P1-12: cardio con FC/zona e kcal
 * seduta separate; richiama P0-12: kcal cardio/quotidiane separate e
 * nessun doppio conteggio).
 *
 * Regole oneste e deterministiche:
 * - la zona FC e' calcolata SOLO se il chiamante dichiara la FC
 *   massima di riferimento: senza FCmax dichiarata, o senza FC media
 *   della seduta, la zona e' null con motivo dichiarato — mai una
 *   zona inventata;
 * - la FCmax puo' essere misurata o STIMATA dall'eta' con la formula di Tanaka (208 - 0,7 x eta'; lotto 695, E46: evidenza migliore del 220 - eta', errore noto +-10-12 bpm):
 *   la stima e' sempre dichiarata come tale nel risultato, mai
 *   spacciata per misura;
 * - zone per percentuale della FCmax dichiarata: Z1 <60%, Z2 60-70%,
 *   Z3 70-80%, Z4 80-90%, Z5 >=90% (confini deterministici);
 * - con la sola FC media disponibile, l'intera durata e' attribuita
 *   alla zona della FC media e questo e' dichiarato come
 *   approssimazione: non e' una distribuzione minuto-per-minuto;
 * - le kcal della seduta restano SEPARATE dalle kcal quotidiane:
 *   i totali sommano SOLO le kcal dichiarate dal chiamante per le
 *   sedute; le sedute senza kcal dichiarata sono conteggiate come
 *   mancanti, mai stimate o inventate, e le kcal seduta non vengono
 *   mai sommate a un totale giornaliero in questa logica (nessun
 *   doppio conteggio);
 * - i passi della seduta restano separati dai passi quotidiani
 *   allo stesso modo: conteggiati a parte, mai sommati qui ai totali
 *   giornalieri;
 * - persistenza tollerante: righe corrotte o fuori range saltate,
 *   mai voci inventate.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class HrZone { Z1, Z2, Z3, Z4, Z5 }

fun hrZoneLabel(zone: HrZone): String = when (zone) {
    HrZone.Z1 -> "Z1 Recupero (<60% FCmax)"
    HrZone.Z2 -> "Z2 Fondo lento (60-70% FCmax)"
    HrZone.Z3 -> "Z3 Fondo medio (70-80% FCmax)"
    HrZone.Z4 -> "Z4 Soglia (80-90% FCmax)"
    HrZone.Z5 -> "Z5 Massimale (>=90% FCmax)"
}

/** Zona dalla percentuale della FCmax dichiarata; fuori 0..130% = null. */
fun hrZoneForPercent(percentOfMax: Double): HrZone? {
    if (percentOfMax.isNaN() || percentOfMax.isInfinite() || percentOfMax < 0.0 || percentOfMax > 130.0) return null
    return when {
        percentOfMax < 60.0 -> HrZone.Z1
        percentOfMax < 70.0 -> HrZone.Z2
        percentOfMax < 80.0 -> HrZone.Z3
        percentOfMax < 90.0 -> HrZone.Z4
        else -> HrZone.Z5
    }
}

/**
 * FCmax di riferimento dichiarata dal chiamante: misurata
 * ([estimatedFromAge] false) o stimata con Tanaka 208 - 0,7 x eta' (true, sempre
 * dichiarata come stima). Valida solo 120..230 bpm ed eta' 10..100.
 */
data class MaxHrReference(val bpm: Int, val estimatedFromAge: Boolean)

fun measuredMaxHr(bpm: Int): MaxHrReference? =
    if (bpm in 120..230) MaxHrReference(bpm, estimatedFromAge = false) else null

fun estimatedMaxHrFromAge(ageYears: Int): MaxHrReference? =
    if (ageYears in 10..100) MaxHrReference((208.0 - 0.7 * ageYears).roundToInt(), estimatedFromAge = true) else null

/** Una seduta cardio dichiarata dal chiamante (da fonti gia' lette). */
data class CardioSession(
    val epochDay: Long,
    val durationMin: Int,
    val avgHrBpm: Int?,
    val maxHrBpm: Int?,
    val kcal: Double?,
    val steps: Int?,
    val activity: String,
)

/** Rifiuto dichiarato se una seduta non e' valida, altrimenti null. */
fun validateCardioSession(session: CardioSession): String? {
    val name = session.activity.trim()
    if (name.isEmpty()) return "Attivita' cardio mancante"
    if (session.epochDay <= 0L) return "Giorno non valido per $name"
    if (session.durationMin !in 1..1440) return "Durata fuori intervallo (1-1440 min) per $name"
    if (session.avgHrBpm != null && session.avgHrBpm !in 30..230) return "FC media fuori intervallo (30-230) per $name"
    if (session.maxHrBpm != null && session.maxHrBpm !in 30..230) return "FC massima fuori intervallo (30-230) per $name"
    if (session.avgHrBpm != null && session.maxHrBpm != null && session.maxHrBpm < session.avgHrBpm) {
        return "FC massima minore della FC media per $name"
    }
    if (session.kcal != null && (session.kcal.isNaN() || session.kcal.isInfinite() || session.kcal < 0.0 || session.kcal > 5000.0)) {
        return "Kcal fuori intervallo (0-5000) per $name"
    }
    if (session.steps != null && session.steps !in 0..100000) return "Passi fuori intervallo (0-100000) per $name"
    return null
}

data class CardioZoneResult(
    val zone: HrZone?,
    val percentOfMax: Double?,
    val reason: String,
)

/**
 * Zona della seduta dalla sua FC media rispetto alla FCmax
 * dichiarata. FC media o riferimento assenti = zona null con motivo
 * dichiarato. L'attribuzione dell'intera durata alla zona della FC
 * media e' dichiarata come approssimazione.
 */
fun cardioZone(session: CardioSession, maxHr: MaxHrReference?): CardioZoneResult {
    if (validateCardioSession(session) != null) {
        return CardioZoneResult(null, null, "Seduta non valida: nessuna zona calcolata")
    }
    val avg = session.avgHrBpm
        ?: return CardioZoneResult(null, null, "FC media non dichiarata per questa seduta: nessuna zona inventata")
    if (maxHr == null) {
        return CardioZoneResult(null, null, "FCmax di riferimento non dichiarata: nessuna zona inventata")
    }
    val percent = avg * 100.0 / maxHr.bpm
    val zone = hrZoneForPercent(percent)
        ?: return CardioZoneResult(null, null, "FC media fuori scala rispetto alla FCmax dichiarata: nessuna zona calcolata")
    val basis = if (maxHr.estimatedFromAge) "FCmax stimata dall'eta' (Tanaka 208 - 0,7 x eta'), non misurata" else "FCmax misurata dichiarata"
    return CardioZoneResult(
        zone = zone,
        percentOfMax = percent,
        reason = "Zona dalla FC media ${avg} bpm = ${percent.roundToInt()}% della $basis; " +
            "intera durata attribuita a questa zona (approssimazione da FC media, non distribuzione minuto-per-minuto)",
    )
}

data class CardioTotals(
    val sessionCount: Int,
    val totalDurationMin: Int,
    val sessionKcal: Double,
    val sessionsMissingKcal: Int,
    val sessionSteps: Int,
    val sessionsMissingSteps: Int,
    val minutesByZone: Map<HrZone, Int>,
    val sessionsWithoutZone: Int,
    val statusText: String,
    val note: String,
)

/**
 * Totali cardio onesti: kcal e passi sono SOLO quelli di seduta,
 * separati dai totali quotidiani (mai sommati qui: nessun doppio
 * conteggio); valori non dichiarati sono conteggiati come mancanti,
 * mai stimati. Minuti per zona dalla sola approssimazione per FC
 * media; sedute senza zona conteggiate a parte.
 */
fun buildCardioTotals(sessions: List<CardioSession>, maxHr: MaxHrReference?): CardioTotals {
    val valid = sessions.filter { validateCardioSession(it) == null }
    val byZone = mutableMapOf<HrZone, Int>()
    var withoutZone = 0
    valid.forEach { s ->
        val z = cardioZone(s, maxHr).zone
        if (z == null) withoutZone++ else byZone[z] = (byZone[z] ?: 0) + s.durationMin
    }
    val missingKcal = valid.count { it.kcal == null }
    val missingSteps = valid.count { it.steps == null }
    return CardioTotals(
        sessionCount = valid.size,
        totalDurationMin = valid.sumOf { it.durationMin },
        sessionKcal = valid.sumOf { it.kcal ?: 0.0 },
        sessionsMissingKcal = missingKcal,
        sessionSteps = valid.sumOf { it.steps ?: 0 },
        sessionsMissingSteps = missingSteps,
        minutesByZone = byZone,
        sessionsWithoutZone = withoutZone,
        statusText = when {
            valid.isEmpty() -> "Nessuna seduta cardio registrata: FC, zone e kcal seduta restano vuote, nulla di inventato"
            else -> "${valid.size} sedute cardio, ${valid.sumOf { it.durationMin }} min: " +
                "kcal seduta dichiarate ${formatKcal(valid.sumOf { it.kcal ?: 0.0 })}" +
                (if (missingKcal > 0) " ($missingKcal sedute senza kcal dichiarata, non stimate)" else "") +
                (if (withoutZone > 0) "; $withoutZone sedute senza zona (FC media o FCmax non dichiarata)" else "")
        },
        note = "Le kcal e i passi di seduta sono mostrati separati dai totali quotidiani e non vi sono sommati " +
            "(nessun doppio conteggio); le zone usano la sola FCmax dichiarata dal chiamante.",
    )
}

/** Kcal con al massimo un decimale, senza zeri inutili (es. 320, 320,5). */
fun formatKcal(value: Double): String {
    val rounded = (value * 10).roundToInt() / 10.0
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString()
    else rounded.toString().replace('.', ',')
}

// --- Persistenza locale (serializzazione tollerante) ---

/**
 * Serializzazione deterministica delle sedute, una per riga:
 * epochDay|durataMin|fcMedia|fcMax|kcal|passi|attivita' (vuoto = non
 * dichiarato).
 */
fun serializeCardioSessions(sessions: List<CardioSession>): String =
    sessions.joinToString("\n") { s ->
        listOf(
            s.epochDay.toString(),
            s.durationMin.toString(),
            s.avgHrBpm?.toString() ?: "",
            s.maxHrBpm?.toString() ?: "",
            s.kcal?.toString() ?: "",
            s.steps?.toString() ?: "",
            s.activity.replace("|", " ").replace("\n", " ").trim(),
        ).joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte, numeri non validi o sedute che
 * non superano validateCardioSession saltate; mai voci inventate.
 */
fun parseCardioSessions(raw: String?): List<CardioSession> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = mutableListOf<CardioSession>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size != 7) return@forEach
        val day = p[0].trim().toLongOrNull() ?: return@forEach
        val duration = p[1].trim().toIntOrNull() ?: return@forEach
        fun optInt(i: Int): Int? = if (p[i].trim().isEmpty()) null else p[i].trim().toIntOrNull()
        if (p[2].trim().isNotEmpty() && optInt(2) == null) return@forEach
        if (p[3].trim().isNotEmpty() && optInt(3) == null) return@forEach
        if (p[5].trim().isNotEmpty() && optInt(5) == null) return@forEach
        val kcal = if (p[4].trim().isEmpty()) null else p[4].trim().toDoubleOrNull()
        if (p[4].trim().isNotEmpty() && kcal == null) return@forEach
        val session = CardioSession(day, duration, optInt(2), optInt(3), kcal, optInt(5), p[6].trim())
        if (validateCardioSession(session) != null) return@forEach
        out += session
    }
    return out
}

// --- Stato schermata, riferimento FCmax persistito e salvataggio (passo 88) ---

data class CardioUiState(
    val sessions: List<CardioSession>,
    val totals: CardioTotals,
    val maxHr: MaxHrReference?,
    val savedMessage: String? = null,
) {
    /** Testo onesto del riferimento FCmax: misurata, stimata dichiarata, o assente. */
    val maxHrText: String get() = when {
        maxHr == null -> "FCmax di riferimento non dichiarata: nessuna zona calcolata, nessuna inventata"
        maxHr.estimatedFromAge -> "FCmax stimata dall'eta' (Tanaka 208 - 0,7 x eta'): ${maxHr.bpm} bpm — stima dichiarata, non misura"
        else -> "FCmax misurata dichiarata: ${maxHr.bpm} bpm"
    }
}

/** Stato schermata: totali e zone solo dalle funzioni pure sopra e dal riferimento dichiarato. */
fun buildCardioUiState(sessions: List<CardioSession>, maxHr: MaxHrReference?): CardioUiState =
    CardioUiState(sessions = sessions, totals = buildCardioTotals(sessions, maxHr), maxHr = maxHr)

data class SessionsResult(val sessions: List<CardioSession>, val reason: String?)

/** Aggiunge una seduta: validazione dichiarata, rifiuto = elenco invariato. */
fun addCardioSession(sessions: List<CardioSession>, session: CardioSession): SessionsResult {
    val reason = validateCardioSession(session)
    if (reason != null) return SessionsResult(sessions, reason)
    return SessionsResult(sessions + session.copy(activity = session.activity.trim()), null)
}

/** Rimuove una seduta per posizione nell'elenco completo: posizione non valida = rifiuto dichiarato. */
fun removeCardioSession(sessions: List<CardioSession>, position: Int): SessionsResult {
    if (position !in sessions.indices) return SessionsResult(sessions, "Seduta non trovata: nessuna voce rimossa")
    return SessionsResult(sessions.filterIndexed { i, _ -> i != position }, null)
}

/** Archivio grezzo delle sedute cardio (in app: SharedPreferences; host: in memoria). */
interface CardioStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Archivio grezzo del riferimento FCmax dichiarato (in app: SharedPreferences; host: in memoria). */
interface CardioRefStore {
    fun readRefRaw(): String?
    fun writeRefRaw(raw: String)
}

/** Salvataggio sedute: persiste la serializzazione completa e ritorna lo stato col messaggio. */
fun persistCardioSessions(
    store: CardioStore,
    sessions: List<CardioSession>,
    maxHr: MaxHrReference?,
    message: String = "Sedute cardio salvate su questo dispositivo",
): CardioUiState {
    store.writeRaw(serializeCardioSessions(sessions))
    return buildCardioUiState(sessions, maxHr).copy(savedMessage = message)
}

/** Serializzazione del riferimento: «misurata|bpm» o «stimata|bpm». */
fun serializeMaxHrReference(ref: MaxHrReference?): String = when {
    ref == null -> ""
    ref.estimatedFromAge -> "stimata|${ref.bpm}"
    else -> "misurata|${ref.bpm}"
}

/**
 * Parse tollerante del riferimento: formato ignoto, bpm non numerico o
 * fuori dai range dichiarati (misurata 120-230; stimata = Tanaka 208-0,7xeta' con
 * eta' 10-100, quindi 120-210) = nessun riferimento, mai uno inventato.
 */
fun parseMaxHrReference(raw: String?): MaxHrReference? {
    if (raw.isNullOrBlank()) return null
    val p = raw.trim().split("|")
    if (p.size != 2) return null
    val bpm = p[1].trim().toIntOrNull() ?: return null
    return when (p[0].trim()) {
        "misurata" -> measuredMaxHr(bpm)
        "stimata" -> if (bpm in 120..210) MaxHrReference(bpm, estimatedFromAge = true) else null
        else -> null
    }
}

/** Data AAAA-MM-GG o GG/MM/AAAA -> epoch day; non valida o fuori 1..100000 = null. */
fun parseCardioDay(text: String): Long? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val date = runCatching { java.time.LocalDate.parse(t) }.getOrNull()
        ?: runCatching {
            java.time.LocalDate.parse(t, java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        }.getOrNull()
        ?: return null
    val day = date.toEpochDay()
    return if (day in 1L..100000L) day else null
}

/** Epoch day -> GG/MM/AAAA per la schermata. */
fun formatCardioDay(epochDay: Long): String =
    java.time.LocalDate.ofEpochDay(epochDay)
        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
