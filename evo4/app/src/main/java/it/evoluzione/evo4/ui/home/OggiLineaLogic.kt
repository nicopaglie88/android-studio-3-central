package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.allenamento.sessionDurationMinutes
import it.evoluzione.evo4.ui.diario.MEAL_TYPES
import it.evoluzione.evo4.ui.diario.mealTypeLabel
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MergedSession
import java.time.Instant
import java.time.ZoneId

/**
 * Lotto 900 (E87, scheda n. 6): logica pura della vista «Oggi» come
 * LINEA DEL GIORNO (mockup chat 4 39/40/41). Oggi e' l'indice del
 * giorno in ordine di ora; i numeri di sintesi stanno nella Dashboard.
 *
 * Regole di onesta' sugli orari (lotto 899 + fronte E88; lotto 956):
 * - le sedute locali hanno startedAt vero: ora mostrata (Europe/Rome);
 * - pasti (lotto 956, C4 scheda n. 28, decisione di Nicola): SOLO se
 *   registrati, all'ORARIO FISSO del tipo (Colazione 06:30 ·
 *   Post-workout 10:00 · Pranzo 13:30 · Spuntino 16:00 · Cena 19:00 ·
 *   Prenanna 21:00) — orario convenzionale dichiarato, MAI il
 *   createdAt di registrazione spacciato per ora del pasto; tipi
 *   ignoti restano senza ora, ordinati per registrazione;
 * - sveglia e pesata non hanno orario nel modello app finche' E88
 *   (lato server) non chiude: riga senza ora, in testa alla giornata
 *   per posizione convenzionale dichiarata, mai un'ora inventata.
 *   Gli ingressi opzionali wakeTimeIso/weightTimeIso (lotto 956)
 *   mostrano e ordinano per l'ora vera appena una fonte la porta;
 * - la voce Passi sta SEMPRE in fondo alla linea (prima del solo
 *   Riepilogo serale), col valore del giorno guardato e il tap sul
 *   dettaglio passi esistente (route «passi»).
 *
 * Il Riepilogo serale usa SOLO il riepilogo unico del giorno
 * (DayNutritionSummary, lotto 885): Delta = presunte − assunte.
 */
enum class OggiEventoKind { SVEGLIA, PESATA, PASTO, SESSIONE, PASSI, RIEPILOGO }

data class OggiEvento(
    val kind: OggiEventoKind,
    /** Ora vera HH:mm; null = nessuna ora onesta da mostrare. */
    val timeLabel: String?,
    val title: String,
    val detail: String,
    /** Rotta della superficie proprietaria al tap; null = non toccabile. */
    val route: String?,
    /** Evento futuro (solo il Riepilogo serale di oggi): reso in grigio. */
    val future: Boolean = false,
    /** Chiave di ordinamento interna (minuti o posizione convenzionale). */
    val sortKey: Int,
)

data class OggiLineaState(
    val events: List<OggiEvento>,
    /** Marcatore «ADESSO» visibile solo guardando oggi. */
    val showNowMarker: Boolean,
    val nowLabel: String?,
    /** Frase onesta per la giornata appena iniziata/vuota; null altrimenti. */
    val emptyNote: String?,
    val isToday: Boolean,
    /** Data ISO del giorno in linea (dal diario del giorno); "" se ignota. */
    val dateIso: String = "",
)

private val ROME: ZoneId = ZoneId.of("Europe/Rome")

/** Minuti locali (Europe/Rome) di un istante ISO; null se illeggibile. */
fun minutesOfInstantRome(iso: String?): Int? {
    if (iso.isNullOrBlank()) return null
    val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return null
    val local = instant.atZone(ROME)
    return local.hour * 60 + local.minute
}

/** Etichetta HH:mm (Europe/Rome) di un istante ISO; null se illeggibile. */
fun timeLabelRome(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    val instant = runCatching { Instant.parse(iso) }.getOrNull() ?: return null
    val local = instant.atZone(ROME)
    return "%02d:%02d".format(local.hour, local.minute)
}

