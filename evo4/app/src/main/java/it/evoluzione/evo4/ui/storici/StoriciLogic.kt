package it.evoluzione.evo4.ui.storici

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.diario.mealTypeLabel
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.MergedSession
import it.evoluzione.evo4.ui.sessioni.hhmmRome
import it.evoluzione.evo4.ui.home.fmtIntIT
import it.evoluzione.evo4.ui.home.fmtSignedDecIT
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Logica pura della sezione «Storici» (SPEC-HOME §2.8, voce di Altro):
 * storico misure, pasti e allenamenti dai soli dati locali.
 * Regole oneste (SPEC §3): un giorno senza pesata non compare nelle misure
 * (mai uno zero inventato); i pasti compaiono solo se registrati; negli
 * allenamenti compaiono solo le sedute COMPLETED — bozze e sedute in corso
 * non sono storico. Ordine sempre dal piu' recente.
 */
data class StoriciRow(
    val label: String, val value: String, val note: String? = null,
    /** Lotto 811 (E72): id del record sorgente; solo le righe seduta lo portano. */
    val id: String? = null,
    /** Lotto 811 (E72): true solo per le sedute — tap prolungato + conferma = cancellazione. */
    val deletable: Boolean = false,
    /** Lotto 835 (E77): data ISO della riga, per la divisione per data. */
    val dateIso: String? = null,
    /** Lotto 835 (E77): etichetta breve senza data (la data fa da intestazione di gruppo). */
    val groupLabel: String? = null,
)

/** Lotto 835 (E77): gruppo di righe Storici di una stessa data. */
data class StoriciDateGroup(val dateIso: String, val title: String, val rows: List<StoriciRow>)

/**
 * Lotto 835 (E77 voce 1, appunti Nicola 2026-12-28 08:23): righe
 * divise per data — gruppi in ordine di data decrescente; dentro la
 * data, ordine delle sezioni (Misure, Pasti, Allenamenti) e ordine
 * delle righe invariati. Righe senza data restano fuori dai gruppi
 * (in buildStorici ogni riga porta la sua data).
 */
fun storiciDateGroups(sections: List<StoriciSection>): List<StoriciDateGroup> =
    sections.flatMap { it.rows }.filter { it.dateIso != null }
        .groupBy { it.dateIso!! }
        .entries.sortedByDescending { it.key }
        .map { (date, rows) -> StoriciDateGroup(date, storiciDateIT(date), rows) }

/**
 * Lotto 811 (E72/T6-23): durata della seduta da startedAt/endedAt ISO
 * («durata 45 min» / «durata 1 h 05 min»); orari assenti, non ISO o
 * durata non positiva = null (mai una durata inventata). Le kcal
 * della seduta NON sono registrate nel modello: non compaiono.
 */
fun sessionDurationText(startedAt: String?, endedAt: String?): String? {
    if (startedAt == null || endedAt == null) return null
    val start = runCatching { java.time.Instant.parse(startedAt) }.getOrNull() ?: return null
    val end = runCatching { java.time.Instant.parse(endedAt) }.getOrNull() ?: return null
    val minutes = java.time.Duration.between(start, end).toMinutes()
    if (minutes <= 0) return null
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "durata $h h ${m.toString().padStart(2, '0')} min" else "durata $m min"
}

data class StoriciSection(val title: String, val rows: List<StoriciRow>, val emptyText: String)

data class StoriciUiState(
    val headerText: String,
    val sections: List<StoriciSection>,
    /** Lotto 835 (E77): stessa informazione delle sezioni, divisa per data. */
    val dateGroups: List<StoriciDateGroup> = emptyList(),
    /** Lotto 955 (C2, scheda n. 26): giorni con allenamenti (Pesi +
     *  attivita' del registro) per la vista «Tutti gli allenamenti». */
    val workoutDays: List<WorkoutDay> = emptyList(),
    /** Lotto 955: apertura dell'analisi di una seduta attivita' —
     *  NELLO STATO, non come parametro di StoriciScreen (schema lotti
     *  909/954: la firma della schermata non cambia). */
    val onOpenActivity: ((MergedSession) -> Unit)? = null,
    /** Lotto 976 (scheda n. 30, E113): cancellazione di una seduta
     *  attività registrata (pressione lunga + conferma sulle righe
     *  merged di «Tutti gli allenamenti») — NELLO STATO, stesso
     *  schema di onOpenActivity (la firma di StoriciScreen non cambia). */
    val onDeleteActivity: ((MergedSession) -> Unit)? = null,
) {
    val totalRows: Int get() = sections.sumOf { it.rows.size }
}

/**
 * Lotto 955 (C2, scheda n. 26): riga della vista «Tutti gli
 * allenamenti» — una seduta Pesi completata (sessionId: tap =
 * dettaglio esistente) o una seduta Cardio/Camminata del registro
 * sessioni (merged: tap = sua analisi esistente).
 */
data class WorkoutDayRow(
    val kindLabel: String,
    val title: String,
    val detailText: String,
    val sessionId: String? = null,
    val merged: MergedSession? = null,
    /** Inizio (epoch sec) per l'ordine dentro il giorno; null = in coda. */
    val startSec: Long? = null,
)

