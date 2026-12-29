package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.diario.MEAL_TYPES
import it.evoluzione.evo4.ui.diario.mealTypeLabel
import java.time.Instant
import java.time.ZoneId

/**
 * Lotto 900 (E87, scheda n. 6): logica pura della vista «Oggi» come
 * LINEA DEL GIORNO (mockup chat 4 39/40/41). Oggi e' l'indice del
 * giorno in ordine di ora; i numeri di sintesi stanno nella Dashboard.
 *
 * Regole di onesta' sugli orari (lotto 899 + fronte E88):
 * - le sedute locali hanno startedAt vero: ora mostrata (Europe/Rome);
 * - i pasti si ordinano con createdAt (istante di REGISTRAZIONE alla
 *   fonte) ma l'ora NON viene mai mostrata: non e' l'ora del pasto;
 * - sveglia e pesata non hanno orario nel modello app finche' E88
 *   (lato server) non chiude: riga senza ora, in testa alla giornata
 *   per posizione convenzionale dichiarata, mai un'ora inventata.
 *
 * Il Riepilogo serale usa SOLO il riepilogo unico del giorno
 * (DayNutritionSummary, lotto 885): Delta = presunte − assunte.
 */
enum class OggiEventoKind { SVEGLIA, PESATA, PASTO, SESSIONE, RIEPILOGO }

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

fun buildOggiLinea(
    selectedSnapshot: DaySnapshot?,
    diary: DayDiary,
    sessions: List<WorkoutSessionRecord>,
    summary: DayNutritionSummary?,
    isToday: Boolean,
    nowMinutesOfDay: Int?,
): OggiLineaState {
    val events = mutableListOf<OggiEvento>()

    // Sveglia: durata del sonno del giorno in vista, senza ora (E88).
    val sleepMin = selectedSnapshot?.value("sleep_duration_min")
    if (sleepMin != null && sleepMin > 0.0) {
        events += OggiEvento(
            kind = OggiEventoKind.SVEGLIA, timeLabel = null,
            title = "Sveglia", detail = "Sonno ${fmtDurationMin(sleepMin)}",
            route = "andamento", sortKey = -2,
        )
    }
    // Pesata: solo il peso del giorno esatto (I-DAS-02), senza ora (E88).
    val weight = selectedSnapshot?.value("weight_kg")
    if (weight != null) {
        val source = selectedSnapshot.values["weight_kg"]?.source
            ?.let { sourceLabelFor(it) }
        events += OggiEvento(
            kind = OggiEventoKind.PESATA, timeLabel = null,
            title = "Pesata",
            detail = if (source != null) "${fmtDecIT(weight)} kg · $source" else "${fmtDecIT(weight)} kg",
            route = "misura", sortKey = -1,
        )
    }
    // Pasti: ordine da createdAt (registrazione) se presente, altrimenti
    // ordine canonico dei pasti; l'ora NON si mostra mai.
    diary.meals.forEach { meal ->
        val canonical = MEAL_TYPES.indexOfFirst { it.first == meal.mealType }
        val sort = minutesOfInstantRome(meal.createdAt)
            ?: (1_000 + (if (canonical >= 0) canonical else 99) * 10)
        events += OggiEvento(
            kind = OggiEventoKind.PASTO, timeLabel = null,
            title = mealTypeLabel(meal.mealType),
            detail = "${fmtIntIT(meal.totalCaloriesKcal)} kcal",
            route = "diario", sortKey = sort,
        )
    }
    // Sedute locali del giorno: ora vera da startedAt.
    sessions.filter {
        it.sessionDate == diary.mealDate &&
            (it.status == SessionStatus.COMPLETED || it.status == SessionStatus.ACTIVE)
    }.forEach { s ->
        val startMin = minutesOfInstantRome(s.startedAt)
        val endMin = minutesOfInstantRome(s.endedAt)
        val durationMin = if (startMin != null && endMin != null && endMin > startMin) endMin - startMin else null
        val detailParts = mutableListOf<String>()
        if (s.status == SessionStatus.ACTIVE) detailParts += "in corso"
        else if (durationMin != null) detailParts += "$durationMin minuti"
        if (s.completedSets > 0) detailParts += "${s.completedSets} serie"
        if (detailParts.isEmpty()) detailParts += "seduta registrata"
        events += OggiEvento(
            kind = OggiEventoKind.SESSIONE,
            timeLabel = timeLabelRome(s.startedAt),
            title = s.planDayLabel?.let { "Pesi · $it" } ?: "Allenamento",
            detail = detailParts.joinToString(" · "),
            route = "allenamento",
            sortKey = startMin ?: 2_000,
        )
    }

    val sorted = events.sortedBy { it.sortKey }

    // Riepilogo serale: oggi = unico evento futuro (segnaposto grigio);
    // giorno passato = chiusura coi totali del riepilogo unico.
    val riepilogo = if (isToday) {
        OggiEvento(
            kind = OggiEventoKind.RIEPILOGO, timeLabel = "sera",
            title = "Riepilogo serale",
            detail = "Arriva a fine giornata: delta e totali del giorno",
            route = null, future = true, sortKey = Int.MAX_VALUE,
        )
    } else {
        val detail = if (summary == null) {
            "Totali del giorno non calcolabili"
        } else {
            val parts = mutableListOf("Assunte ${fmtIntIT(summary.intakeKcal)} kcal")
            if (summary.projectedKcal != null) {
                parts += "Obiettivo ${fmtIntIT(summary.projectedKcal)} kcal"
                parts += "Delta ${fmtSignedKcal(summary.deltaKcal ?: 0.0)}"
            } else {
                parts += "Obiettivo N/D"
            }
            parts += "Proteine ${fmtIntIT(summary.proteinG)}/${summary.proteinGoalG} g"
            parts.joinToString(" · ")
        }
        OggiEvento(
            kind = OggiEventoKind.RIEPILOGO, timeLabel = "sera",
            title = "Riepilogo serale", detail = detail,
            route = null, future = false, sortKey = Int.MAX_VALUE,
        )
    }

    val emptyNote = when {
        sorted.isEmpty() && isToday -> OGGI_EMPTY_NOTE
        sorted.isEmpty() && !isToday -> OGGI_PAST_EMPTY_NOTE
        isToday && sorted.all { it.kind == OggiEventoKind.SVEGLIA || it.kind == OggiEventoKind.PESATA } -> OGGI_EMPTY_NOTE
        else -> null
    }
    val nowLabel = if (isToday && nowMinutesOfDay != null)
        "ADESSO · %02d:%02d".format(nowMinutesOfDay / 60, nowMinutesOfDay % 60) else null

    return OggiLineaState(
        events = sorted + riepilogo,
        showNowMarker = isToday,
        nowLabel = nowLabel,
        emptyNote = emptyNote,
        isToday = isToday,
    )
}