const val OGGI_LINEA_SUBTITLE: String =
    "La giornata in ordine di ora. I numeri di sintesi stanno nella Dashboard."

const val OGGI_EMPTY_NOTE: String =
    "Giornata appena iniziata — pesata, pasti e allenamenti compariranno qui da soli, in ordine di ora, appena registrati."

const val OGGI_PAST_EMPTY_NOTE: String =
    "Nessun evento registrato in questo giorno."

data class OggiLineaInput(
    val selectedSnapshot: DaySnapshot?,
    val diary: DayDiary,
    val sessions: List<WorkoutSessionRecord>,
    val summary: DayNutritionSummary?,
    val isToday: Boolean,
    val nowMinutesOfDay: Int?,
    /**
     * Lotto 956: istante vero di risveglio (fine sonno) se una fonte
     * lo porta; oggi NESSUN percorso dati dell'app lo fornisce (solo
     * durate giornaliere) — resta null finche' E88 non chiude, e la
     * Sveglia resta senza ora. Mai un'ora inventata.
     */
    val wakeTimeIso: String? = null,
    /** Lotto 956: istante vero della pesata; stessa onesta' di sopra. */
    val weightTimeIso: String? = null,
)

private fun svegliaEvento(input: OggiLineaInput): OggiEvento? {
    val sleepMin = input.selectedSnapshot?.value("sleep_duration_min")
    if (sleepMin == null || sleepMin <= 0.0) return null
    val wakeMin = minutesOfInstantRome(input.wakeTimeIso)
    return OggiEvento(
        kind = OggiEventoKind.SVEGLIA,
        timeLabel = if (wakeMin != null) timeLabelRome(input.wakeTimeIso) else null,
        title = "Sveglia", detail = "Sonno ${fmtDurationMin(sleepMin)}",
        route = "andamento", sortKey = wakeMin ?: -2,
    )
}

private fun pesataEvento(input: OggiLineaInput): OggiEvento? {
    val selectedSnapshot = input.selectedSnapshot
    val weight = selectedSnapshot?.value("weight_kg") ?: return null
    val source = selectedSnapshot.values["weight_kg"]?.source
        ?.let { sourceLabelFor(it) }
    val weightMin = minutesOfInstantRome(input.weightTimeIso)
    return OggiEvento(
        kind = OggiEventoKind.PESATA,
        timeLabel = if (weightMin != null) timeLabelRome(input.weightTimeIso) else null,
        title = "Pesata",
        detail = if (source != null) "${fmtDecIT(weight)} kg · $source" else "${fmtDecIT(weight)} kg",
        route = "misura", sortKey = weightMin ?: -1,
    )
}

/**
 * Lotto 956 (C4, scheda n. 28): orari fissi dei pasti nella linea —
 * minuti del giorno per tipo canonico; tipo ignoto = null (nessun
 * orario inventato, ripiego sull'ordine di registrazione).
 */
val MEAL_FIXED_MINUTES: Map<String, Int> = mapOf(
    "breakfast" to 6 * 60 + 30,
    "postworkout" to 10 * 60,
    "lunch" to 13 * 60 + 30,
    "snack" to 16 * 60,
    "dinner" to 19 * 60,
    "prenanna" to 21 * 60,
)

fun mealFixedMinutes(mealType: String): Int? = MEAL_FIXED_MINUTES[mealType]

fun mealFixedTimeLabel(mealType: String): String? =
    mealFixedMinutes(mealType)?.let { "%02d:%02d".format(it / 60, it % 60) }

private fun pastiEventi(diary: DayDiary): List<OggiEvento> = diary.meals.map { meal ->
    val canonical = MEAL_TYPES.indexOfFirst { it.first == meal.mealType }
    val fixed = mealFixedMinutes(meal.mealType)
    val sort = fixed ?: minutesOfInstantRome(meal.createdAt)
        ?: (1_000 + (if (canonical >= 0) canonical else 99) * 10)
    OggiEvento(
        kind = OggiEventoKind.PASTO,
        timeLabel = if (fixed != null) mealFixedTimeLabel(meal.mealType) else null,
        title = mealTypeLabel(meal.mealType),
        detail = "${fmtIntIT(meal.totalCaloriesKcal)} kcal",
        route = "diario", sortKey = sort,
    )
}

