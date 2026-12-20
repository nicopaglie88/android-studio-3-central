package it.evoluzione.evo4.ui.dimagrimento

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Logica pura del DIMAGRIMENTO (checklist P1-18: «Dimagrimento:
 * ritmo, delta medio, traguardo e foto progressi private»).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API: pesi, delta kcal giornalieri, peso
 *   obiettivo e foto sono forniti dal chiamante; nessun valore
 *   viene inventato, stimato o preso da un database;
 * - peso valido solo finito in [20, 500] kg e data valida come
 *   data di calendario reale AAAA-MM-GG; pesi invalidi o con data
 *   non valida sono RIFIUTATI e conteggiati, mai corretti;
 * - stessa data con piu' pesi: vince l'ULTIMA occorrenza fornita
 *   (dichiarato), le altre sono conteggiate come sostituite;
 * - RITMO: calcolato solo con almeno 2 date distinte: variazione
 *   (ultimo - primo) / giorni x 7, in kg/settimana con segno;
 *   con meno dati il ritmo e' NON calcolabile con motivo
 *   dichiarato — mai un ritmo presunto da un singolo peso;
 * - DELTA MEDIO: media dei soli delta kcal giornalieri DICHIARATI
 *   (convenzione Home: delta = introiti - fabbisogno, negativo =
 *   deficit); giorni senza delta o con delta non finito sono
 *   conteggiati come mancanti, mai trattati come zero in
 *   silenzio; nessun giorno dichiarato = delta non calcolabile;
 * - TRAGUARDO: peso obiettivo valido solo finito in [20, 500] kg;
 *   assente/invalido = traguardo non calcolabile, NESSUN obiettivo
 *   di default inventato. Residuo = peso attuale - obiettivo con
 *   segno dichiarato. Data stimata di arrivo SOLO se il ritmo
 *   misurato va nella direzione dell'obiettivo: ritmo nullo o
 *   contrario = nessuna data stimata, dichiarato (mai una data
 *   inventata); obiettivo gia' raggiunto/superato nella direzione
 *   voluta = «raggiunto» dichiarato, senza data futura finta;
 * - FOTO PROGRESSI: solo riferimenti locali forniti dal chiamante
 *   con data valida e riferimento non vuoto; sono SEMPRE marcate
 *   PRIVATE in questa logica (visibilita' «solo su questo
 *   dispositivo», nessuna condivisione esterna prevista); foto
 *   invalide rifiutate e conteggiate; le foto sono facoltative:
 *   la loro assenza non blocca ritmo/delta/traguardo.
 * Nessuna rete, nessun Android API in questo file.
 */

data class WeightPoint(
    /** Data ISO AAAA-MM-GG della misura. */
    val date: String,
    val weightKg: Double,
    /** Fonte dichiarata dal chiamante (es. «bilancia Zepp»); puo' essere null = non dichiarata. */
    val source: String?,
)

data class ProgressPhoto(
    /** Id dichiarato dal chiamante, non vuoto. */
    val id: String,
    /** Data ISO AAAA-MM-GG della foto. */
    val date: String,
    /** Riferimento locale sul dispositivo (URI/percorso locale), non vuoto. */
    val localRef: String,
    val note: String?,
) {
    /** Le foto progressi sono sempre private in questa logica. */
    val visibility: String get() = "PRIVATA: solo su questo dispositivo, nessuna condivisione esterna"
}

data class WeightLossState(
    /** Punti validi, ordinati per data, una sola misura per data. */
    val points: List<WeightPoint>,
    /** Punti rifiutati (data o peso non validi). */
    val rejectedPoints: Int,
    /** Misure sostituite da una piu' recente con la stessa data. */
    val replacedSameDay: Int,
    /** Peso piu' recente dichiarato (null se nessun punto valido). */
    val currentWeightKg: Double?,
    /** Data del peso piu' recente (null se nessun punto valido). */
    val currentDate: String?,
    /** Ritmo in kg/settimana con segno (null se non calcolabile). */
    val rateKgPerWeek: Double?,
    val rateReason: String?,
    val rateLine: String,
    /** Delta kcal medio giornaliero dichiarato (null se non calcolabile). */
    val avgDeltaKcal: Double?,
    /** Giorni con delta dichiarato usati nella media. */
    val deltaDaysUsed: Int,
    /** Giorni senza delta valido, conteggiati e dichiarati. */
    val deltaDaysMissing: Int,
    val deltaLine: String,
    /** Peso obiettivo valido dichiarato (null se non calcolabile). */
    val targetWeightKg: Double?,
    /** Residuo con segno: attuale - obiettivo (null se non calcolabile). */
    val remainingKg: Double?,
    /** true se l'obiettivo e' gia' raggiunto nella direzione voluta. */
    val targetReached: Boolean,
    /** Data stimata di arrivo AAAA-MM-GG (null se non stimabile, dichiarato). */
    val etaDate: String?,
    val targetReason: String?,
    val targetLine: String,
    /** Foto valide ordinate per data, sempre private. */
    val photos: List<ProgressPhoto>,
    /** Foto rifiutate (id/data/riferimento non validi). */
    val rejectedPhotos: Int,
    val photosLine: String,
    val statusText: String,
)

