import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.evoluzione.*
import it.evoluzione.evo4.ui.home.MorningVerdict
import java.time.LocalDate

/** Passo 471: dettaglio analisi tecnica in Evoluzione — riuso di buildMorningAnalysis, onesta' senza dati, testo card. */
fun main() {
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    fun meal(id: String, date: String, kcal: Double) = FoodMealRecord(id, date, "lunch", "app",
        externalRequestId = null, items = listOf(FoodItemRecord("Voce", null, null, kcal, 0.0, 0.0, 0.0, null, null)))

    val todayIso = "2026-12-22"
    val todayDate = LocalDate.parse(todayIso)

    // 1) Nessun dato locale: una riga breve onesta, nessun verdetto.
    val empty = buildMorningDetail(emptyList(), emptyMap(), todayIso)
    check(!empty.hasLocalData && empty.lines.isEmpty() && empty.verdictLine.contains("nessun dato locale")) { "vuoto onesto: $empty" }
    check(morningDetailText(empty) == empty.verdictLine) { "testo vuoto = una riga" }
    val emptySnaps = buildMorningDetail(listOf(snap(todayIso)), emptyMap(), todayIso)
    check(!emptySnaps.hasLocalData) { "snapshot senza valori = nessun dato" }

    // 2) Storico pieno in linea: verdetto PRONTO nel testo, righe = quelle dell'analisi.
    val snaps = ArrayList<DaySnapshot>(); val diaries = HashMap<String, DayDiary>()
    for (back in 34 downTo 1) {
        val d = todayDate.minusDays(back.toLong()).toString()
        snaps.add(snap(d, "resting_hr_bpm" to 60.0, "hrv_ms" to 50.0, "sleep_duration_min" to 420.0,
            "cardio_training_min" to 60.0, "total_calories_kcal" to 2500.0))
        diaries[d] = DayDiary(d, listOf(meal("m$back", d, 2300.0)))
    }
    snaps.add(snap(todayIso, "resting_hr_bpm" to 60.0, "hrv_ms" to 50.0, "sleep_duration_min" to 420.0))
    diaries[todayIso] = DayDiary(todayIso, emptyList())
    val detail = buildMorningDetail(snaps, diaries, todayIso)
    check(detail.hasLocalData) { "dati presenti" }
    check(detail.verdictLine.contains(MorningVerdict.PRONTO.label)) { "verdetto PRONTO: ${detail.verdictLine}" }
    val text = morningDetailText(detail)
    check(text.lines().first() == detail.verdictLine && text.lines().size == detail.lines.size + 1) { "testo card = verdetto + righe" }
    check(detail.lines.any { it.startsWith("Carico:") } && detail.lines.any { it.startsWith("Energia:") }) { "righe carico/energia presenti: ${detail.lines}" }
    check(detail.lines.size == 12) { "12 righe analisi (3 metriche + carico + energia + 7 trend): ${detail.lines.size}" }

    // 3) Stato Evoluzione: morningText trasportato da buildEvoluzioneState/currentEvoluzioneState.
    val st = buildEvoluzioneState(emptyList(), null, 10, morningText = text)
    check(st.morningText == text) { "buildEvoluzioneState porta morningText" }
    val cur = currentEvoluzioneState(localDays = 10, syncWatermarkId = null, morningText = text)
    check(cur.morningText == text) { "currentEvoluzioneState porta morningText" }
    check(buildEvoluzioneState(emptyList(), null, 0).morningText == null) { "default null = card nascosta" }

    // 4) Lotto 700 (E45 residuo c): profilo cablato -> energia del
    // dettaglio sul presunto motore; senza profilo resta NON
    // calcolabile onesta (mai il totale come fabbisogno).
    val snapsW = ArrayList<DaySnapshot>()
    for (back in 34 downTo 1) {
        val d = todayDate.minusDays(back.toLong()).toString()
        snapsW.add(snap(d, "resting_hr_bpm" to 60.0, "hrv_ms" to 50.0, "sleep_duration_min" to 420.0,
            "cardio_training_min" to 60.0, "total_calories_kcal" to 2500.0, "weight_kg" to 82.0))
    }
    snapsW.add(snap(todayIso, "resting_hr_bpm" to 60.0, "hrv_ms" to 50.0, "sleep_duration_min" to 420.0,
        "weight_kg" to 82.0))
    val detailNoProfile = buildMorningDetail(snapsW, diaries, todayIso)
    check(detailNoProfile.lines.any { it.startsWith("Energia:") && it.contains("NON calcolabile") }) {
        "senza profilo energia NON calcolabile: ${detailNoProfile.lines}" }
    val detailProfile = buildMorningDetail(snapsW, diaries, todayIso,
        profileHeightCm = 169, profileBirthYear = 1988, profileSex = "M")
    val energyLine = detailProfile.lines.first { it.startsWith("Energia:") }
    check(energyLine.contains("delta medio") && energyLine.contains("200") && !energyLine.contains("NON calcolabile")) {
        "con profilo energia sul presunto motore (delta -200: pasti 2300, presunto da ripiego = totale 2500 a giorno intero): $energyLine" }

    println("MorningDetail471Check OK")
}