/**
 * Lotto 956 (C4): voce Passi SEMPRE presente in fondo alla linea —
 * valore del SOLO giorno guardato (I-DAS-02; assente = «N/D»
 * dichiarato, mai un altro giorno), aggiornata a ogni ricarica della
 * linea; tap sul dettaglio passi esistente (route «passi»).
 */
private fun passiEvento(selectedSnapshot: DaySnapshot?): OggiEvento {
    val steps = selectedSnapshot?.steps
    val source = selectedSnapshot?.values?.get("steps")?.source
        ?.let { sourceLabelFor(it) }
    val detail = when {
        steps == null -> "N/D — dato non ancora arrivato"
        source != null -> "${fmtIntIT(steps)} passi · $source"
        else -> "${fmtIntIT(steps)} passi"
    }
    return OggiEvento(
        kind = OggiEventoKind.PASSI, timeLabel = null,
        title = "Passi", detail = detail,
        route = "passi", sortKey = Int.MAX_VALUE - 1,
    )
}

private fun sessioniEventi(input: OggiLineaInput): List<OggiEvento> =
    input.sessions.filter {
        it.sessionDate == input.diary.mealDate &&
            (it.status == SessionStatus.COMPLETED || it.status == SessionStatus.ACTIVE)
    }.map { s ->
        val startMin = minutesOfInstantRome(s.startedAt)
        // Lotto 902 (E89/T6-33): la durata viene dalla derivazione
        // UNICA del dettaglio seduta (Duration.between sugli istanti
        // pieni) — mai dalla differenza dei minuti-del-giorno troncati,
        // che dava +1′ quando i secondi di inizio superano quelli di
        // fine (72′ in linea contro 71′ nel dettaglio, ricollaudo 1104).
        val durationMin = sessionDurationMinutes(s.startedAt, s.endedAt)
        val detailParts = mutableListOf<String>()
        if (s.status == SessionStatus.ACTIVE) detailParts += "in corso"
        else if (durationMin != null) detailParts += minutiLabelIT(durationMin)
        if (s.completedSets > 0) detailParts += "${s.completedSets} serie"
        if (detailParts.isEmpty()) detailParts += "seduta registrata"
        OggiEvento(
            kind = OggiEventoKind.SESSIONE,
            timeLabel = timeLabelRome(s.startedAt),
            title = s.planDayLabel?.let { "Pesi · $it" } ?: "Allenamento",
            detail = detailParts.joinToString(" · "),
            route = "allenamento",
            sortKey = startMin ?: 2_000,
        )
    }

private fun riepilogoEvento(input: OggiLineaInput): OggiEvento {
    if (input.isToday) {
        return OggiEvento(
            kind = OggiEventoKind.RIEPILOGO, timeLabel = "sera",
            title = "Riepilogo serale",
            detail = "Arriva a fine giornata: delta e totali del giorno",
            route = null, future = true, sortKey = Int.MAX_VALUE,
        )
    }
    val summary = input.summary
    val detail = if (summary == null) {
        "Totali del giorno non calcolabili"
    } else {
        val parts = mutableListOf("Assunte ${fmtIntIT(summary.intakeKcal)} kcal")
        if (summary.projectedKcal != null) {
            parts += "Consumo presunto ${fmtIntIT(summary.projectedKcal)} kcal"
            parts += "Delta ${fmtSignedKcal(summary.deltaKcal ?: 0.0)}"
        } else {
            parts += "Consumo presunto N/D"
        }
        parts += "Proteine ${fmtIntIT(summary.proteinG)}/${summary.proteinGoalG} g"
        parts.joinToString(" · ")
    }
    return OggiEvento(
        kind = OggiEventoKind.RIEPILOGO, timeLabel = "sera",
        title = "Riepilogo serale", detail = detail,
        route = null, future = false, sortKey = Int.MAX_VALUE,
    )
}