private fun parseIsoDay(text: String?): LocalDate? {
    if (text.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(text.trim()) }.getOrNull()
}

private fun validWeight(kg: Double?): Boolean =
    kg != null && kg.isFinite() && kg in 20.0..500.0

private fun fmtKg(v: Double): String =
    String.format(java.util.Locale.ITALIAN, "%,.1f", v).replace(' ', '.')

private fun fmtSignedKg(v: Double): String = when {
    v > 0 -> "+${fmtKg(v)}"
    v < 0 -> "−${fmtKg(abs(v))}"
    else -> "0,0"
}

/**
 * Costruisce lo stato dimagrimento.
 * @param points misure di peso fornite dal chiamante (qualsiasi ordine)
 * @param dailyDeltas delta kcal giornalieri dichiarati (introiti - fabbisogno); null = giorno senza delta
 * @param targetWeightKg peso obiettivo dichiarato; null = non impostato
 * @param photos foto progressi fornite dal chiamante (riferimenti locali)
 */
fun buildWeightLossState(
    points: List<WeightPoint>,
    dailyDeltas: List<Double?>,
    targetWeightKg: Double?,
    photos: List<ProgressPhoto>,
): WeightLossState {
    var rejectedPoints = 0
    val byDate = LinkedHashMap<LocalDate, WeightPoint>()
    var replaced = 0
    for (p in points) {
        val day = parseIsoDay(p.date)
        if (day == null || !validWeight(p.weightKg)) { rejectedPoints++; continue }
        if (byDate.put(day, p) != null) replaced++
    }
    val sortedDays = byDate.keys.sorted()
    val validPoints = sortedDays.map { byDate.getValue(it) }
    val current = validPoints.lastOrNull()
    val currentDay = sortedDays.lastOrNull()

    // Ritmo: solo con almeno 2 date distinte
    var rate: Double? = null
    var rateReason: String? = null
    val rateLine: String
    if (validPoints.size < 2 || currentDay == null) {
        rateReason = if (validPoints.isEmpty())
            "ritmo non calcolabile: nessun peso valido dichiarato"
        else
            "ritmo non calcolabile: serve almeno un secondo peso in una data diversa, mai un ritmo presunto da un singolo peso"
        rateLine = "Ritmo: $rateReason"
    } else {
        val firstDay = sortedDays.first()
        val spanDays = java.time.temporal.ChronoUnit.DAYS.between(firstDay, currentDay)
        if (spanDays <= 0) {
            rateReason = "ritmo non calcolabile: i pesi validi cadono nella stessa data"
            rateLine = "Ritmo: $rateReason"
        } else {
            rate = (current!!.weightKg - validPoints.first().weightKg) / spanDays * 7.0
            val direction = when {
                rate < 0 -> "in calo"
                rate > 0 -> "in aumento"
                else -> "stabile"
            }
            rateLine = "Ritmo: ${fmtSignedKg(rate)} kg a settimana ($direction, da ${validPoints.size} pesi in $spanDays giorni)"
        }
    }

    // Delta medio: solo giorni con delta dichiarato e finito
    var deltaSum = 0.0
    var deltaUsed = 0
    var deltaMissing = 0
    for (d in dailyDeltas) {
        if (d != null && d.isFinite()) { deltaSum += d; deltaUsed++ } else deltaMissing++
    }
    val avgDelta: Double? = if (deltaUsed > 0) deltaSum / deltaUsed else null
    val deltaLine = if (avgDelta == null) {
        "Delta medio: non calcolabile, nessun delta kcal giornaliero dichiarato"
    } else {
        val kind = when {
            avgDelta < 0 -> "deficit medio"
            avgDelta > 0 -> "surplus medio"
            else -> "in pari in media"
        }
        val missingNote = if (deltaMissing > 0) " · $deltaMissing giorni senza delta dichiarato, mai contati come zero" else ""
        "Delta medio: ${fmtSignedKcalText(avgDelta)} kcal al giorno su $deltaUsed giorni dichiarati ($kind)$missingNote"
    }

    // Traguardo: nessun obiettivo di default
    var target: Double? = null
    var remaining: Double? = null
    var reached = false
    var eta: String? = null
    var targetReason: String? = null
    val targetLine: String
    when {
        targetWeightKg == null -> {
            targetReason = "traguardo non calcolabile: peso obiettivo non impostato, nessun valore di default inventato"
            targetLine = "Traguardo: $targetReason"
        }
        !validWeight(targetWeightKg) -> {
            targetReason = "traguardo non calcolabile: peso obiettivo fuori intervallo dichiarato (20-500 kg)"
            targetLine = "Traguardo: $targetReason"
        }
        current == null || currentDay == null -> {
            targetReason = "traguardo non calcolabile: nessun peso attuale valido dichiarato"
            targetLine = "Traguardo: $targetReason"
        }
        else -> {
            target = targetWeightKg
            remaining = current.weightKg - targetWeightKg
            val r = remaining
            when {
                r == 0.0 -> {
                    reached = true
                    targetLine = "Traguardo: raggiunto, peso attuale ${fmtKg(current.weightKg)} kg pari all'obiettivo ${fmtKg(targetWeightKg)} kg"
                }
                // Direzione voluta: scendere se obiettivo < attuale, salire se >
                rate == null -> {
                    targetReason = "data di arrivo non stimabile: ritmo non calcolabile"
                    targetLine = "Traguardo: ${fmtKg(abs(r))} kg ${if (r > 0) "da perdere" else "da guadagnare"} per l'obiettivo ${fmtKg(targetWeightKg)} kg · $targetReason"
                }
                (r > 0 && rate < 0) || (r < 0 && rate > 0) -> {
                    val weeksNeeded = abs(r) / abs(rate)
                    val daysNeeded = (weeksNeeded * 7.0).roundToLong()
                    eta = currentDay.plusDays(daysNeeded).toString()
                    targetLine = "Traguardo: ${fmtKg(abs(r))} kg ${if (r > 0) "da perdere" else "da guadagnare"} per l'obiettivo ${fmtKg(targetWeightKg)} kg · al ritmo attuale arrivo stimato il $eta (stima dal ritmo misurato, non una promessa)"
                }
                rate == 0.0 -> {
                    targetReason = "data di arrivo non stimabile: ritmo stabile, nessuna variazione misurata"
                    targetLine = "Traguardo: ${fmtKg(abs(r))} kg ${if (r > 0) "da perdere" else "da guadagnare"} per l'obiettivo ${fmtKg(targetWeightKg)} kg · $targetReason"
                }
                else -> {
                    targetReason = "data di arrivo non stimabile: il ritmo misurato va nella direzione opposta all'obiettivo"
                    targetLine = "Traguardo: ${fmtKg(abs(r))} kg ${if (r > 0) "da perdere" else "da guadagnare"} per l'obiettivo ${fmtKg(targetWeightKg)} kg · $targetReason"
                }
            }
        }
    }

    // Foto progressi: sempre private, solo riferimenti validi
    var rejectedPhotos = 0
    val validPhotos = photos.filter { ph ->
        val ok = ph.id.isNotBlank() && parseIsoDay(ph.date) != null && ph.localRef.isNotBlank()
        if (!ok) rejectedPhotos++
        ok
    }.sortedBy { it.date }
    val photosLine = when {
        validPhotos.isEmpty() -> "Foto progressi: nessuna foto salvata su questo dispositivo (facoltative, sempre private)"
        else -> "Foto progressi: ${validPhotos.size} foto private, dal ${validPhotos.first().date} al ${validPhotos.last().date}, solo su questo dispositivo"
    }

    val statusText = when {
        validPoints.isEmpty() -> "Dimagrimento: nessun peso valido dichiarato, ritmo e traguardo non calcolabili"
        rate != null && target != null -> "Dimagrimento calcolato dai ${validPoints.size} pesi dichiarati, con ritmo misurato e traguardo dichiarato"
        rate != null -> "Dimagrimento: ritmo misurato dai ${validPoints.size} pesi dichiarati, traguardo non calcolabile senza obiettivo valido"
        else -> "Dimagrimento: dati insufficienti per il ritmo, nessun valore presunto"
    }

    return WeightLossState(
        points = validPoints,
        rejectedPoints = rejectedPoints,
        replacedSameDay = replaced,
        currentWeightKg = current?.weightKg,
        currentDate = currentDay?.toString(),
        rateKgPerWeek = rate,
        rateReason = rateReason,
        rateLine = rateLine,
        avgDeltaKcal = avgDelta,
        deltaDaysUsed = deltaUsed,
        deltaDaysMissing = deltaMissing,
        deltaLine = deltaLine,
        targetWeightKg = target,
        remainingKg = remaining,
        targetReached = reached,
        etaDate = eta,
        targetReason = targetReason,
        targetLine = targetLine,
        photos = validPhotos,
        rejectedPhotos = rejectedPhotos,
        photosLine = photosLine,
        statusText = statusText,
    )
}

