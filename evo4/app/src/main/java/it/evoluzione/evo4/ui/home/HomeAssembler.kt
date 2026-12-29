package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.ui.impostazioni.EvoSettings
import it.evoluzione.evo4.ui.impostazioni.buildGoalsProgress
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Assemblatore puro della Home: dai dati locali REALI (Room, via EvoRepository)
 * agli input di [buildHome]. Nessuna dipendenza Android/Compose: verificabile
 * su host. Regole oneste (SPEC-HOME §3):
 * - fabbisogno del giorno = presunto del motore energia (lotto 699,
 *   E45: BMR Mifflin + attive efficaci HC+sessioni, totale solo
 *   ripiego coerente interno al motore); motore non calcolabile =
 *   fabbisogno null, mai il totale Google travestito da fabbisogno;
 * - delta settimanale solo per i giorni con SIA pasti registrati SIA
 *   presunto del motore (lotto 697, E45: mai il totale Google come
 *   fabbisogno storico; peso = ultima pesata <= data, profilo da
 *   settings, totale solo ripiego coerente interno al motore):
 *   un giorno senza pasti non è un delta di −fabbisogno, è un dato mancante;
 * - allenamenti settimana = giorni con minuti cardio o strength > 0;
 * - fonte passi = source del record steps di oggi, tradotta per l'utente;
 *   ora della fonte: non è nei dati locali → null (la card la omette);
 * - pesata: l'ultima disponibile anche fuori settimana (card Corpo, con stale),
 *   ma il trend usa solo le pesate della settimana.
 */
data class HomeWeekInput(
    val today: DaySnapshot,
    val diary: DayDiary,
    /** Snapshot dei 7 giorni che finiscono oggi (inclusa oggi), qualsiasi ordine. */
    val weekSnapshots: List<DaySnapshot>,
    /** Diari indicizzati per data, almeno per i giorni della settimana. */
    val weekDiaries: Map<String, DayDiary>,
    /** Tutte le pesate locali (date, kg), crescenti per data. */
    val weightHistory: List<Pair<String, Double>>,
    val hasAnyPlan: Boolean,
    val inProgressWorkout: String?,
    val sync: SyncStripState,
    /** Obiettivi personali locali (Impostazioni); default dichiarati se mai salvati. */
    val settings: EvoSettings = EvoSettings(),
    /**
     * Storico per l'analisi del mattino (passo 348): snapshot dei 35
     * giorni che finiscono oggi e diari indicizzati per data; vuoti =
     * analisi calcolata sulla sola settimana (baseline insufficiente
     * dichiarata dalla logica, mai inventata).
     */
    val historySnapshots: List<DaySnapshot> = emptyList(),
    val historyDiaries: Map<String, DayDiary> = emptyMap(),
    /**
     * Lotto 508: snapshot per la sezione CORPO sull'intera finestra
     * storica reale (da ottobre 2026, la stessa scaricata dal lotto
     * 507), separati dallo storico di 35 giorni dell'analisi del
     * mattino. La regola di Nicola vuole in CORPO SEMPRE l'ultimo
     * valore reale per metrica: con la sola finestra di 35 giorni,
     * un ultimo set BIA piu' vecchio tornerebbe «N/D» pur essendo
     * nello store locale. Vuoti = la dashboard usa lo storico
     * ordinario (comportamento precedente, mai valori inventati).
     */
    val bodySnapshots: List<DaySnapshot> = emptyList(),
    /**
     * Navigazione per data (passo 468): giorno scelto in Home; null o
     * oggi = vista di oggi. Per un altro giorno il ViewModel passa
     * anche snapshot e diario di quel giorno esatto, cosi' valori e
     * LED si riferiscono al giorno scelto.
     */
    val selectedIso: String? = null,
    val selectedSnapshot: DaySnapshot? = null,
    val selectedDiary: DayDiary? = null,
    /** Minuti da mezzanotte (lotto 493): per il BMR pro-rata in Home. */
    val nowMinutesOfDay: Int? = null,
    /**
     * Lotto 527: scheda attiva e sedute locali per la proposta di
     * giornata in «Prossima azione» (PlanDayChoiceLogic). Null/vuote =
     * nessuna proposta (comportamento precedente, mai inventata).
     */
    val activePlan: it.evoluzione.evo4.data.model.WorkoutPlanRecord? = null,
    val planSessions: List<it.evoluzione.evo4.data.model.WorkoutSessionRecord> = emptyList(),
)

