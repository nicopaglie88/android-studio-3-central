import it.evoluzione.evo4.data.ble.BleHrMonitorBridge
import it.evoluzione.evo4.data.ble.BleHrMonitorState

/** Check host del ponte BLE HR -> monitoraggio (passo 359). */
fun main() {
    var s = BleHrMonitorState()
    check(BleHrMonitorBridge.hrForTick(s, 100) == null) { "senza campioni HR null" }
    check(BleHrMonitorBridge.statusText(s, 100).contains("nessun campione")) { "stato iniziale onesto" }

    s = BleHrMonitorBridge.onNotifying(s, 100)
    check(BleHrMonitorBridge.statusText(s, 105).contains("nessun campione ancora")) { "in ascolto senza campioni" }
    check(!BleHrMonitorBridge.flowDead(s, 105)) { "appena in ascolto non e' flusso morto" }

    s = BleHrMonitorBridge.onSample(s, 128, 110)
    check(BleHrMonitorBridge.hrForTick(s, 115) == 128) { "campione fresco nel tick" }
    check(BleHrMonitorBridge.hrForTick(s, 120) == 128) { "fresco al limite 10 s" }
    check(BleHrMonitorBridge.hrForTick(s, 121) == null) { "oltre 10 s HR dichiarato assente" }
    check(BleHrMonitorBridge.statusText(s, 115).contains("128 bpm")) { "stato con bpm" }

    // Flusso morto: notifiche attive da 100, ultimo campione a 110, ora 200 -> watchdog scatta.
    check(BleHrMonitorBridge.flowDead(s, 200)) { "watchdog: flusso morto rilevato" }
    check(BleHrMonitorBridge.statusText(s, 200).contains("da ricostruire")) { "stato flusso morto" }

    // Stop: notifiche chiuse, niente watchdog.
    val stopped = BleHrMonitorBridge.onStopped(s)
    check(!BleHrMonitorBridge.flowDead(stopped, 500)) { "dopo stop nessun watchdog" }

    println("BleHrMonitorBridgeCheck OK")
}
