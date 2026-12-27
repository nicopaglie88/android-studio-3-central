package it.evoluzione.evo4.ui.detail

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.home.fmtDurationMin
import it.evoluzione.evo4.ui.home.fmtIntIT
import it.evoluzione.evo4.ui.home.fmtSignedDecIT
import it.evoluzione.evo4.ui.home.fmtSignedKcal
import it.evoluzione.evo4.ui.home.sourceLabelFor
import java.time.LocalDate

/**
 * Logica pura delle schermate di dettaglio (tocco sulle card Home) — nessuna
 * dipendenza Compose/Android, verificabile su host. Stesse regole oneste
 * della Home (SPEC-HOME §3): un giorno senza dato è "N/D", mai uno zero
 * inventato; il delta giornaliero esiste solo con pasti E presunto del motore (lotto 696, E45: mai col totale Google come fabbisogno);
 * la fonte dei passi è quella del record, senza ora inventata.
 */
enum class DetailKind(val route: String, val title: String) {
    PASSI("passi", "Passi"),
    CORPO("corpo", "Corpo e recupero"),
    DIARIO("diario", "Diario di oggi"),
    ANDAMENTO("andamento", "Andamento 7 giorni");

    companion object {
        fun fromRoute(route: String): DetailKind? = entries.firstOrNull { it.route == route }
    }
}

data class DetailRow(val label: String, val value: String, val note: String? = null)

data class DetailState(
    val kind: DetailKind,
    val title: String,
    val header: String,
    val rows: List<DetailRow>,
    /** Testo mostrato quando non c'è nessuna riga: stato vuoto onesto. */
    val emptyText: String?,
)

data class DetailInput(
    val today: DaySnapshot,
    val diary: DayDiary,
    /** Snapshot dei 7 giorni che finiscono oggi, qualsiasi ordine. */
    val weekSnapshots: List<DaySnapshot>,
    /** Diari indicizzati per data per i giorni della settimana. */
    val weekDiaries: Map<String, DayDiary>,
    /** Tutte le pesate locali (date, kg), crescenti per data. */
    val weightHistory: List<Pair<String, Double>>,
    /**
     * Lotto 696 (E45): profilo per il presunto del motore energia
     * (stessa fonte della Home/Diario). Null = presunto non calcolabile
     * e delta N/D onesto: il totale Google NON torna fabbisogno.
     */
    val profileHeightCm: Int? = null,
    val profileBirthYear: Int? = null,
    val profileSex: String? = null,
)

fun buildDetail(kind: DetailKind, input: DetailInput): DetailState = when (kind) {
    DetailKind.PASSI -> passiDetail(input)
    DetailKind.CORPO -> corpoDetail(input)
    DetailKind.DIARIO -> diarioDetail(input)
    DetailKind.ANDAMENTO -> andamentoDetail(input)
}

/** Ultimi 7 giorni (oggi incluso), dal più recente: passi o N/D, con fonte. */
private fun passiDetail(input: DetailInput): DetailState {
    val todayDate = LocalDate.parse(input.today.recordDate)
    val byDate = input.weekSnapshots.associateBy { it.recordDate }
    val rows = (0..6).map { back ->
        val date = todayDate.minusDays(back.toLong())
        val snap = byDate[date.toString()]
        val steps = snap?.steps
        if (snap == null || steps == null) {
            DetailRow(date.toString(), "N/D", "nessun dato passi")
        } else {
            val src = snap.values["steps"]?.source?.let { sourceLabelFor(it) }
            val trainingParts = listOfNotNull(
                snap.cardioTrainingMin?.takeIf { it > 0 }?.let { "cardio ${fmtDurationMin(it)}" },
                snap.strengthTrainingMin?.takeIf { it > 0 }?.let { "forza ${fmtDurationMin(it)}" },
            )
            val noteParts = listOfNotNull(src?.let { "Fonte $it" }) + trainingParts
            DetailRow(date.toString(), fmtIntIT(steps),
                if (noteParts.isEmpty()) null else noteParts.joinToString(" · "))
        }
    }
    val todaySteps = input.today.steps
    val header = if (todaySteps != null) "Oggi ${fmtIntIT(todaySteps)} passi" else "Passi di oggi N/D"
    return DetailState(DetailKind.PASSI, DetailKind.PASSI.title, header, rows, null)
}

