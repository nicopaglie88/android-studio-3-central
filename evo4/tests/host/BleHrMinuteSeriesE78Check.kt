import it.evoluzione.evo4.data.ble.BleHrMinuteSeries
import kotlin.math.abs

/**
 * Lotto 851 (E78 residuo — serie FC Cardio in app): test scritto PRIMA
 * della logica. La serie per-minuto nasce dai campioni BLE che il
 * SessionMonitorController già riceve (bpm, atSec): media per minuto
 * dall'inizio sessione, minuti vuoti = null (mai inventati), campioni
 * fuori finestra o fuori banda plausibile ignorati.
 */
fun main() {
    val start = 1_700_000_000L

    // Due campioni nel minuto 0 (100 e 110) -> media 105; minuto 1 vuoto
    // -> null; un campione nel minuto 2 (150) -> 150.
    val s1 = BleHrMinuteSeries.minuteAverages(
        listOf(start to 100, start + 30 to 110, start + 125 to 150), start, 3,
    )
    check(s1.size == 3) { "s1 size: $s1" }
    check(s1[0] != null && abs(s1[0]!! - 105.0) < 1e-9) { "s1[0]: $s1" }
    check(s1[1] == null) { "s1[1] vuoto=null: $s1" }
    check(s1[2] != null && abs(s1[2]!! - 150.0) < 1e-9) { "s1[2]: $s1" }

    // Campioni fuori finestra (prima dell'inizio, oltre la durata)
    // ignorati; bpm fuori banda (0, 29, 221, 300) ignorati.
    val s2 = BleHrMinuteSeries.minuteAverages(
        listOf(
            start - 5 to 120, start + 600 to 120,
            start + 10 to 0, start + 20 to 29, start + 30 to 221,
            start + 40 to 90,
        ),
        start, 2,
    )
    check(s2.size == 2 && s2[0] != null && abs(s2[0]!! - 90.0) < 1e-9 && s2[1] == null) {
        "s2 filtri: $s2"
    }

    // Nessun campione -> tutti null; durata non positiva -> vuota.
    check(BleHrMinuteSeries.minuteAverages(emptyList(), start, 4).all { it == null }) {
        "s3 vuota"
    }
    check(BleHrMinuteSeries.minuteAverages(listOf(start to 100), start, 0).isEmpty()) {
        "s4 minutes=0"
    }

    // Confine: il campione a start+59 sta nel minuto 0, a start+60 nel 1.
    val s5 = BleHrMinuteSeries.minuteAverages(
        listOf(start + 59 to 100, start + 60 to 130), start, 2,
    )
    check(s5[0] == 100.0 && s5[1] == 130.0) { "s5 confini: $s5" }

    println("BleHrMinuteSeriesE78Check OK")
}
