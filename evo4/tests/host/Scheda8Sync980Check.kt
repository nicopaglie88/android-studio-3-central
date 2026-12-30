import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.sync.WorkoutPullLogic
import it.evoluzione.evo4.data.sync.SessionResultsSyncLogic
import it.evoluzione.evo4.data.sync.WorkoutSyncLogic

// Lotto 980 (scheda n. 8 punto C + scheda n. 37): i risultati E78 salvati
// in locale alla chiusura devono (a) entrare nel payload di sync verso
// workout_sessions (colonne presunte + campi strutturati derivati, NULL
// onesti) e (b) tornare in locale dal pull dopo reinstallazione.
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    // Seduta Pesi chiusa con presunte MET: volume 2 serie x 10 rep x 50 kg
    // = 1000 kg; durata vera 07:00-08:00Z = 60 min; densita' 1000/60.
    val pesi = WorkoutSessionRecord(
        id = "11111111-1111-1111-1111-111111111111", planId = null,
        planDayPosition = null, planDayLabel = null, sessionDate = "2026-12-30",
        startedAt = "2026-12-30T07:00:00Z", endedAt = "2026-12-30T08:00:00Z",
        status = SessionStatus.COMPLETED, notes = null,
        exercises = listOf(
            SessionExerciseRecord(
                position = 0, exerciseName = "Squat", restSeconds = null, notes = null,
                sets = listOf(
                    ExerciseSetRecord(0, 10, 50.0, true, null),
                    ExerciseSetRecord(1, 10, 50.0, true, null),
                ),
            ),
        ),
        presunteKcal = 305.4,
        presunteTesto = "Calorie presunte (MET · 3,5): ~305 kcal · presunte ±30%",
    )
    val pesiRow = WorkoutSyncLogic.sessionRows(pesi).first { it.first == "workout_sessions" }.second
    ck(pesiRow.contains("\"presunte_kcal\":305.4"), "push Pesi: presunte_kcal nel payload: $pesiRow")
    ck(pesiRow.contains("\"presunte_metodo\":\"MET\""), "push Pesi: metodo MET derivato dal testo")
    ck(pesiRow.contains("\"volume_kg\":1000"), "push Pesi: volume_kg dai set: $pesiRow")
    ck(pesiRow.contains("\"densita_kg_min\":16.666"), "push Pesi: densita = volume/durata")
    ck(pesiRow.contains("\"trimp_au\":null"), "push Pesi: TRIMP null onesto (mai sui Pesi)")
    ck(pesiRow.contains("\"copertura_fc\":null"), "push Pesi: copertura null onesto (non salvata in app)")

    // Seduta Cardio chiusa con presunte Keytel + TRIMP nel testo.
    val cardio = pesi.copy(
        id = "22222222-2222-2222-2222-222222222222", exercises = emptyList(),
        presunteKcal = 640.0,
        presunteTesto = "Calorie presunte (Keytel): ~640 kcal · presunte ±30% · Sforzo TRIMP: 85 AU",
    )
    val cardioRow = WorkoutSyncLogic.sessionRows(cardio).first { it.first == "workout_sessions" }.second
    ck(cardioRow.contains("\"presunte_metodo\":\"Keytel\""), "push Cardio: metodo Keytel")
    ck(cardioRow.contains("\"trimp_au\":85"), "push Cardio: TRIMP estratto dal testo: $cardioRow")
    ck(cardioRow.contains("\"volume_kg\":null"), "push Cardio: volume null senza set (mai 0)")

    // Ripiego Fitbit dichiarato nel testo.
    ck(SessionResultsSyncLogic.presunteMetodoFromTesto("Calorie: ~500 kcal · stima Fitbit (copertura FC insufficiente)") == "Fitbit", "metodo Fitbit dal testo ripiego")
    ck(SessionResultsSyncLogic.presunteMetodoFromTesto(null) == null, "metodo null senza testo")
    ck(SessionResultsSyncLogic.presunteMetodoFromTesto("testo libero") == null, "metodo null su testo non riconosciuto")
    ck(SessionResultsSyncLogic.trimpAuFromTesto("nessun trimp qui") == null, "TRIMP null se assente")

    // Seduta senza risultato salvato: tutti i campi presunte null onesti.
    val vuota = pesi.copy(presunteKcal = null, presunteTesto = null)
    val vuotaRow = WorkoutSyncLogic.sessionRows(vuota).first { it.first == "workout_sessions" }.second
    ck(vuotaRow.contains("\"presunte_kcal\":null") && vuotaRow.contains("\"presunte_testo\":null") && vuotaRow.contains("\"presunte_metodo\":null"), "push senza risultato: null onesti")

    // Pull: la riga server con le colonne punto C ricostruisce il record
    // con presunteKcal/presunteTesto (criterio 7 scheda n. 8).
    val bodies = mapOf(
        "workout_plans" to "[]",
        "workout_plan_days" to "[]",
        "workout_plan_exercises" to "[]",
        "workout_sessions" to """[{"id":"11111111-1111-1111-1111-111111111111","plan_id":null,"plan_day_position":null,"plan_day_label":null,"session_date":"2026-12-30","started_at":"2026-12-30T07:00:00Z","ended_at":"2026-12-30T08:00:00Z","status":"COMPLETED","notes":null,"external_request_id":"11111111-1111-1111-1111-111111111111","presunte_kcal":305.4,"presunte_testo":"Calorie presunte (MET · 3,5): ~305 kcal · presunte ±30%","presunte_metodo":"MET","volume_kg":1000.0}]""",
        "workout_session_exercises" to "[]",
        "workout_sets" to "[]",
    )
    val pulled = WorkoutPullLogic.assemble(bodies)
    ck(pulled != null && pulled.sessions.size == 1, "pull: una seduta ricostruita")
    val s = pulled!!.sessions[0]
    ck(s.presunteKcal == 305.4, "pull: presunteKcal ripristinate: ${s.presunteKcal}")
    ck(s.presunteTesto?.startsWith("Calorie presunte (MET") == true, "pull: presunteTesto ripristinato")

    println("Scheda8Sync980Check OK")
}
