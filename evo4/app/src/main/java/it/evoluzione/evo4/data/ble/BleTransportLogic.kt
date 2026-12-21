package it.evoluzione.evo4.data.ble

/**
 * Logica pura del trasporto BLE HR (passo 238): permessi, sequenza
 * GATT e fasi del collegamento. Nessuna dipendenza Android: il
 * client Android (AndroidBleHeartRateClient) esegue questi passi,
 * qui si decide e si dichiara lo stato, verificabile su host.
 *
 * Contesto: minSdk 33, quindi valgono SOLO i permessi runtime
 * BLUETOOTH_SCAN / BLUETOOTH_CONNECT (API 31+); i permessi legacy
 * Bluetooth/location non servono e non vanno chiesti.
 *
 * Onesta': una fase e' dichiarata solo quando l'evento GATT/scan
 * corrispondente e' arrivato; «collegato» per la sessione battito
 * (BleHeartRateSession.deviceConnected) vale solo da NOTIFYING in
 * poi (notifiche 0x2A37 attive), non dalla sola connessione GATT.
 */
enum class BlePhase {
    IDLE, NO_PERMISSION, BLUETOOTH_OFF, SCANNING, CONNECTING,
    DISCOVERING, NOTIFYING, FAILED,
}

object BleTransportLogic {
    /** Permessi runtime necessari su API 31+ (app minSdk 33). */
    val RUNTIME_PERMISSIONS: List<String> = listOf(
        "android.permission.BLUETOOTH_SCAN",
        "android.permission.BLUETOOTH_CONNECT",
    )

    /** UUID descrittore CCCD standard per abilitare le notifiche. */
    const val CCCD_UUID: String = "00002902-0000-1000-8000-00805f9b34fb"

    /** Valore CCCD per ENABLE_NOTIFICATION. */
    val CCCD_ENABLE_NOTIFICATION: ByteArray = byteArrayOf(0x01, 0x00)

    /** deviceConnected per la sessione solo con notifiche attive. */
    fun isDeviceConnected(phase: BlePhase): Boolean = phase == BlePhase.NOTIFYING

    /** Fase dopo un evento, con fallimenti dichiarati mai nascosti. */
    fun onScanFailed(errorCode: Int): BlePhase = BlePhase.FAILED
    fun onDeviceFound(): BlePhase = BlePhase.CONNECTING
    fun onGattConnected(): BlePhase = BlePhase.DISCOVERING
    fun onServicesDiscovered(hrServiceFound: Boolean): BlePhase =
        if (hrServiceFound) BlePhase.NOTIFYING else BlePhase.FAILED
    fun onDisconnected(): BlePhase = BlePhase.IDLE

    /** Prerequisito permesso per la sessione: tutti i permessi concessi. */
    fun allPermissionsGranted(granted: Map<String, Boolean>): Boolean =
        RUNTIME_PERMISSIONS.all { granted[it] == true }

    /** Testo breve della fase per la UI (la sessione battito ha i suoi testi). */
    fun phaseText(phase: BlePhase): String = when (phase) {
        BlePhase.IDLE -> "Battito live non avviato"
        BlePhase.NO_PERMISSION -> "Permesso Bluetooth non concesso: battito live non disponibile"
        BlePhase.BLUETOOTH_OFF -> "Bluetooth spento: battito live non disponibile"
        BlePhase.SCANNING -> "Ricerca del Fitbit Air in corso…"
        BlePhase.CONNECTING -> "Connessione al Fitbit Air in corso…"
        BlePhase.DISCOVERING -> "Connessione stabilita: attivazione notifiche battito…"
        BlePhase.NOTIFYING -> "Collegato: in attesa dei campioni di battito"
        BlePhase.FAILED -> "Collegamento battito non riuscito"
    }
}