private fun emptyNoteFor(sorted: List<OggiEvento>, isToday: Boolean): String? = when {
    sorted.isEmpty() && isToday -> OGGI_EMPTY_NOTE
    sorted.isEmpty() && !isToday -> OGGI_PAST_EMPTY_NOTE
    isToday && sorted.all {
        it.kind == OggiEventoKind.SVEGLIA || it.kind == OggiEventoKind.PESATA
    } -> OGGI_EMPTY_NOTE
    else -> null
}

fun buildOggiLinea(input: OggiLineaInput): OggiLineaState {
    val events = mutableListOf<OggiEvento>()
    svegliaEvento(input)?.let { events += it }
    pesataEvento(input)?.let { events += it }
    events += pastiEventi(input.diary)
    events += sessioniEventi(input)
    val sorted = events.sortedBy { it.sortKey }
    val nowLabel = if (input.isToday && input.nowMinutesOfDay != null)
        "ADESSO · %02d:%02d".format(input.nowMinutesOfDay / 60, input.nowMinutesOfDay % 60) else null
    return OggiLineaState(
        events = sorted + passiEvento(input.selectedSnapshot) + riepilogoEvento(input),
        showNowMarker = input.isToday,
        nowLabel = nowLabel,
        emptyNote = emptyNoteFor(sorted, input.isToday),
        isToday = input.isToday,
        dateIso = input.diary.mealDate,
    )
}

private fun romeDateOfEpochSec(sec: Long): String =
    Instant.ofEpochSecond(sec).atZone(ROME).toLocalDate().toString()

private fun hhmmRomeOfEpochSec(sec: Long): String {
    val local = Instant.ofEpochSecond(sec).atZone(ROME)
    return "%02d:%02d".format(local.hour, local.minute)
}

/**
 * Lotto 956 (C4): fonde nella linea le attivita' CARDIO/CAMMINATA del
 * registro sessioni (MergedSession, riconciliazione EVO+Fitbit dei
 * lotti 908 e seguenti — merge INVARIATO, qui si consuma soltanto)
 * del giorno della linea. I MergedSession PESI restano fuori: le
 * sedute Pesi sono gia' in linea dalle Room (niente doppioni, come
 * nei lotti 908/955). Cablaggio in MainActivity (schema lotto 955):
 * HomeAssembler non vede il registro sessioni.
 */
fun withOggiActivities(linea: OggiLineaState, closed: List<MergedSession>): OggiLineaState {
    val activities = closed.filter {
        (it.type == ManualSessionType.CARDIO || it.type == ManualSessionType.CAMMINATA) &&
            romeDateOfEpochSec(it.startSec) == linea.dateIso
    }
    if (activities.isEmpty()) return linea
    val nuovi = activities.map { m ->
        val localStart = Instant.ofEpochSecond(m.startSec).atZone(ROME)
        val startMin = localStart.hour * 60 + localStart.minute
        val reconciled = "AUTOMATICA" in m.sources
        OggiEvento(
            kind = OggiEventoKind.SESSIONE,
            timeLabel = hhmmRomeOfEpochSec(m.startSec),
            title = if (m.type == ManualSessionType.CARDIO) "Cardio" else "Camminata",
            detail = "${minutiLabelIT((m.durationSec / 60).toInt())} · " +
                if (reconciled) "riconciliata EVO+Fitbit" else "registrata in app (EVO)",
            route = "allenamento",
            sortKey = startMin,
        )
    }
    val body = linea.events.filter { it.kind != OggiEventoKind.RIEPILOGO }
    val riepilogo = linea.events.filter { it.kind == OggiEventoKind.RIEPILOGO }
    val merged = (body + nuovi).sortedBy { it.sortKey }
    val dayEvents = merged.filter { it.kind != OggiEventoKind.PASSI }
    return linea.copy(
        events = merged + riepilogo,
        emptyNote = emptyNoteFor(dayEvents, linea.isToday),
    )
}