private fun fmtSignedKcalText(v: Double): String {
    val r = v.roundToLong()
    return when {
        r < 0 -> "−${abs(r)}"
        r > 0 -> "+$r"
        else -> "0"
    }
}

// ---------- Persistenza tollerante (righe separate da \n, campi da |) ----------

fun serializeWeightPoints(points: List<WeightPoint>): String =
    points.joinToString("\n") { p ->
        listOf(p.date, p.weightKg.toString(), (p.source ?: "").replace("|", " ").replace("\n", " "))
            .joinToString("|")
    }

fun parseWeightPoints(raw: String?): List<WeightPoint> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("\n").mapNotNull { line ->
        val f = line.split("|")
        if (f.size < 2) return@mapNotNull null
        val day = parseIsoDay(f[0]) ?: return@mapNotNull null
        val kg = f[1].toDoubleOrNull() ?: return@mapNotNull null
        if (!validWeight(kg)) return@mapNotNull null
        WeightPoint(day.toString(), kg, f.getOrNull(2)?.takeIf { it.isNotBlank() })
    }
}

fun serializeProgressPhotos(photos: List<ProgressPhoto>): String =
    photos.joinToString("\n") { ph ->
        listOf(ph.id, ph.date, ph.localRef, ph.note ?: "")
            .map { it.replace("|", " ").replace("\n", " ") }
            .joinToString("|")
    }