/** Lotto 955: un giorno con almeno un allenamento registrato. */
data class WorkoutDay(val dateIso: String, val title: String, val rows: List<WorkoutDayRow>)

private fun workoutRomeDateOf(sec: Long): String =
    java.time.Instant.ofEpochSecond(sec)
        .atZone(java.time.ZoneId.of("Europe/Rome"))
        .toLocalDate().toString()

private fun pesiWorkoutRow(s: WorkoutSessionRecord): WorkoutDayRow {
    val duration = sessionDurationText(s.startedAt, s.endedAt)
    val detail = "${s.completedSets}/${s.totalSets} serie completate" +
        (duration?.let { " · $it" } ?: "") + " · volume ${fmtIntIT(s.totalVolumeKg)} kg"
    val startSec = s.startedAt?.let { runCatching { java.time.Instant.parse(it).epochSecond }.getOrNull() }
    return WorkoutDayRow("Pesi", s.planDayLabel ?: "Seduta libera", detail,
        sessionId = s.id, startSec = startSec)
}

private fun activityWorkoutRow(m: MergedSession): WorkoutDayRow {
    val title = if (m.type == ManualSessionType.CARDIO) "Cardio" else "Camminata"
    return WorkoutDayRow(title, title,
        "${m.durationSec / 60}′ · ${hhmmRome(m.startSec)}–${hhmmRome(m.endSec)}",
        merged = m, startSec = m.startSec)
}

private fun workoutDayOf(dateIso: String, rows: List<WorkoutDayRow>): WorkoutDay =
    WorkoutDay(dateIso, storiciDateIT(dateIso),
        rows.sortedWith(compareBy<WorkoutDayRow> { it.startSec ?: Long.MAX_VALUE }))

/**
 * Lotto 955: giorni con allenamenti da ENTRAMBE le fonti vere —
 * sedute Pesi COMPLETED (Room) e sedute Cardio/Camminata del
 * registro sessioni fuso (i MergedSession PESI restano fuori: le
 * Pesi hanno la loro derivazione Room, niente doppioni — lotto 908).
 * Date decrescenti; nessun giorno senza allenamenti viene inventato.
 */
fun buildWorkoutDays(
    sessions: List<WorkoutSessionRecord>,
    closed: List<MergedSession>,
): List<WorkoutDay> {
    val byDate = mutableMapOf<String, MutableList<WorkoutDayRow>>()
    sessions.filter { it.status == SessionStatus.COMPLETED }
        .forEach { byDate.getOrPut(it.sessionDate) { mutableListOf() } += pesiWorkoutRow(it) }
    closed.filter { it.type == ManualSessionType.CARDIO || it.type == ManualSessionType.CAMMINATA }
        .forEach { byDate.getOrPut(workoutRomeDateOf(it.startSec)) { mutableListOf() } += activityWorkoutRow(it) }
    return byDate.entries.sortedByDescending { it.key }.map { (date, rows) -> workoutDayOf(date, rows) }
}

/**
 * Lotto 955: fonde le attivita' del registro sessioni nei giorni
 * Pesi gia' derivati (cablaggio MainActivity: StoriciViewModel non
 * vede il registro, che vive nel ManualSessionViewModel).
 */
fun withActivityWorkouts(days: List<WorkoutDay>, closed: List<MergedSession>): List<WorkoutDay> {
    val activities = closed.filter {
        it.type == ManualSessionType.CARDIO || it.type == ManualSessionType.CAMMINATA }
    if (activities.isEmpty()) return days
    val byDate = days.associate { it.dateIso to it.rows.toMutableList() }.toMutableMap()
    activities.forEach {
        byDate.getOrPut(workoutRomeDateOf(it.startSec)) { mutableListOf() } += activityWorkoutRow(it) }
    return byDate.entries.sortedByDescending { it.key }.map { (date, rows) -> workoutDayOf(date, rows) }
}

/** Lotto 955: giorno per data ISO, o null se quel giorno non ha allenamenti. */
fun workoutDayFor(days: List<WorkoutDay>, dateIso: String): WorkoutDay? =
    days.firstOrNull { it.dateIso == dateIso }

/** Lotto 955: data CON allenamenti precedente (piu' vecchia) di [currentIso]; null all'estremo. */
fun olderWorkoutDate(days: List<WorkoutDay>, currentIso: String): String? {
    val i = days.indexOfFirst { it.dateIso == currentIso }
    return if (i >= 0 && i < days.lastIndex) days[i + 1].dateIso else null
}

/** Lotto 955: data CON allenamenti successiva (piu' recente) di [currentIso]; null all'estremo. */
fun newerWorkoutDate(days: List<WorkoutDay>, currentIso: String): String? {
    val i = days.indexOfFirst { it.dateIso == currentIso }
    return if (i > 0) days[i - 1].dateIso else null
}

/**
 * Copertura dello storico locale (lotto 572): «dal <data piu' vecchia>
 * al <data piu' recente>» sulle date ISO reali presenti; un solo
 * giorno = «del <data>»; nessuna data = null (nessuna copertura da
 * dichiarare). Date non ISO vengono ignorate, mai mostrate grezze.
 */
