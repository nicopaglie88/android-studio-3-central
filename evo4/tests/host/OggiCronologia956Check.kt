import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.sessioni.*
import java.io.File

/**
 * Lotto 956 (sezione C4, scheda n. 28): Oggi, sistema cronologico
 * completo — pasti a orari fissi solo se registrati, Pesi all'ora
 * vera, Cardio del registro riconciliato in linea, voce Passi sempre
 * in fondo col tap sul dettaglio esistente, ingressi orari veri per
 * sveglia/pesata (null finche' la fonte non li porta: mai inventati).
 * Scritto PRIMA dell'implementazione (rosso atteso).
 */
fun merged956(type: ManualSessionType, start: Long, end: Long, sources: Set<String> = setOf("MANUALE")) =
    MergedSession(
        type = type, startSec = start, endSec = end, sources = sources,
        verdict = MatchVerdict.NON_RILEVATA, coverage = 0.0, divergenceNote = null,
        effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))

fun meal956(id: String, type: String, createdAt: String?, kcal: Double): FoodMealRecord =
    FoodMealRecord(
        backendId = id, mealDate = "2026-12-29", mealType = type, source = "chat",
        externalRequestId = null,
        items = listOf(FoodItemRecord("alimento", 100.0, "g", kcal, 10.0, 20.0, 5.0, null, null)),
        createdAt = createdAt,
    )

