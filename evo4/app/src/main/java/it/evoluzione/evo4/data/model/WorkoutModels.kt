package it.evoluzione.evo4.data.model

/**
 * Modello schede/sedute EVO 4.0, progettato da zero (verificato 2026-12-19:
 * nel backend NON esistono tabelle allenamento; in EVO 3.0 LAB la seduta era
 * solo bozza locale in memoria — WorkoutLedger/WorkoutDraft, max 7 giorni).
 *
 * Principi:
 * - offline-first: scheda e seduta nascono sul client con UUID generato dal
 *   client; lo stesso UUID e' la chiave di idempotenza per la futura sync
 *   (pattern gia' usato per i pasti: external_request_id);
 * - nessun riferimento a tabelle backend esistenti: la proposta di tabelle
 *   server sta in hidden_files/schede-sedute-design.md, da approvare prima
 *   di qualsiasi scrittura su Supabase;
 * - lo storico allenamento recuperabile dal backend resta solo nei minuti
 *   aggregati daily (cardio_training_min / strength_training_min).
 */
data class PlanExerciseRecord(
    val position: Int,
    val exerciseName: String,
    val targetSets: Int,
    /** Testo libero: permette range ("8-10") e note tipo "AMRAP". */
    val targetReps: String?,
    val targetWeightKg: Double?,
    val restSeconds: Int?,
    val notes: String?,
    /**
     * Lotto 889 (scheda n. 9, decisione principale 2026-12-29 07:32 —
     * via c): TRUE = il peso inserito e' quello del SINGOLO manubrio;
     * il volume dell'analisi conta il doppio. Il peso salvato nelle
     * serie non si raddoppia MAI: il x2 vive solo nel calcolo.
     * Lotto 994 (scheda n. 39): la semantica e' quella generale
     * dell'interruttore singolo/doppio — TRUE = peso PER LATO x2
     * (manubri, per gamba, cavo a un braccio), modificabile per
     * esercizio dall'editor schede (setExercisePerSide); il nome del
     * campo resta per persistenza invariata.
     */
    val singleDumbbell: Boolean = false,
)

/**
 * Lotto 889 (scheda n. 9): pre-attivazione del flag singolo-manubrio
 * per i tre esercizi a nome esplicito decisi dalla principale
 * (due manubri, nome che lo dichiara). NON copre: Rematore manubrio
 * (singolo, unilaterale) e gli esercizi da classificare da Nicola
 * (Curl su panca inclinata, Squat bulgaro) — per loro vale solo il
 * flag impostato sulla scheda.
 */
fun defaultSingleDumbbell(exerciseName: String): Boolean {
    val n = exerciseName.lowercase()
    // Lotto 905 (E83, classificazione di Nicola 2026-12-29 11:40):
    // «Curl su panca inclinata» = DUE manubri — il nome non contiene
    // «manubr», quindi la regola si valuta PRIMA del requisito sotto.
    // Squat bulgaro = multipower: nessuna regola (decisione di Nicola).
    if (n.contains("curl") && n.contains("panca inclinata")) return true
    if (!n.contains("manubr")) return false
    return n.contains("panca inclinata") || n.contains("panca piana") ||
        n.contains("alzate laterali")
}

/**
 * Lotto 979 (scheda n. 35, fronte E118, richiesta di Nicola
 * 2026-12-30 07:51): TRUE = il peso inserito e' inteso PER GAMBA.
 * Sede unica della regola, derivata dal NOME: nessuna persistenza
 * nuova (niente flag salvato, migrazioni o sync). Copre «Squat
 * bulgaro» ed eventuali varianti con «bulgaro» nel nome.
 * SEMANTICA VOLUME DICHIARATA: a differenza dei due manubri (due
 * carichi simultanei, x2 in [SessionExerciseRecord.volumeKg]), nel
 * bulgaro lavora UNA gamba alla volta con un unico carico: il
 * volume NON raddoppia (x1, invariato) e il dato salvato non
 * cambia — la regola e' solo semantica/visiva (marcatore «una
 * gamba» in seduta). Se in futuro serviranno altri esercizi
 * per-gamba, il flag alla sorgente sara' un lotto separato.
 */
fun defaultPerLeg(exerciseName: String): Boolean =
    exerciseName.lowercase().contains("bulgaro")

data class PlanDayRecord(
    val position: Int,
    /** Etichetta libera: "Giorno A", "Push", "Gambe"... */
    val label: String,
    val exercises: List<PlanExerciseRecord> = emptyList(),
)

/** Scheda (programma): insieme ordinato di giornate, ognuna con esercizi target. */
data class WorkoutPlanRecord(
    /** UUID generato dal client: PK locale e futura chiave di sync. */
    val id: String,
    val name: String,
    val notes: String?,
    val isActive: Boolean,
    val createdAt: String, // ISO instant
    val updatedAt: String, // ISO instant
    val days: List<PlanDayRecord> = emptyList(),
)