/** Data ISO → formato italiano «dom 27 dic 2026» (stesso pattern di Home); non ISO = testo invariato, mai inventato (E52/C.7). */
fun storiciDateIT(iso: String): String =
    runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM uuuu", Locale.ITALIAN)) }
        .getOrDefault(iso)

fun storiciCoverageText(dates: List<String>): String? {
    val valid = dates.filter { runCatching { java.time.LocalDate.parse(it) }.isSuccess }.sorted()
    if (valid.isEmpty()) return null
    return if (valid.first() == valid.last()) "del ${storiciDateIT(valid.first())}"
    else "dal ${storiciDateIT(valid.first())} al ${storiciDateIT(valid.last())}"
}

fun buildStorici(
    snapshots: List<DaySnapshot>,
    diariesByDate: Map<String, DayDiary>,
    sessions: List<WorkoutSessionRecord>,
    /** Lotto 955: sedute chiuse del registro sessioni (default vuoto:
     *  StoriciViewModel deriva i soli giorni Pesi; le attivita' le
     *  fonde MainActivity con withActivityWorkouts). */
    closedMerged: List<MergedSession> = emptyList(),
): StoriciUiState {
    // Misure: solo giorni con pesata reale, desc, variazione sulla pesata precedente.
    val weights = snapshots
        .mapNotNull { snap -> snap.value("weight_kg")?.let { snap.recordDate to it } }
        .distinctBy { it.first }
        .sortedByDescending { it.first }
    val misureRows = weights.mapIndexed { i, (date, kg) ->
        val prev = weights.getOrNull(i + 1)?.second
        StoriciRow(storiciDateIT(date), "${fmtDecIT(kg)} kg",
            prev?.let { "variazione ${fmtSignedDecIT(kg - it)} kg sulla pesata precedente" },
            dateIso = date, groupLabel = "Peso")
    }

    // Pasti: solo pasti con almeno una voce (T6-07/E52: un pasto vuoto non e'
    // storico), data desc; a parita' di data, ordine del diario.
    val mealRows = diariesByDate.values
        .flatMap { it.meals }
        .filter { it.items.isNotEmpty() }
        .sortedByDescending { it.mealDate }
        .map { meal ->
            StoriciRow("${storiciDateIT(meal.mealDate)} · ${mealTypeLabel(meal.mealType)}", "${fmtIntIT(meal.totalCaloriesKcal)} kcal",
                "P ${fmtIntIT(meal.totalProteinG)}g · C ${fmtIntIT(meal.totalCarbohydrateG)}g · G ${fmtIntIT(meal.totalFatG)}g · ${meal.items.size} voci",
                dateIso = meal.mealDate, groupLabel = mealTypeLabel(meal.mealType))
        }

    // Allenamenti: solo sedute completate, data desc. Lotto 811
    // (E72): riga con id + cancellabile (tap prolungato in UI) e
    // durata in nota quando gli orari ISO esistono (T6-23).
    val workoutRows = sessions
        .filter { it.status == SessionStatus.COMPLETED }
        .sortedByDescending { it.sessionDate }
        .map { s ->
            val duration = sessionDurationText(s.startedAt, s.endedAt)
            StoriciRow("${storiciDateIT(s.sessionDate)} · ${s.planDayLabel ?: "Seduta libera"}",
                "volume ${fmtIntIT(s.totalVolumeKg)} kg",
                "${s.completedSets}/${s.totalSets} serie completate" +
                    (duration?.let { " · $it" } ?: ""),
                id = s.id, deletable = true,
                dateIso = s.sessionDate, groupLabel = s.planDayLabel ?: "Seduta libera")
        }

    // Copertura temporale dichiarata (lotto 572, audit A12): lo storico
    // LOCALE puo' coprire meno giorni dell'archivio sul server (da
    // ottobre 2026); la testata dice da quando a quando arrivano i dati
    // presenti sul telefono, mai una copertura presunta.
    val allDates = weights.map { it.first } +
        diariesByDate.values.flatMap { d -> d.meals.map { it.mealDate } } +
        sessions.filter { it.status == SessionStatus.COMPLETED }.map { it.sessionDate }
    val coverageText = storiciCoverageText(allDates)
    val headerText = when {
        misureRows.isEmpty() && mealRows.isEmpty() && workoutRows.isEmpty() ->
            "Nessuno storico ancora presente su questo dispositivo"
        else ->
            "Storico locale: ${weights.size} pesate · ${mealRows.size} pasti · ${workoutRows.size} allenamenti completati" +
                (coverageText?.let { " · $it" } ?: "")
    }
    val sections = listOf(
        StoriciSection("Misure", misureRows, "Nessuna pesata registrata"),
        StoriciSection("Pasti", mealRows, "Nessun pasto registrato"),
        StoriciSection("Allenamenti", workoutRows, "Nessun allenamento completato"),
    )
    return StoriciUiState(headerText, sections, storiciDateGroups(sections),
        workoutDays = buildWorkoutDays(sessions, closedMerged))
}
