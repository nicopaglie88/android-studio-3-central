import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.sessioni.*
import it.evoluzione.evo4.ui.storici.*
import java.io.File

/**
 * Lotto 955 (sezione C2, scheda n. 26): vista «Tutti gli allenamenti»
 * per data in Storici — Pesi (Room, sole completate) + Cardio/
 * Camminata (registro sessioni) nello stesso giorno, navigazione con
 * frecce tra le date CON allenamenti. Scritto PRIMA (rosso atteso).
 */
fun merged955(type: ManualSessionType, start: Long, end: Long) = MergedSession(
    type = type, startSec = start, endSec = end, sources = setOf("MANUALE"),
    verdict = MatchVerdict.NON_RILEVATA, coverage = 0.0, divergenceNote = null,
    effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))

fun pesi955(id: String, date: String, label: String, status: SessionStatus = SessionStatus.COMPLETED) =
    WorkoutSessionRecord(id = id, planId = "p1", planDayPosition = 0, planDayLabel = label,
        sessionDate = date, startedAt = "${date}T07:00:00Z", endedAt = "${date}T08:00:00Z",
        status = status, notes = null)

fun main() {
    // 2026-12-29: Pesi 08:00-09:00 Rome + Cardio 07:20-08:05 Rome; 2026-12-27: solo Cardio.
    val cardio29 = merged955(ManualSessionType.CARDIO, 1798525200, 1798527900)
    val walk29 = merged955(ManualSessionType.CAMMINATA, 1798530000, 1798531800)
    val cardio27 = merged955(ManualSessionType.CARDIO, 1798353600, 1798356300)
    val pesiMerged = merged955(ManualSessionType.PESI, 1798535000, 1798538600)
    val sessions = listOf(
        pesi955("s29", "2026-12-29", "Giorno A"),
        pesi955("s27draft", "2026-12-27", "Giorno B", SessionStatus.DRAFT),
        pesi955("s25", "2026-12-25", "Giorno C"))
    val days = buildWorkoutDays(sessions, listOf(cardio27, walk29, cardio29, pesiMerged))
    check(days.map { it.dateIso } == listOf("2026-12-29", "2026-12-27", "2026-12-25")) {
        "giorni con allenamenti, date decrescenti, bozza esclusa: ${days.map { it.dateIso }}" }
    val d29 = days[0]
    check(d29.rows.map { it.kindLabel } == listOf("Cardio", "Pesi", "Camminata")) {
        "29/12: Cardio 07:20, Pesi 08:00, Camminata dopo — ordine per ora: ${d29.rows.map { it.kindLabel }}" }
    check(d29.rows[1].sessionId == "s29" && d29.rows[1].title == "Giorno A") { "riga Pesi con id e giornata" }
    check(d29.rows[0].merged === cardio29 && d29.rows[0].detailText.contains("45")) {
        "riga Cardio col merged vero e durata vera: ${d29.rows[0]}" }
    check(days[1].rows.size == 1 && days[1].rows[0].kindLabel == "Cardio") { "27/12 solo Cardio (bozza Pesi fuori)" }
    check(d29.title.contains("29")) { "titolo italiano del giorno: ${d29.title}" }
    // Navigazione: solo date con allenamenti, estremi onesti.
    check(olderWorkoutDate(days, "2026-12-29") == "2026-12-27") { "precedente da 29 = 27" }
    check(newerWorkoutDate(days, "2026-12-29") == null) { "29 e' il piu' recente: nessuna successiva" }
    check(olderWorkoutDate(days, "2026-12-25") == null) { "25 e' il piu' vecchio: nessuna precedente" }
    check(newerWorkoutDate(days, "2026-12-25") == "2026-12-27") { "successiva da 25 = 27" }
    check(workoutDayFor(days, "2026-12-27")?.dateIso == "2026-12-27") { "giorno per data" }
    check(workoutDayFor(days, "2026-12-26") == null) { "26 senza allenamenti = null onesto" }
    // Fusione nei giorni Pesi gia' derivati (cablaggio MainActivity).
    val pesiOnly = buildWorkoutDays(sessions, emptyList())
    val fused = withActivityWorkouts(pesiOnly, listOf(cardio27, cardio29))
    check(fused.map { it.dateIso } == listOf("2026-12-29", "2026-12-27", "2026-12-25")) {
        "fusione: il 27 nasce dalle attivita': ${fused.map { it.dateIso }}" }
    check(fused[0].rows.map { it.kindLabel } == listOf("Cardio", "Pesi")) { "fusione 29: Cardio+Pesi" }
    check(withActivityWorkouts(pesiOnly, emptyList()) == pesiOnly) { "senza attivita' i giorni restano quelli Pesi" }
    // buildStorici popola workoutDays (Pesi) e lo stato porta la callback.
    val st = buildStorici(emptyList(), emptyMap(), sessions)
    check(st.workoutDays.map { it.dateIso } == listOf("2026-12-29", "2026-12-25")) {
        "buildStorici: workoutDays Pesi: ${st.workoutDays.map { it.dateIso }}" }
    check(st.onOpenActivity == null) { "callback assente di default (StoriciViewModel invariato)" }
    check(buildWorkoutDays(emptyList(), emptyList()).isEmpty()) { "nessun dato = nessun giorno inventato" }
    // Cablaggio Screen/MainActivity.
    val scr = File("app/src/main/java/it/evoluzione/evo4/ui/storici/StoriciScreen.kt").readText()
    check(scr.contains("TuttiAllenamentiSection")) { "StoriciScreen senza la sezione Tutti gli allenamenti" }
    check(scr.contains("olderWorkoutDate") && scr.contains("newerWorkoutDate")) { "frecce non cablate nella sezione" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("withActivityWorkouts(currentStorici.workoutDays")) { "MainActivity non fonde le attivita' in Storici" }
    println("TuttiAllenamenti955Check OK: Pesi+Cardio per data, frecce tra date con allenamenti")
}