fun main() {
    val snap = DaySnapshot.from(
        listOf(
            DailyValueRecord("sleep_duration_min", "2026-12-29", 420.0, null, "google_health"),
            DailyValueRecord("weight_kg", "2026-12-29", 88.8, null, "zepp"),
            DailyValueRecord("steps", "2026-12-29", 12345.0, null, "google_health"),
        ), "2026-12-29",
    )
    // Cena registrata PRIMA della Colazione: l'ordine in linea segue
    // gli ORARI FISSI C4, non il createdAt.
    val diary = DayDiary(
        "2026-12-29",
        listOf(
            meal956("mD", "dinner", "2026-12-29T05:10:00Z", 700.0),
            meal956("mB", "breakfast", "2026-12-29T05:55:00Z", 520.0),
        ),
    )
    val session = WorkoutSessionRecord(
        id = "s1", planId = "p1", planDayPosition = 0, planDayLabel = "Giorno A",
        sessionDate = "2026-12-29", startedAt = "2026-12-29T06:02:00Z", endedAt = "2026-12-29T07:03:00Z",
        status = SessionStatus.COMPLETED, notes = null,
    )
    val summary = buildDaySummary(1220.0, 3000.0, MacroValues(120.0, 180.0, 50.0), MacroGoals())
    val linea = buildOggiLinea(OggiLineaInput(snap, diary, listOf(session), summary, isToday = true, nowMinutesOfDay = 900))
    val titles = linea.events.map { it.title }
    check(linea.dateIso == "2026-12-29") { "dateIso della linea: ${linea.dateIso}" }
    // Pasti a orari fissi C4: etichetta fissa (NON il createdAt) e ordine fisso.
    val colazione = linea.events.first { it.title == "Colazione" }
    check(colazione.timeLabel == "06:30") { "Colazione all'orario fisso 06:30, non 06:55 di registrazione: ${colazione.timeLabel}" }
    val cena = linea.events.first { it.title == "Cena" }
    check(cena.timeLabel == "19:00") { "Cena all'orario fisso 19:00: ${cena.timeLabel}" }
    check(titles.indexOf("Colazione") < titles.indexOf("Cena")) { "ordine per orario fisso, non per registrazione: $titles" }
    check(mealFixedTimeLabel("postworkout") == "10:00" && mealFixedTimeLabel("lunch") == "13:30" &&
        mealFixedTimeLabel("snack") == "16:00" && mealFixedTimeLabel("prenanna") == "21:00") { "tabella orari fissi C4 completa" }
    check(mealFixedTimeLabel("brunch") == null) { "tipo ignoto: nessun orario inventato" }
    // Solo i pasti registrati compaiono: niente righe vuote per gli assenti.
    check(linea.events.count { it.kind == OggiEventoKind.PASTO } == 2) { "solo i 2 pasti registrati: $titles" }
    // Pesi all'orario vero di registrazione (invariato).
    val pesi = linea.events.first { it.kind == OggiEventoKind.SESSIONE }
    check(pesi.timeLabel == "07:02") { "Pesi all'ora vera Europe/Rome: ${pesi.timeLabel}" }
    // Sveglia/pesata SENZA istante alla fonte: nessuna ora (mai inventata), in testa.
    val sveglia = linea.events.first { it.kind == OggiEventoKind.SVEGLIA }
    check(sveglia.timeLabel == null && titles.first() == "Sveglia") { "sveglia senza ora finche' E88 non la porta: $titles" }
    val pesata = linea.events.first { it.kind == OggiEventoKind.PESATA }
    check(pesata.timeLabel == null) { "pesata senza ora finche' la fonte non la porta" }
    // Con gli istanti veri passati in ingresso, le ore compaiono e ordinano.
    val withTimes = buildOggiLinea(
        OggiLineaInput(snap, diary, listOf(session), summary, isToday = true, nowMinutesOfDay = 900,
            wakeTimeIso = "2026-12-29T05:15:00Z", weightTimeIso = "2026-12-29T05:20:00Z"))
    val sv2 = withTimes.events.first { it.kind == OggiEventoKind.SVEGLIA }
    check(sv2.timeLabel == "06:15") { "sveglia all'orario di risveglio vero: ${sv2.timeLabel}" }
    val pe2 = withTimes.events.first { it.kind == OggiEventoKind.PESATA }
    check(pe2.timeLabel == "06:20") { "pesata al suo orario vero: ${pe2.timeLabel}" }
    val t2 = withTimes.events.map { it.title }
    check(t2.indexOf("Sveglia") < t2.indexOf("Pesata") && t2.indexOf("Pesata") < t2.indexOf("Colazione")) {
        "ordine per ora vera 06:15 < 06:20 < 06:30: $t2" }
    // Voce Passi: SEMPRE presente, ultima prima del Riepilogo, tap -> dettaglio passi.
    val passi = linea.events.first { it.kind == OggiEventoKind.PASSI }
    check(passi.detail.contains("12.345")) { "passi del giorno nella voce: ${passi.detail}" }
    check(passi.route == "passi") { "tap Passi -> superficie dettaglio esistente (route passi)" }
    check(titles.indexOf("Passi") == titles.lastIndex - 1 && titles.last() == "Riepilogo serale") {
        "Passi in fondo alla linea, prima del solo Riepilogo: $titles" }
    // Senza dato passi: voce presente con N/D dichiarato, mai un altro giorno.
    val noSteps = buildOggiLinea(OggiLineaInput(null, DayDiary("2026-12-29", emptyList()), emptyList(), null, isToday = true, nowMinutesOfDay = 600))
    val passiNd = noSteps.events.first { it.kind == OggiEventoKind.PASSI }
    check(passiNd.detail.contains("N/D")) { "passi senza dato = N/D dichiarato: ${passiNd.detail}" }
    // Cardio riconciliato in linea (fusione MainActivity, schema 955).
    val cardio = merged956(ManualSessionType.CARDIO, 1798525200, 1798527900, setOf("MANUALE", "AUTOMATICA"))
    val walkOtherDay = merged956(ManualSessionType.CAMMINATA, 1798438800, 1798442400)
    val pesiMerged = merged956(ManualSessionType.PESI, 1798535000, 1798538600)
    val fused = withOggiActivities(linea, listOf(walkOtherDay, pesiMerged, cardio))
    val ft = fused.events.map { it.title }
    val cardioEv = fused.events.first { it.title == "Cardio" }
    check(cardioEv.kind == OggiEventoKind.SESSIONE && cardioEv.timeLabel == "07:20") {
        "Cardio in linea all'ora vera di inizio: ${cardioEv.timeLabel}" }
    check(cardioEv.detail.contains("45") && cardioEv.detail.contains("EVO+Fitbit")) {
        "Cardio riconciliato EVO+Fitbit dichiarato: ${cardioEv.detail}" }
    check(cardioEv.route == "allenamento") { "tap Cardio -> Allenamento (sede analisi esistente)" }
    check(ft.count { it == "Camminata" } == 0) { "attivita' di un altro giorno fuori dalla linea" }
    check(fused.events.count { it.kind == OggiEventoKind.SESSIONE } == 2) { "Pesi Room + Cardio, PESI del registro escluso (niente doppioni): $ft" }
    check(ft.indexOf("Cardio") > ft.indexOf("Pesi · Giorno A") && ft.indexOf("Cardio") < ft.indexOf("Passi")) {
        "Cardio in ordine cronologico (07:20 dopo Pesi 07:02), Passi resta in fondo: $ft" }
    check(ft.last() == "Riepilogo serale") { "Riepilogo resta ultimo dopo la fusione: $ft" }
    // Giornata vuota + solo Cardio: la nota di vuoto cade.
    val fusedEmpty = withOggiActivities(noSteps, listOf(cardio))
    check(fusedEmpty.emptyNote == null && fusedEmpty.events.any { it.title == "Cardio" }) {
        "linea con solo Cardio: niente nota di giornata vuota" }
    check(withOggiActivities(linea, emptyList<MergedSession>()) == linea) { "senza registro la linea resta invariata" }
    // Cablaggio MainActivity.
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("withOggiActivities")) { "MainActivity non fonde le attivita' nella linea Oggi" }
    println("OggiCronologia956Check OK: orari fissi pasti, Pesi/Cardio ore vere, Passi in fondo, sveglia/pesata oneste")
}
