import it.evoluzione.evo4.ui.sessioni.*

/**
 * Lotto 494 (pacchetto Allenamento+Home, Nicola 2026-12-24 17:36, B):
 * tre quadrati (PESI manubrio, CARDIO tapis, CAMMINATA figura che
 * cammina), tap -> conferma prima di avviare/terminare, altro quadrato
 * durante una sessione = bloccato dichiarato, dati in corso sotto i
 * quadrati, riepilogo di fine sessione con solo dati registrati.
 */
fun main() {
    val squares = manualSquares()
    check(squares.map { it.type } == listOf(ManualSessionType.PESI, ManualSessionType.CARDIO, ManualSessionType.CAMMINATA)) {
        "tre quadrati in ordine PESI/CARDIO/CAMMINATA: $squares" }
    check(squares.map { it.iconKey } == listOf("FitnessCenter", "DirectionsRun", "DirectionsWalk")) {
        "icone Material piu' vicine: manubrio, corsa (tapis), figura che cammina: $squares" }
    check(squares.all { it.label == it.type.name }) { "scritta sotto l'icona = tipo sessione" }

    val idle = ManualControlState()
    check(squareTapAction(idle, ManualSessionType.PESI) == SquareTapAction.CONFIRM_START) { "da fermo: tap chiede conferma di avvio" }
    val active = ManualControlState(activeType = ManualSessionType.CARDIO, activeStartSec = 3600)
    check(squareTapAction(active, ManualSessionType.CARDIO) == SquareTapAction.CONFIRM_STOP) { "stesso quadrato attivo: tap chiede conferma di chiusura" }
    check(squareTapAction(active, ManualSessionType.PESI) == SquareTapAction.BLOCKED_OTHER_ACTIVE) { "altro quadrato durante sessione: bloccato, mai sostituzione" }
    check(squareConfirmText(SquareTapAction.CONFIRM_START, ManualSessionType.PESI, idle).contains("PESI")) { "testo conferma avvio" }
    check(squareConfirmText(SquareTapAction.BLOCKED_OTHER_ACTIVE, ManualSessionType.PESI, active).contains("CARDIO")) {
        "testo blocco dichiara la sessione in corso" }

    check(liveSessionLines(idle, 7200).isEmpty()) { "nessuna sessione: nessun dato in corso" }
    val live = liveSessionLines(active, 3600 + 35 * 60)
    // Lotto 879: riallineato alla logica vigente — la terza riga (come
    // terminarla) e' stata aggiunta dal lotto 822 (E75, Nicola 2026-12-28
    // 08:04); il check era rimasto all'attesa di 2 righe (deriva check/logica).
    check(live.size == 3 && live[0].contains("CARDIO") && live[1].contains("0h35") &&
        live[2].contains("Tocca il quadrato CARDIO per terminarla")) {
        "dati in corso: tipo, durata maturata e come terminarla: $live" }

    // Riepilogo: con campioni battito e senza (dichiarato, mai kcal inventate)
    val withHr = MergedSession(ManualSessionType.PESI, 3600, 3600 + 2700,
        setOf("MANUALE"), MatchVerdict.NON_RILEVATA, 0.0, null,
        EffortAnalysis(120, 130, 155, listOf(10.0, 20.0, 10.0, 5.0), 87.5, 14.0))
    val sumHr = summaryLines(withHr)
    check(sumHr[0].contains("0h45") && sumHr.any { it.contains("130") } && sumHr.any { it.contains("Edwards") }) {
        "riepilogo con sforzo reale: $sumHr" }
    check(sumHr.none { it.contains("kcal") }) { "nessuna kcal inventata nel riepilogo: $sumHr" }
    val noHr = MergedSession(ManualSessionType.CAMMINATA, 0, 1800,
        setOf("MANUALE"), MatchVerdict.NON_RILEVATA, 0.0, null,
        EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0))
    check(summaryLines(noHr).any { it.contains("non registrato") }) { "senza campioni: battito dichiarato non registrato" }

    // --- Lotto 903 (E90/T6-34): orari Europe/Rome + riga passi/velocita' ---
    // Epoca 3600 = 01:00 UTC = 02:00 Europe/Rome (CET): il banner NON
    // deve piu' mostrare l'ora UTC (difetto del ricollaudo 1104).
    check(live[1].contains("Avviata alle 02:00")) { "banner in ora locale Rome: ${live[1]}" }
    val sumNoHr = summaryLines(noHr)
    check(sumNoHr.any { it.contains("Dalle 01:00 alle 01:30") }) { "finestra riepilogo in Rome: $sumNoHr" }
    check(sumNoHr.any { it.contains("Passi e velocità: non rilevati in questa sessione") }) {
        "senza rilevazione: riga passi/velocita' onesta: $sumNoHr" }
    check(summaryLines(withHr).none { it.contains("Passi e velocità") }) {
        "PESI: nessuna riga passi/velocita'" }
    // Merge COMBACIA: i valori veri dell'automatica arrivano nel riepilogo
    val merged903 = mergeManualWithAuto(
        ManualSession(ManualSessionType.CARDIO, 3600, 5400),
        listOf(DetectedSession(
            type = DetectedSessionType.CORSA, startSec = 3600, endSec = 5400,
            signals = setOf("CADENZA"), avgCadencePerMin = 110, distanceMeters = 3000.0,
            effort = EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0),
            congruence = Congruence.CONGRUENTE, congruenceNote = "congruente")),
    )!!
    check(merged903.verdict == MatchVerdict.COMBACIA) { "merge combacia: ${merged903.verdict}" }
    check(merged903.autoDistanceMeters == 3000.0 && merged903.autoAvgCadencePerMin == 110) {
        "valori fonte portati nel merge: ${merged903.autoDistanceMeters}/${merged903.autoAvgCadencePerMin}" }
    val sum903 = summaryLines(merged903)
    check(sum903.any { it == "Passi e velocità: cadenza media 110 passi/min · distanza 3,00 km · velocità media 6,0 km/h" }) {
        "riga passi/velocita' coi valori veri: $sum903" }

    println("ManualSquares494Check OK: tre quadrati con icone, conferme avvio/stop, blocco dichiarato su altro quadrato, dati in corso, riepilogo solo con dati registrati")
}
