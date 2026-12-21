import it.evoluzione.evo4.data.ble.BlePhase
import it.evoluzione.evo4.data.ble.BleTransportLogic

/**
 * Verifica host trasporto BLE (passo 238): permessi API 31+,
 * sequenza GATT, CCCD, deviceConnected solo con notifiche attive.
 */
fun main() {
    check(BleTransportLogic.RUNTIME_PERMISSIONS == listOf(
        "android.permission.BLUETOOTH_SCAN", "android.permission.BLUETOOTH_CONNECT")) {
        "permessi: ${BleTransportLogic.RUNTIME_PERMISSIONS}" }
    check(BleTransportLogic.allPermissionsGranted(mapOf(
        "android.permission.BLUETOOTH_SCAN" to true,
        "android.permission.BLUETOOTH_CONNECT" to true))) { "tutti concessi" }
    check(!BleTransportLogic.allPermissionsGranted(mapOf(
        "android.permission.BLUETOOTH_SCAN" to true))) { "mancante = non concesso" }
    check(BleTransportLogic.CCCD_UUID == "00002902-0000-1000-8000-00805f9b34fb") { "CCCD uuid" }
    check(BleTransportLogic.CCCD_ENABLE_NOTIFICATION.contentEquals(byteArrayOf(1, 0))) { "CCCD valore" }
    check(BleTransportLogic.onDeviceFound() == BlePhase.CONNECTING) { "found->connecting" }
    check(BleTransportLogic.onGattConnected() == BlePhase.DISCOVERING) { "connected->discovering" }
    check(BleTransportLogic.onServicesDiscovered(true) == BlePhase.NOTIFYING) { "hr trovato->notifying" }
    check(BleTransportLogic.onServicesDiscovered(false) == BlePhase.FAILED) { "hr assente->failed dichiarato" }
    check(BleTransportLogic.onScanFailed(2) == BlePhase.FAILED) { "scan fail dichiarata" }
    check(BleTransportLogic.onDisconnected() == BlePhase.IDLE) { "disconnesso->idle" }
    check(BleTransportLogic.isDeviceConnected(BlePhase.NOTIFYING)) { "collegato solo notificando" }
    check(!BleTransportLogic.isDeviceConnected(BlePhase.DISCOVERING)) { "solo GATT non basta" }
    check(BleTransportLogic.phaseText(BlePhase.SCANNING).contains("Ricerca")) { "testo scan" }
    println("BleTransportCheck OK: permessi BLUETOOTH_SCAN/CONNECT, sequenza GATT scan->connect->discover->notify, CCCD standard, collegato solo con notifiche attive, fallimenti dichiarati")
}