data class ExerciseSetRecord(
    val position: Int,
    val reps: Int?,
    val weightKg: Double?,
    val completed: Boolean,
    /** Sforzo percepito 1-10, opzionale. */
    val rpe: Double?,
)

data class SessionExerciseRecord(
    val position: Int,
    val exerciseName: String,
    val restSeconds: Int?,
    val notes: String?,
    val sets: List<ExerciseSetRecord> = emptyList(),
    /** Lotto 889 (scheda n. 9): ereditato dalla scheda — vedi [PlanExerciseRecord.singleDumbbell]. */
    val singleDumbbell: Boolean = false,
) {
    val completedSets: Int get() = sets.count { it.completed }
    /**
     * Volume = somma(reps x kg) sulle sole serie completate; col flag
     * singolo-manubrio il kg salvato e' per mano e il volume conta
     * il doppio (lotto 889, scheda n. 9).
     */
    val volumeKg: Double get() = sets.filter { it.completed }
        .sumOf { (it.reps ?: 0) * (it.weightKg ?: 0.0) } *
        (if (singleDumbbell) 2.0 else 1.0)
}

enum class SessionStatus { DRAFT, ACTIVE, COMPLETED }

/** Seduta: esecuzione (o bozza) di una giornata di scheda, o seduta libera. */
data class WorkoutSessionRecord(
    /** UUID generato dal client: PK locale e chiave di idempotenza sync. */
    val id: String,
    /** Null = seduta libera senza scheda. */
    val planId: String?,
    val planDayPosition: Int?,
    val planDayLabel: String?,
    val sessionDate: String, // ISO yyyy-MM-dd
    val startedAt: String?, // ISO instant
    val endedAt: String?, // ISO instant
    val status: SessionStatus,
    val notes: String?,
    val exercises: List<SessionExerciseRecord> = emptyList(),
    /**
     * Lotto 845 (E78): risultato presunte Pesi SALVATO alla chiusura
     * (metodo chat 5: calcolo alla chiusura e risultato salvato per
     * seduta). Null = mai calcolato (seduta aperta, o chiusura senza
     * durata/peso disponibili). Una volta salvato non si ricalcola:
     * il dettaglio mostra [presunteTesto] anche se il peso cambia.
     */
    val presunteKcal: Double? = null,
    val presunteTesto: String? = null,
) {
    /** Chiave di dedup verso il server: per le sedute create dal client coincide con id. */
    val externalRequestId: String get() = id
    val totalVolumeKg: Double get() = exercises.sumOf { it.volumeKg }
    val completedSets: Int get() = exercises.sumOf { it.completedSets }
    val totalSets: Int get() = exercises.sumOf { it.sets.size }

    companion object {
        /** Regola ereditata da EVO 3.0 LAB (WorkoutDraft): bozza protetta max 7 giorni. */
        const val DRAFT_MAX_AGE_DAYS: Int = 7

        /** Bozza scaduta se DRAFT e sessionDate precede (today - DRAFT_MAX_AGE_DAYS). */
        fun isDraftExpired(session: WorkoutSessionRecord, todayIsoDate: String): Boolean {
            if (session.status != SessionStatus.DRAFT) return false
            val limit = java.time.LocalDate.parse(todayIsoDate).minusDays(DRAFT_MAX_AGE_DAYS.toLong())
            return java.time.LocalDate.parse(session.sessionDate).isBefore(limit)
        }

        /** Seduta vuota a partire da una giornata di scheda: target copiati come serie da completare. */
        fun fromPlanDay(
            id: String, plan: WorkoutPlanRecord, day: PlanDayRecord,
            sessionDate: String, startedAt: String?,
        ): WorkoutSessionRecord = WorkoutSessionRecord(
            id = id, planId = plan.id, planDayPosition = day.position, planDayLabel = day.label,
            sessionDate = sessionDate, startedAt = startedAt, endedAt = null,
            status = SessionStatus.ACTIVE, notes = null,
            exercises = day.exercises.map { pe ->
                SessionExerciseRecord(
                    position = pe.position, exerciseName = pe.exerciseName,
                    restSeconds = pe.restSeconds, notes = pe.notes,
                    singleDumbbell = pe.singleDumbbell || defaultSingleDumbbell(pe.exerciseName),
                    sets = (0 until pe.targetSets).map { s ->
                        ExerciseSetRecord(
                            position = s,
                            reps = pe.targetReps?.substringBefore('-')?.trim()?.toIntOrNull(),
                            weightKg = pe.targetWeightKg, completed = false, rpe = null,
                        )
                    },
                )
            },
        )
    }
}
