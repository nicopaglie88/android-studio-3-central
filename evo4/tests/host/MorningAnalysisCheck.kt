import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import java.time.LocalDate

/** Verifica host analisi del mattino (passo 348): baseline 28 giorni, segnali, carico, energia, onesta'. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    fun meal(id: String, date: String, kcal: Double) = FoodMealRecord(id, date, "lunch", "app",
        externalRequestId = null, items = listOf(FoodItemRecord("Voce", null, null, kcal, 0.0, 0.0, 0.0, null, null)))

    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)
    fun history(todayResting: Double, todayHrv: Double, todaySleep: Double, days: Int = 35): Pair<List<DaySnapshot>, Map<String, DayDiary>> {
        val snaps = ArrayList<DaySnapshot>()
        val diaries = HashMap<String, DayDiary>()
        for (back in days - 1 downTo 1) {
            val d = todayDate.minusDays(back.toLong()).toString()
            snaps.add(snap(d, "resting_hr_bpm" to 60.0, "hrv_ms" to 50.0, "sleep_duration_min" to 420.0,
                "cardio_training_min" to 60.0, "total_calories_kcal" to 2500.0, "weight_kg" to 82.0))
            diaries[d] = DayDiary(d, listOf(meal("m$back", d, 2300.0)))
        }
        snaps.add(snap(todayIso, "resting_hr_bpm" to todayResting, "hrv_ms" to todayHrv, "sleep_duration_min" to todaySleep))
        diaries[todayIso] = DayDiary(todayIso, emptyList())
        return snaps to diaries
    }

    // 1) Giornata in linea con la baseline: PRONTO, carico equilibrato, energia -200.
    // Lotto 698 (E45): profilo esplicito; presunto da ripiego a giorno
    // intero = totale 2500 (BMR 1691,25 <= totale) -> delta +200 col segno unico (lotto 788).
    val (s1, d1) = history(60.0, 50.0, 420.0)
    val a1 = buildMorningAnalysis(s1, d1, todayIso,
        profileHeightCm = 169, profileBirthYear = 1988, profileSex = "M")
    check(a1.verdict == MorningVerdict.PRONTO) { "atteso PRONTO, ottenuto ${a1.verdict}: ${a1.statusText}" }
    check(a1.loadRatio != null && kotlin.math.abs(a1.loadRatio!! - 1.0) < 0.001) { "rapporto carico atteso 1.0: ${a1.loadText}" }
    check(a1.loadText.contains("equilibrato")) { a1.loadText }
    check(a1.energyAvgDeltaKcal != null && kotlin.math.abs(a1.energyAvgDeltaKcal!! - 200.0) < 0.001) { "energia attesa +200 (segno unico lotto 788): ${a1.energyText}" }
    // 1b) Senza profilo (lotto 698): energia NON calcolabile onesta,
    // il totale presente NON basta piu' come fabbisogno.
    val a1b = buildMorningAnalysis(s1, d1, todayIso)
    check(a1b.energyAvgDeltaKcal == null && a1b.energyText.contains("NON calcolabile")) { "energia senza profilo: ${a1b.energyText}" }
    check(a1.metrics.all { it.signal != null }) { "metriche calcolabili attese: ${a1.metrics}" }

    // 2) Tre segnali negativi: RECUPERO.
    val (s2, d2) = history(66.0, 40.0, 360.0)
    val a2 = buildMorningAnalysis(s2, d2, todayIso)
    check(a2.verdict == MorningVerdict.RECUPERO) { "atteso RECUPERO: ${a2.statusText}" }
    check(a2.metrics.count { it.signal == -1 } == 3) { "attesi 3 negativi: ${a2.metrics}" }

    // 3) Un solo segnale negativo: DA_MODULARE.
    val (s3, d3) = history(66.0, 50.0, 420.0)
    val a3 = buildMorningAnalysis(s3, d3, todayIso)
    check(a3.verdict == MorningVerdict.DA_MODULARE) { "atteso DA_MODULARE: ${a3.statusText}" }

    // 4) Storico corto (3 giorni): tutto NON calcolabile dichiarato, mai inventato.
    val (s4, d4) = history(60.0, 50.0, 420.0, days = 4)
    val a4 = buildMorningAnalysis(s4, d4, todayIso)
    check(a4.verdict == MorningVerdict.DATI_INSUFFICIENTI) { "atteso DATI_INSUFFICIENTI: ${a4.statusText}" }
    check(a4.loadRatio == null && a4.loadText.contains("NON calcolabile")) { a4.loadText }
    check(a4.energyAvgDeltaKcal == null && a4.energyText.contains("NON calcolabile")) { a4.energyText }
    check(a4.metrics.all { it.signal == null }) { "nessun segnale senza baseline: ${a4.metrics}" }

    // 5) Assemblatore: HomeState.morning valorizzato dallo storico.
    val todaySnap = s1.last()
    val st = assembleHome(HomeWeekInput(todaySnap, d1.getValue(todayIso), s1.takeLast(7), d1, emptyList(),
        hasAnyPlan = true, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "test"),
        historySnapshots = s1, historyDiaries = d1))
    check(st.morning != null && st.morning!!.verdict == MorningVerdict.PRONTO) { "morning assemblato: ${st.morning}" }

    println("MorningAnalysisCheck OK")
}