fun parseProgressPhotos(raw: String?): List<ProgressPhoto> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("\n").mapNotNull { line ->
        val f = line.split("|")
        if (f.size < 3) return@mapNotNull null
        if (f[0].isBlank() || f[2].isBlank()) return@mapNotNull null
        val day = parseIsoDay(f[1]) ?: return@mapNotNull null
        ProgressPhoto(f[0], day.toString(), f[2], f.getOrNull(3)?.takeIf { it.isNotBlank() })
    }
}

// --- Stato schermata e operazioni dichiarate (passo 116) ---

/** Formato peso per la schermata: una cifra decimale, virgola italiana. */
fun formatWeightKg(v: Double): String = fmtKg(v)

data class WeightLossUiState(
    /** Stato calcolato dalla logica pura sui soli dati dichiarati. */
    val loss: WeightLossState,
    /** Delta kcal giornalieri collegati a questa schermata: mai, per ora (dichiarato). */
    val deltasConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = loss.statusText
}

/**
 * Stato schermata onesto: pesi/obiettivo/foto dai soli dati forniti;
 * i delta kcal giornalieri NON sono collegati a questa schermata
 * (lista vuota dichiarata), quindi il delta medio resta «non
 * calcolabile» invece di essere presunto dai pasti del diario.
 */
fun buildWeightLossUiState(
    points: List<WeightPoint>,
    targetWeightKg: Double?,
    photos: List<ProgressPhoto>,
): WeightLossUiState = WeightLossUiState(
    loss = buildWeightLossState(points, emptyList(), targetWeightKg, photos),
    deltasConnected = false,
)

data class WeightPointResult(
    val points: List<WeightPoint>,
    /** true se un peso con la stessa data e' stato sostituito. */
    val replacedSameDay: Boolean,
    val reason: String?,
)

