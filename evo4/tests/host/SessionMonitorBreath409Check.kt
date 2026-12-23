import it.evoluzione.evo4.ui.sessioni.*

/** Passo 409 (A, fronte 7): respiro nei tick — buildTick, persistenza a 5 campi con legacy a 4, breathSamplesIn, fusione manuale. */
fun ck9(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // buildTick porta il respiro solo se dato
    val t1 = SessionMonitorLogic.buildTick(100, null, 90, 80, 15.5)
    ck9(t1.breathPerMin == 15.5, "buildTick respiro")
    ck9(SessionMonitorLogic.buildTick(100, null, 90, 80).breathPerMin == null, "buildTick senza respiro = null")

    // Round-trip a 5 campi esatto
    val ticks = listOf(
        DetectionTick(10, null, 90, 80, 15.5),
        DetectionTick(40, MovementKind.WALKING, null, null, null),
        DetectionTick(70, null, 100, 120, 18.0),
    )
    val text = SessionMonitorLogic.serializeTicks(ticks)
    ck9(text.lines()[0] == "10||90|80|15.5", "formato 5 campi con punto decimale: ${text.lines()[0]}")
    val (back, rej) = SessionMonitorLogic.parseTicks(text)
    ck9(back == ticks && rej == 0, "round-trip 5 campi: $back $rej")

    // Legacy a 4 campi: leggibile, respiro null dichiarato
    val (legacy, rejL) = SessionMonitorLogic.parseTicks("10||90|80\n40|WALKING|||")
    ck9(legacy.size == 2 && rejL == 0 && legacy.all { it.breathPerMin == null }, "legacy 4 campi: $legacy $rejL")

    // Respiro illeggibile: riga scartata e conteggiata; campi sbagliati scartati
    val (mix, rejM) = SessionMonitorLogic.parseTicks("10||90|80|abc\n20||90|80|16.0\n30||90")
    ck9(mix.size == 1 && mix[0].breathPerMin == 16.0 && rejM == 2, "illeggibile scartata: $mix $rejM")

    // breathSamplesIn: solo nella finestra, solo tick con respiro
    val samples = SessionMonitorLogic.breathSamplesIn(ticks, 0, 50)
    ck9(samples == listOf(10L to 15.5), "campioni in finestra: $samples")
    ck9(SessionMonitorLogic.breathSamplesIn(ticks, 200, 300).isEmpty(), "fuori finestra vuoti")

    // Chiusura manuale con respiro: >=3 campioni su >=60 s -> media dichiarata; pochi campioni -> n.d.
    var st = ManualControlState()
    st = startManual(st, ManualSessionType.PESI, 10).state
    val breath = listOf(10L to 14.0, 40L to 15.0, 70L to 16.0, 100L to 15.0)
    val hr = (0..100 step 10).map { it.toLong() to 130 }
    val closed = stopManual(st, 610, emptyList(), hr, breath)
    ck9(closed.closedNow?.effort?.avgBreathPerMin == 15.0, "respiro medio nella fusione manuale: ${closed.closedNow?.effort}")
    var st2 = ManualControlState()
    st2 = startManual(st2, ManualSessionType.PESI, 10).state
    val closed2 = stopManual(st2, 610, emptyList(), hr, listOf(10L to 14.0))
    ck9(closed2.closedNow?.effort?.avgBreathPerMin == null, "un campione solo = respiro n.d.")

    println("SessionMonitorBreath409Check OK")
}