fun sourceLabelFor(source: String): String = when (source) {
    // Lotto 786 (E58, quadro C.5): mai il codice grezzo in facciata —
    // «google_health» si leggeva tale e quale in Oggi (chat 4/chat 6).
    "google_health" -> "Google Health"
    "fitbit" -> "Fitbit Air"
    "health_connect" -> "Health Connect"
    "zepp" -> "Zepp"
    else -> source
}

fun assembleHome(input: HomeWeekInput): HomeState {
    val todayIso = input.today.recordDate
    val todayDate = LocalDate.parse(todayIso)
    val weekStart = todayDate.minusDays(6)

    // Lotto 699 (E45 residuo b): fabbisogno di oggi = presunto del
    // motore (I-DAT-05, stesso motore di Dashboard/Diario/Andamento),
    // mai il totale Google. Peso = ultima pesata <= oggi; minuti =
    // quelli passati dal ViewModel (rilevazione in corso) o giorno
    // intero se assenti; totale solo ripiego coerente interno.
    val requirement = computeEnergyBalanceWithExercise(
        weightKg = input.weightHistory.lastOrNull { it.first <= todayIso }?.second,
        heightCm = input.settings.heightCm, birthYear = input.settings.birthYear,
        sex = input.settings.sex, referenceIso = todayIso,
        nowMinutesOfDay = input.nowMinutesOfDay ?: 1440,
        activeKcal = input.today.value("active_calories_kcal"),
        exerciseKcal = input.today.value("exercise_calories_kcal"),
        totalKcal = input.today.value("total_calories_kcal"),
    )?.projectedKcal

    val weekDeltas = input.weekSnapshots.mapNotNull { snap ->
        // Lotto 697 (E45): fabbisogno storico = presunto del motore
        // (I-DAT-05, stesso motore di Dashboard/Diario/Andamento),
        // mai il totale Google: giorno intero (1440 min), peso =
        // ultima pesata fino a quel giorno, profilo dalle settings.
        // Motore non calcolabile = giorno fuori dai delta (onesto).
        val weight = input.weightHistory.lastOrNull { it.first <= snap.recordDate }?.second
        val req = computeEnergyBalanceWithExercise(
            weightKg = weight,
            heightCm = input.settings.heightCm, birthYear = input.settings.birthYear,
            sex = input.settings.sex, referenceIso = snap.recordDate,
            nowMinutesOfDay = 1440,
            activeKcal = snap.value("active_calories_kcal"),
            exerciseKcal = snap.value("exercise_calories_kcal"),
            totalKcal = snap.value("total_calories_kcal"),
        )?.projectedKcal ?: return@mapNotNull null
        val dayDiary = input.weekDiaries[snap.recordDate] ?: return@mapNotNull null
        // Lotto 788 (E60): segno unico I-DAT-05 = presunto − assunte.
        if (dayDiary.meals.isEmpty()) null else req - dayDiary.totalCaloriesKcal
    }
    val weekWorkouts = input.weekSnapshots.count { snap ->
        ((snap.cardioTrainingMin ?: 0.0) + (snap.strengthTrainingMin ?: 0.0)) > 0.0
    }

    val latestWeight = input.weightHistory.lastOrNull()
    val daysSinceWeight = latestWeight?.let {
        ChronoUnit.DAYS.between(LocalDate.parse(it.first), todayDate).toInt()
    }
    val weekWeights = input.weightHistory.filter {
        val d = LocalDate.parse(it.first)
        !d.isBefore(weekStart) && !d.isAfter(todayDate)
    }
    // Card Corpo: se in settimana non c'è pesata ma ne esiste una più vecchia,
    // mostra quella (stale) invece di "Nessuna pesata".
    val bodyWeights = if (weekWeights.isNotEmpty()) weekWeights
        else latestWeight?.let { listOf(it) } ?: emptyList()

    val stepsRecord = input.today.values["steps"]
    // Lotto 527: proposta di giornata dalla scheda attiva — giorno
    // della settimana dichiarato o rotazione dall'ultima completata.
    // Il consiglio non vincola: la scelta resta di Nicola (lotto 528).
    val proposedDay = input.activePlan?.let { plan ->
        it.evoluzione.evo4.ui.allenamento.PlanDayChoiceLogic.proposedDay(plan, input.planSessions, todayIso)
    }
    val base = buildHome(
        today = input.today,
        diary = input.diary,
        sync = input.sync,
        nextAction = NextActionInput(
            inProgressWorkout = input.inProgressWorkout,
            todayWorkout = proposedDay?.let { day -> "${input.activePlan!!.name} · ${day.label}" },
            todayWorkoutMeta = proposedDay?.let { day ->
                it.evoluzione.evo4.ui.allenamento.PlanDayChoiceLogic.theoreticalSummary(day)
            },
            todayPlanId = input.activePlan?.id,
            todayPlanDayPosition = proposedDay?.position,
            planHasNoDays = input.activePlan != null && input.activePlan.days.isEmpty(),
            hasAnyPlan = input.hasAnyPlan,
            daysSinceWeight = daysSinceWeight,
            // Lotto 519: testi «oggi» solo se il giorno mostrato e' oggi.
            viewingPastDay = input.selectedIso != null && input.selectedIso != todayIso,
            selectedDayLabel = input.selectedIso?.takeIf { it != todayIso }?.let { iso ->
                runCatching {
                    java.time.LocalDate.parse(iso).format(
                        java.time.format.DateTimeFormatter.ofPattern("EEE d MMM yyyy", java.util.Locale.ITALIAN))
                }.getOrNull()
            },
        ),
        requirementKcal = requirement,
        stepsSourceLabel = stepsRecord?.let { sourceLabelFor(it.source) },
        stepsSourceTime = null,
        weightHistory = bodyWeights,
        weightDateLabel = latestWeight?.first,
        weightStale = (daysSinceWeight ?: 0) > 0,
        weekDeltas = weekDeltas,
        weekWorkouts = weekWorkouts,
        goalsLines = buildGoalsProgress(
            settings = input.settings,
            stepsToday = input.today.steps,
            weekWorkouts = weekWorkouts,
            latestWeightKg = latestWeight?.second,
        ).lines,
        // P1-17 (passo 112): obiettivo kcal = fabbisogno dichiarato
        // (requirement, dal lotto 699 = presunto del motore, E45).
        // Obiettivo proteine:
        // EvoSettings non lo prevede e nessun'altra fonte dichiarata
        // esiste -> null esplicito, barra proteine dichiarata non
        // calcolabile in Home, mai un default inventato.
        proteinTargetG = null,
    )
    // Trend §2.7: sparkline allineata ai 7 giorni (buchi = giorni senza pesata),
    // calcolata sullo storico COMPLETO, non sulle sole pesate della card Corpo.
    val spark = buildWeekSparkline(todayDate, input.weightHistory)
    val trend = when (val t = base.trend) {
        is TrendState.Ready -> {
            val weightPart = if (spark.available && spark.direction != null)
                "peso ${spark.direction} ${fmtDecIT(kotlin.math.abs(spark.deltaKg ?: 0.0))} kg · " else ""
            val summary = if (weightPart.isEmpty()) t.summary
                else t.summary.replace("Andamento 7 giorni: ", "Andamento 7 giorni: $weightPart")
            t.copy(summary = summary, weights = spark.slots.map { it.kg },
                sparkline = if (spark.available) spark else null)
        }
        is TrendState.Insufficient ->
            if (spark.available) TrendState.Ready(
                "Andamento 7 giorni: peso ${spark.direction} ${fmtDecIT(kotlin.math.abs(spark.deltaKg ?: 0.0))} kg · delta medio — · $weekWorkouts/7 allenamenti",
                spark.slots.map { it.kg }, spark)
            else t
    }
    // Analisi del mattino (passo 348): baseline 28 giorni dallo storico
    // passato dal ViewModel; senza storico, la sola settimana (la logica
    // dichiara l'insufficienza, nessun verdetto inventato).
    val morningSnapshots = if (input.historySnapshots.isNotEmpty()) input.historySnapshots else input.weekSnapshots
    val morningDiaries = if (input.historyDiaries.isNotEmpty()) input.historyDiaries else input.weekDiaries
    val morning = buildMorningAnalysis(morningSnapshots, morningDiaries, todayIso,
        profileHeightCm = input.settings.heightCm,
        profileBirthYear = input.settings.birthYear,
        profileSex = input.settings.sex)
    // Dashboard stile EVO 2.0 (passi 467-468): vista di oggi = ultimo
    // dato reale disponibile nello storico passato (35 giorni dal
    // ViewModel); vista di un altro giorno (navigazione per data) =
    // valori e LED del giorno scelto. La Home mostra SOLO questa,
    // analisi e trend restano calcolati per il dettaglio/Evoluzione.
    // Lotto 508: per la dashboard, lo storico CORPO completo (da
    // ottobre 2026) si fonde con quello ordinario per data; a parita'
    // di data vince lo snapshot ordinario (stesso store, stessa riga).
    // L'analisi del mattino continua a usare SOLO morningSnapshots.
    val dashHistory = (input.bodySnapshots + morningSnapshots.ifEmpty { input.weekSnapshots })
        .associateBy { it.recordDate }.values.toList()
    val selectedIso = input.selectedIso?.takeIf { it != todayIso }
    val dashboard = if (selectedIso == null) {
        buildDashboard(
            history = dashHistory,
            todayIso = todayIso,
            diary = input.diary,
            requirementKcal = requirement,
            heightCm = input.settings.heightCm,
            birthYear = input.settings.birthYear,
            sex = input.settings.sex,
            nowMinutesOfDay = input.nowMinutesOfDay,
            proteinGoalG = input.settings.proteinGoalG,
            carbsGoalG = input.settings.carbsGoalG,
            fatGoalG = input.settings.fatGoalG,
            // Lotto 847 (E78): sedute locali -> righe dettaglio Dashboard.
            daySessions = input.planSessions,
            // Lotto 869 (K6): obiettivo passi vero dalle Impostazioni.
            stepGoal = input.settings.stepGoal,
        )
    } else {
        val selSnap = input.selectedSnapshot
            ?: dashHistory.firstOrNull { it.recordDate == selectedIso }
        val selHistory = if (selSnap != null && dashHistory.none { it.recordDate == selectedIso })
            dashHistory + selSnap else dashHistory
        buildDashboard(
            history = selHistory,
            todayIso = todayIso,
            diary = input.selectedDiary ?: input.historyDiaries[selectedIso]
                ?: DayDiary(selectedIso, emptyList()),
            // Lotto 699 (E45 residuo b): anche per il giorno
            // selezionato il ripiego obiettivo e' il presunto del
            // motore a giorno intero sullo snapshot di quel giorno
            // (peso = ultima pesata <= data), mai il suo totale.
            requirementKcal = selSnap?.let { sel ->
                computeEnergyBalanceWithExercise(
                    weightKg = input.weightHistory.lastOrNull { it.first <= selectedIso }?.second,
                    heightCm = input.settings.heightCm, birthYear = input.settings.birthYear,
                    sex = input.settings.sex, referenceIso = selectedIso,
                    nowMinutesOfDay = 1440,
                    activeKcal = sel.value("active_calories_kcal"),
                    exerciseKcal = sel.value("exercise_calories_kcal"),
                    totalKcal = sel.value("total_calories_kcal"),
                )?.projectedKcal
            },
            selectedIso = selectedIso,
            // Lotto 847 (E78): righe dettaglio anche per il giorno scelto.
            daySessions = input.planSessions,
            // Lotto 869 (K6): obiettivo passi vero dalle Impostazioni.
            stepGoal = input.settings.stepGoal,
        )
    }
    // Lotto 900 (E87): linea del giorno per la vista Oggi — eventi del
    // SOLO giorno in vista (snapshot/diary/sedute di quel giorno), col
    // riepilogo unico (lotto 885) costruito sul presunto di quel giorno
    // (oggi: requirement; giorno passato: ricalcolo a giorno intero
    // sullo snapshot scelto, stessa formula della Dashboard).
    val lineaSnapshot = if (selectedIso == null) input.today else input.selectedSnapshot
        ?: dashHistory.firstOrNull { it.recordDate == selectedIso }
    val lineaDiary = if (selectedIso == null) input.diary
        else input.selectedDiary ?: input.historyDiaries[selectedIso] ?: DayDiary(selectedIso, emptyList())
    val lineaProjected = if (selectedIso == null) requirement else lineaSnapshot?.let { sel ->
        computeEnergyBalanceWithExercise(
            weightKg = input.weightHistory.lastOrNull { it.first <= selectedIso }?.second,
            heightCm = input.settings.heightCm, birthYear = input.settings.birthYear,
            sex = input.settings.sex, referenceIso = selectedIso,
            nowMinutesOfDay = 1440,
            activeKcal = sel.value("active_calories_kcal"),
            exerciseKcal = sel.value("exercise_calories_kcal"),
            totalKcal = sel.value("total_calories_kcal"),
        )?.projectedKcal
    }
    val lineaSummary = buildDaySummary(
        intakeKcal = lineaDiary.totalCaloriesKcal,
        projectedKcal = lineaProjected,
        macros = MacroValues(lineaDiary.totalProteinG, lineaDiary.totalCarbohydrateG, lineaDiary.totalFatG),
        goals = MacroGoals(input.settings.proteinGoalG, input.settings.carbsGoalG, input.settings.fatGoalG),
    )
    val oggiLinea = buildOggiLinea(
        OggiLineaInput(
            selectedSnapshot = lineaSnapshot,
            diary = lineaDiary,
            sessions = input.planSessions,
            summary = lineaSummary,
            isToday = selectedIso == null,
            nowMinutesOfDay = input.nowMinutesOfDay,
        ),
    )
    return base.copy(trend = trend, morning = morning, dashboard = dashboard, oggiLinea = oggiLinea)
}