/** Aggiunge un peso dichiarato: data reale e peso in [20,500] o rifiuto dichiarato; stessa data = sostituzione dichiarata. */
fun addWeightPoint(points: List<WeightPoint>, point: WeightPoint): WeightPointResult {
    val day = parseIsoDay(point.date)
        ?: return WeightPointResult(points, false, "Data «${point.date}» non valida (serve AAAA-MM-GG, data di calendario reale): peso rifiutato")
    if (!validWeight(point.weightKg)) {
        return WeightPointResult(points, false, "Peso fuori intervallo dichiarato (20-500 kg) o non finito: peso rifiutato")
    }
    val replaced = points.any { parseIsoDay(it.date) == day }
    val rest = points.filterNot { parseIsoDay(it.date) == day }
    return WeightPointResult(rest + point.copy(date = day.toString()), replaced, null)
}

/** Rimuove il peso di una data dichiarata: data assente = rifiuto dichiarato. */
fun removeWeightPoint(points: List<WeightPoint>, date: String): WeightPointResult {
    val day = parseIsoDay(date)
        ?: return WeightPointResult(points, false, "Data «$date» non valida: rimozione rifiutata")
    if (points.none { parseIsoDay(it.date) == day }) {
        return WeightPointResult(points, false, "Nessun peso dichiarato il $day: nulla da rimuovere")
    }
    return WeightPointResult(points.filterNot { parseIsoDay(it.date) == day }, false, null)
}

data class ProgressPhotoResult(
    val photos: List<ProgressPhoto>,
    val reason: String?,
)

/** Aggiunge una foto progressi dichiarata: id/data/riferimento validi o rifiuto dichiarato; id gia' presente = rifiuto (nessun duplicato). */
fun addProgressPhoto(photos: List<ProgressPhoto>, photo: ProgressPhoto): ProgressPhotoResult {
    if (photo.id.isBlank()) return ProgressPhotoResult(photos, "Foto senza id dichiarato: rifiutata")
    if (parseIsoDay(photo.date) == null) return ProgressPhotoResult(photos, "Data «${photo.date}» non valida (serve AAAA-MM-GG): foto rifiutata")
    if (photo.localRef.isBlank()) return ProgressPhotoResult(photos, "Foto senza riferimento locale dichiarato: rifiutata")
    if (photos.any { it.id == photo.id }) return ProgressPhotoResult(photos, "Foto con id «${photo.id}» gia' presente: nessun duplicato")
    return ProgressPhotoResult(photos + photo, null)
}

/** Rimuove una foto progressi per id: id assente = rifiuto dichiarato. */
fun removeProgressPhoto(photos: List<ProgressPhoto>, id: String): ProgressPhotoResult {
    if (photos.none { it.id == id }) {
        return ProgressPhotoResult(photos, "Foto «$id» non presente: nulla da rimuovere")
    }
    return ProgressPhotoResult(photos.filterNot { it.id == id }, null)
}

/** Obiettivo dichiarato valido solo finito in [20,500] kg; null = non impostato (mai un default). */
fun parseTargetWeight(raw: String?): Double? {
    val v = raw?.trim()?.replace(',', '.')?.toDoubleOrNull() ?: return null
    return if (validWeight(v)) v else null
}

fun serializeTargetWeight(targetWeightKg: Double?): String =
    targetWeightKg?.toString() ?: ""

/** Archivio grezzo dei punti peso (in app: SharedPreferences; host: in memoria). */
interface WeightLossStore {
    fun readPointsRaw(): String?
    fun writePointsRaw(raw: String)
}

/** Archivio grezzo di obiettivo e foto progressi (in app: SharedPreferences; host: in memoria). */
interface WeightLossExtrasStore {
    fun readTargetRaw(): String?
    fun writeTargetRaw(raw: String)
    fun readPhotosRaw(): String?
    fun writePhotosRaw(raw: String)
}

/** Salvataggio: persiste punti, obiettivo e foto, ritorna lo stato col messaggio. */
fun persistWeightLossData(
    store: WeightLossStore,
    extrasStore: WeightLossExtrasStore,
    points: List<WeightPoint>,
    targetWeightKg: Double?,
    photos: List<ProgressPhoto>,
    message: String = "Dati dimagrimento salvati su questo dispositivo",
): WeightLossUiState {
    store.writePointsRaw(serializeWeightPoints(points))
    extrasStore.writeTargetRaw(serializeTargetWeight(targetWeightKg))
    extrasStore.writePhotosRaw(serializeProgressPhotos(photos))
    return buildWeightLossUiState(points, targetWeightKg, photos).copy(savedMessage = message)
}
