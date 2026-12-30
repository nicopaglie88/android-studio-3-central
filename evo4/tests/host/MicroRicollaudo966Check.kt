import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.seduta.*
import it.evoluzione.evo4.ui.sessioni.*
import java.io.File

/**
 * Lotto 966 (E110, ricollaudo chat 6 sulla 1167, osservazioni 4-5):
 * quattro micro-difetti classe B/ui.
 * (a) Impostazioni: intestazione coperta / prima riga a ridosso della
 *     barra di stato — la schermata si affidava al solo padding dello
 *     Scaffold senza insets espliciti (I-APP-01); la schermata che
 *     funziona (Dashboard) applica statusBarsPadding esplicito.
 * (b) Etichetta presunte «MET 02054»: codice tecnico Compendium nel
 *     testo utente costruito da pesiMet (SedutaEnergiaLogic).
 * (c) «1 minuti» nella linea Oggi: formattazione senza singolare
 *     (OggiLineaLogic, due sedi) e fratelli in Formule.
 * (d) Contenitore Strumenti in Altro: clickable in coda alla catena
 *     (.then dopo clip/background) — sul campo rispondeva solo il
 *     corpo card, non la zona «Apri ›».
 * Scritto PRIMA della correzione (rosso atteso).
 */
fun main() {
    // ---------- (c) helper puro: singolare/plurale ----------
    check(minutiLabelIT(1) == "1 minuto") { "1 -> singolare: ${minutiLabelIT(1)}" }
    check(minutiLabelIT(0) == "0 minuti") { "0 -> plurale: ${minutiLabelIT(0)}" }
    check(minutiLabelIT(2) == "2 minuti") { "2 -> plurale: ${minutiLabelIT(2)}" }
    check(minutiLabelIT(71) == "71 minuti") { "71 -> plurale: ${minutiLabelIT(71)}" }

    // ---------- (c) linea Oggi, sede sedute locali (209) ----------
    val snap = DaySnapshot.from(emptyList(), "2026-12-29")
    val diary = DayDiary("2026-12-29", emptyList())
    fun sess(id: String, start: String, end: String) = WorkoutSessionRecord(
        id = id, planId = "p1", planDayPosition = 0, planDayLabel = "Giorno A",
        sessionDate = "2026-12-29", startedAt = start, endedAt = end,
        status = SessionStatus.COMPLETED, notes = null,
        exercises = listOf(SessionExerciseRecord(0, "Panca piana", null, null,
            sets = listOf(ExerciseSetRecord(0, 8, 100.0, true, null)))),
    )
    val oneMin = buildOggiLinea(OggiLineaInput(snap, diary,
        listOf(sess("s1", "2026-12-29T07:00:00Z", "2026-12-29T07:01:00Z")), null, isToday = false, nowMinutesOfDay = null))
    val ev1 = oneMin.events.first { it.kind == OggiEventoKind.SESSIONE }
    check(ev1.detail.contains("1 minuto") && !ev1.detail.contains("1 minuti")) { "Oggi seduta 1 min: ${ev1.detail}" }
    val zeroMin = buildOggiLinea(OggiLineaInput(snap, diary,
        listOf(sess("s0", "2026-12-29T07:00:00Z", "2026-12-29T07:00:00Z")), null, isToday = false, nowMinutesOfDay = null))
    val ev0 = zeroMin.events.first { it.kind == OggiEventoKind.SESSIONE }
    check(ev0.detail.contains("0 minuti")) { "Oggi seduta 0 min: ${ev0.detail}" }

    // ---------- (c) linea Oggi, sede sessioni manuali (311) ----------
    val base = buildOggiLinea(OggiLineaInput(snap, diary, emptyList(), null, isToday = false, nowMinutesOfDay = null))
    val startSec = java.time.Instant.parse("2026-12-29T10:00:00Z").epochSecond
    val manual1 = MergedSession(
        type = ManualSessionType.CARDIO, startSec = startSec, endSec = startSec + 60,
        sources = setOf("MANUALE"), verdict = MatchVerdict.NON_RILEVATA, coverage = 0.0,
        divergenceNote = null, effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))
    val withManual = withOggiActivities(base, listOf(manual1))
    val evM = withManual.events.first { it.title == "Cardio" }
    check(evM.detail.contains("1 minuto") && !evM.detail.contains("1 minuti")) { "Oggi manuale 60 s: ${evM.detail}" }

    // ---------- (b) testo presunte senza codice tecnico ----------
    val pDefault = pesiMet(PesiMetInput(61.0, 88.8, 5000.0, listOf("Panca piana"), circuit = false))
    check(pDefault.codice == "02054") { "il codice resta DATO interno: ${pDefault.codice}" }
    check(!pDefault.testo.contains("02054") && !pDefault.testo.contains("02052") && !pDefault.testo.contains("02055")) {
        "testo utente senza codici: ${pDefault.testo}" }
    check(pDefault.testo.startsWith("Calorie presunte (MET · 3,5):")) { "etichetta pulita: ${pDefault.testo}" }
    val pHeavy = pesiMet(PesiMetInput(60.0, 88.8, 6000.0, listOf("Squat"), circuit = false,
        volumePerEsercizio = mapOf("Squat" to 6000.0)))
    check(pHeavy.testo.startsWith("Calorie presunte (MET · 5,0):")) { "classe 5,0 pulita: ${pHeavy.testo}" }
    val pCircuit = pesiMet(PesiMetInput(60.0, 88.8, 6000.0, listOf("Circuito"), circuit = true))
    check(pCircuit.testo.startsWith("Calorie presunte (MET · 5,8):")) { "classe 5,8 pulita: ${pCircuit.testo}" }

    // (b) retrocompatibilita' fornitore unico (lotto 925): testo NUOVO
    // salvato alla chiusura -> il fornitore lo riconosce e restituisce
    // la stessa istantanea; testo VECCHIO con codice -> come prima.
    val closedNew = presuntePesiAtClosure(sess("s2", "2026-12-29T07:00:00Z", "2026-12-29T08:01:00Z"), 88.8)
    check(closedNew.presunteTesto != null && !closedNew.presunteTesto!!.contains("02054")) {
        "chiusura nuova senza codice: ${closedNew.presunteTesto}" }
    check(presunteUnicaTesto(closedNew) == closedNew.presunteTesto) {
        "fornitore unico su testo nuovo = salvato: ${presunteUnicaTesto(closedNew)} vs ${closedNew.presunteTesto}" }
    // Testo VECCHIO con codice: il parser lo riconosce ancora (MET 3,5
    // dal codice) e il fornitore restituisce lo stesso valore di
    // chiusura (~330 kcal) nel formato pulito corrente (ricalcolo 889).
    val oldText = "Calorie presunte (MET 02054 · 3,5): ~330 kcal · presunte ±30%"
    val closedOld = sess("s3", "2026-12-29T07:00:00Z", "2026-12-29T08:01:00Z")
        .copy(presunteKcal = 330.0, presunteTesto = oldText)
    val unicaOld = presunteUnicaTesto(closedOld)
    check(unicaOld != null && unicaOld.contains("MET · 3,5") && unicaOld.contains("~330 kcal")) {
        "fornitore unico su testo vecchio: stesso valore, formato pulito: $unicaOld" }
    check(kotlin.math.abs((presunteUnicaKcal(closedOld) ?: -1.0) - 330.0) < 0.6) {
        "fornitore unico su testo vecchio: kcal di chiusura invariate: ${presunteUnicaKcal(closedOld)}" }

    // ---------- (a) guardia sorgente Impostazioni ----------
    val imp = File("app/src/main/java/it/evoluzione/evo4/ui/impostazioni/ImpostazioniScreen.kt").readText()
    val rootChain = imp.substringAfter("Scaffold(containerColor = EvoTokens.Bg) { padding ->")
        .substringBefore("verticalArrangement")
    check(rootChain.contains("statusBarsPadding()")) { "Impostazioni deve applicare statusBarsPadding (I-APP-01)" }
    check(rootChain.contains("navigationBarsPadding()")) { "Impostazioni deve applicare navigationBarsPadding (I-APP-01)" }
    check(rootChain.indexOf("statusBarsPadding()") < rootChain.indexOf("verticalScroll")) {
        "gli insets devono stare PRIMA del verticalScroll (viewport insettata)" }

    // ---------- (d) guardia sorgente AltroGroupCard ----------
    val altro = File("app/src/main/java/it/evoluzione/evo4/ui/altro/AltroScreen.kt").readText()
    val card = altro.substringAfter("fun AltroGroupCard").substringBefore("@Composable\nfun AltroFamilyRow")
    val clickIdx = card.indexOf(".clickable { onToggle() }")
    check(clickIdx >= 0) { "AltroGroupCard deve restare cliccabile (onToggle)" }
    check(clickIdx < card.indexOf(".clip(")) { "clickable PRIMO modifier: area di tocco = intera card, prima di clip" }
    check(clickIdx < card.indexOf(".background(")) { "clickable prima del background" }
    check(clickIdx < card.indexOf(".padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = ALTRO_GROUP_V_PADDING_DP.dp)")) {
        "clickable prima del padding: anche la fascia di padding e la zona «Apri ›» toccano" }
    check(!card.contains(".then(Modifier.clickable")) { "niente piu' clickable in coda con .then dopo clip/background" }

    println("MicroRicollaudo966Check OK: (a) insets Impostazioni, (b) MET senza codice + parser retrocompatibile, (c) 1 minuto in Oggi, (d) tocco intera card Strumenti")
}
