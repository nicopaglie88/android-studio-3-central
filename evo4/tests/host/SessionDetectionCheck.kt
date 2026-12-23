import it.evoluzione.evo4.ui.sessioni.*

fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Camminata: segnali di movimento ogni 30 s per 12 min, poi silenzio.
    val walk = mutableListOf<DetectionTick>()
    var t = 0L
    while (t <= 720) { walk += DetectionTick(t, MovementKind.WALKING, cadencePerMin = 100); t += 30 }
    walk += DetectionTick(1000, null, null) // silenzio oltre i 3 min -> chiusura
    val r1 = runDetection(walk, distanceMeters = 800.0)
    check(r1.sessions.size == 1, "camminata: 1 sessione, viste ${r1.sessions.size}")
    val s1 = r1.sessions[0]
    check(s1.type == DetectedSessionType.CAMMINATA, "tipo camminata: ${s1.type}")
    check(s1.startSec == 0L && s1.endSec == 720L, "finestra retroattiva 0..720: ${s1.startSec}..${s1.endSec}")
    check(s1.congruence == Congruence.CONGRUENTE, "congruenza camminata: ${s1.congruence}")
    check(r1.discarded.isEmpty(), "nessuno scartato nella camminata")

    // Candidato corto (2 min) poi silenzio oltre il buco: scartato registrato.
    val short = listOf(
        DetectionTick(0, MovementKind.WALKING, 100), DetectionTick(60, MovementKind.WALKING, 100),
        DetectionTick(120, MovementKind.WALKING, 100), DetectionTick(400, null, null),
    )
    val r2 = runDetection(short)
    check(r2.sessions.isEmpty() && r2.discarded.size == 1, "candidato corto scartato: ${r2.discarded}")
    check(r2.discarded[0].durationSec == 120L, "durata scartato 120: ${r2.discarded[0].durationSec}")

    // Sala pesi: telefono fermo, solo HR alto sostenuto -> SFORZO (prova sonda 23/12).
    val weights = mutableListOf<DetectionTick>()
    t = 0
    while (t <= 900) { weights += DetectionTick(t, null, cadencePerMin = 5, hrBpm = 125); t += 20 }
    weights += DetectionTick(1300, null, null)
    val r3 = runDetection(weights)
    check(r3.sessions.size == 1, "pesi: 1 sessione, viste ${r3.sessions.size}")
    val s3 = r3.sessions[0]
    check(s3.type == DetectedSessionType.SFORZO, "tipo sforzo: ${s3.type}")
    check("BATTITO" in s3.signals && "MOVIMENTO" !in s3.signals, "segnali sforzo: ${s3.signals}")
    check(s3.congruence == Congruence.CONGRUENTE_PESI, "congruenza pesi: ${s3.congruence}")
    check(s3.effort.avgHr == 125, "hr medio sforzo: ${s3.effort.avgHr}")
    check(s3.effort.zoneMinutes[2] > 10.0, "zona 120-139 dominante: ${s3.effort.zoneMinutes}")
    check(s3.effort.edwardsLoad > 30.0, "carico Edwards: ${s3.effort.edwardsLoad}")

    // HR basso non eleva: nessun segnale, nessuna sessione.
    val low = mutableListOf<DetectionTick>()
    t = 0
    while (t <= 900) { low += DetectionTick(t, null, cadencePerMin = 5, hrBpm = 70); t += 20 }
    val r4 = runDetection(low)
    check(r4.sessions.isEmpty() && r4.discarded.isEmpty(), "hr basso: nulla, visto ${r4.sessions}/${r4.discarded}")

    // Combacio: manuale PESI combacia con automatica SFORZO (copertura piena).
    val merged = mergeManualWithAuto(ManualSession(ManualSessionType.PESI, 0, 900), r3.sessions,
        weights.mapNotNull { tk -> tk.hrBpm?.let { tk.atSec to it } })
    check(merged != null && merged.verdict == MatchVerdict.COMBACIA, "combacio pesi: ${merged?.verdict}")
    check(merged!!.sources == setOf("MANUALE", "AUTOMATICA"), "una sola sessione, due riscontri: ${merged.sources}")
    check(merged.effort.avgHr == 125, "analisi sforzo anche sulla manuale: ${merged.effort.avgHr}")

    // Divergenza tipo: manuale CAMMINATA contro automatica SFORZO.
    val divType = mergeManualWithAuto(ManualSession(ManualSessionType.CAMMINATA, 0, 900), r3.sessions)
    check(divType != null && divType.verdict == MatchVerdict.DIVERGE_TIPO, "diverge tipo: ${divType?.verdict}")
    check(divType!!.sources == setOf("MANUALE") && divType.divergenceNote!!.contains("Nicola"), "divergenza dichiarata: ${divType.divergenceNote}")

    // Divergenza finestra: automatica copre solo 2 min su 15.
    val partial = listOf(DetectedSession(DetectedSessionType.CAMMINATA, 0, 120, setOf("MOVIMENTO"), 100, null,
        EffortAnalysis(0, null, null, listOf(0.0, 0.0, 0.0, 0.0), 0.0), Congruence.CONGRUENTE, ""))
    val divWin = mergeManualWithAuto(ManualSession(ManualSessionType.CAMMINATA, 0, 900), partial)
    check(divWin != null && divWin.verdict == MatchVerdict.DIVERGE_FINESTRA, "diverge finestra: ${divWin?.verdict} cov=${divWin?.coverage}")

    // Non rilevata e manuale non valida rifiutata.
    val none = mergeManualWithAuto(ManualSession(ManualSessionType.CARDIO, 0, 600), emptyList())
    check(none != null && none.verdict == MatchVerdict.NON_RILEVATA, "non rilevata: ${none?.verdict}")
    check(mergeManualWithAuto(ManualSession(ManualSessionType.PESI, 500, 500), r3.sessions) == null, "manuale invalida rifiutata")

    println("SessionDetectionCheck OK")
}