/** Storico pesate (dalla più recente, con variazione sulla precedente) + sonno di oggi. */
private fun corpoDetail(input: DetailInput): DetailState {
    val rows = mutableListOf<DetailRow>()
    val desc = input.weightHistory.asReversed()
    desc.forEachIndexed { i, (date, kg) ->
        val prev = desc.getOrNull(i + 1)?.second
        val note = prev?.let { "variazione ${fmtSignedDecIT(kg - it)} kg sulla pesata precedente" }
        rows += DetailRow(date, "${fmtDecIT(kg)} kg", note)
    }
    input.today.value("sleep_duration_min")?.let { sleep ->
        rows += DetailRow(input.today.recordDate, "Sonno ${fmtDurationMin(sleep)}", "notte scorsa, fonte Health Connect")
    }
    val header = desc.firstOrNull()?.let { "Ultima pesata ${fmtDecIT(it.second)} kg · ${it.first}" }
        ?: "Nessuna pesata registrata"
    return DetailState(DetailKind.CORPO, DetailKind.CORPO.title, header, rows,
        if (rows.isEmpty()) "Nessuna pesata e nessun dato di recupero: collega una fonte o registra una misura" else null)
}

/** Pasti di oggi con voci: totale in testata, una riga per pasto e per voce. */
private fun diarioDetail(input: DetailInput): DetailState {
    val rows = mutableListOf<DetailRow>()
    for (meal in input.diary.meals) {
        rows += DetailRow(meal.mealType, "${fmtIntIT(meal.totalCaloriesKcal)} kcal",
            "P ${fmtIntIT(meal.totalProteinG)}g · C ${fmtIntIT(meal.totalCarbohydrateG)}g · G ${fmtIntIT(meal.totalFatG)}g")
        for (item in meal.items) {
            rows += DetailRow("· ${item.foodName}",
                item.caloriesKcal?.let { "${fmtIntIT(it)} kcal" } ?: "kcal N/D",
                item.quantity?.let { q -> "${fmtDecIT(q)} ${item.quantityUnit ?: ""}".trim() })
        }
    }
    val header = if (input.diary.meals.isEmpty()) "Nessun pasto oggi"
        else "Oggi ${fmtIntIT(input.diary.totalCaloriesKcal)} kcal · ${input.diary.meals.size} pasti"
    return DetailState(DetailKind.DIARIO, DetailKind.DIARIO.title, header, rows,
        if (rows.isEmpty()) "Nessun pasto registrato oggi" else null)
}

/** 7 giorni: delta solo dove calcolabile (pasti + presunto motore), minuti di allenamento. */
private fun andamentoDetail(input: DetailInput): DetailState {
    val todayDate = LocalDate.parse(input.today.recordDate)
    val byDate = input.weekSnapshots.associateBy { it.recordDate }
    val deltas = mutableListOf<Double>()
    val rows = (0..6).map { back ->
        val date = todayDate.minusDays(back.toLong())
        val snap = byDate[date.toString()]
        // Lotto 696 (E45): il confronto e' col PRESUNTO del motore
        // (I-DAT-05, stesso motore di Dashboard e Diario), mai col
        // totale Google: peso = ultima pesata fino a quel giorno,
        // attive HC + sessioni, totale solo ripiego coerente interno
        // al motore. Profilo o fonti assenti = delta non calcolabile.
        val req = if (snap != null) {
            val weight = input.weightHistory.lastOrNull { it.first <= date.toString() }?.second
            it.evoluzione.evo4.ui.home.computeEnergyBalanceWithExercise(
                weightKg = weight,
                heightCm = input.profileHeightCm, birthYear = input.profileBirthYear,
                sex = input.profileSex, referenceIso = date.toString(),
                nowMinutesOfDay = 1440,
                activeKcal = snap.value("active_calories_kcal"),
                exerciseKcal = snap.value("exercise_calories_kcal"),
                totalKcal = snap.value("total_calories_kcal"),
            )?.projectedKcal
        } else null
        val dayDiary = input.weekDiaries[date.toString()]
        val delta = if (snap != null && req != null && dayDiary != null && dayDiary.meals.isNotEmpty()) {
            (dayDiary.totalCaloriesKcal - req).also { deltas += it }
        } else null
        val trainingMin = ((snap?.cardioTrainingMin ?: 0.0) + (snap?.strengthTrainingMin ?: 0.0))
        val note = when {
            snap == null -> "nessun dato"
            delta == null -> "delta non calcolabile (pasti o presunto motore mancanti)"
            else -> null
        }
        DetailRow(date.toString(),
            if (delta != null) fmtSignedKcal(delta) else "N/D",
            listOfNotNull(note, if (trainingMin > 0) "allenamento ${fmtDurationMin(trainingMin)}" else null)
                .joinToString(" · ").ifEmpty { null })
    }
    val workouts = input.weekSnapshots.count {
        ((it.cardioTrainingMin ?: 0.0) + (it.strengthTrainingMin ?: 0.0)) > 0.0
    }
    val header = "Delta medio ${if (deltas.isEmpty()) "—" else fmtSignedKcal(deltas.average())} · $workouts/7 allenamenti"
    return DetailState(DetailKind.ANDAMENTO, DetailKind.ANDAMENTO.title, header, rows, null)
}
