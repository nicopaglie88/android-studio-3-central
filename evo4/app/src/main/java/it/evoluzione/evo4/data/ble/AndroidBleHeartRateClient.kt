package it.evoluzione.evo4.data.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/**
 * Trasporto BLE Android del battito live (passo 238): scan filtrato
 * sul servizio Heart Rate 0x180D, connessione GATT, discovery,
 * attivazione notifiche sulla caratteristica 0x2A37 (CCCD) e parsing
 * dei campioni con HeartRateMeasurement (passo 237). Le decisioni di
 * stato/testo restano in BleTransportLogic + BleHeartRateSession.
 *
 * Stato onesto: la fase passa a NOTIFYING solo dopo la scrittura del
 * CCCD; i campioni contano solo se il parsing riesce (malformati
 * scartati in silenzio nel trasporto, conteggiati come scarti dalla
 * sessione tramite onMalformed). Nessuna prova su dispositivo reale
 * in questo lotto: il collaudo sul telefono resta il passo decisivo.
 */
@SuppressLint("MissingPermission") // permessi verificati prima di ogni uso (hasPermissions)
class AndroidBleHeartRateClient(private val context: Context) {

    private val _phase = MutableStateFlow(BlePhase.IDLE)
    val phase: StateFlow<BlePhase> = _phase

    private val _stats = MutableStateFlow(BleHeartRateSession.emptyStats())
    val stats: StateFlow<BleHrStats> = _stats

    /** Ultimo errore dichiarato (scan/GATT), null se nessuno. */
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    var onSample: ((HeartRateSample) -> Unit)? = null

    private var gatt: BluetoothGatt? = null
    private var scanning = false

    // Passo 381: riconnessione decisa da BleReconnectLogic (logica
    // pura): codici GATT registrati, attesa crescente, generazione.
    private val _reconnect = MutableStateFlow(BleReconnectState())
    val reconnect: StateFlow<BleReconnectState> = _reconnect
    private val retryHandler = Handler(Looper.getMainLooper())
    private var pendingRetry: Runnable? = null
    private var notifyingSinceSec: Long? = null
    private var lastSampleSec: Long? = null

    private val adapter: BluetoothAdapter? by lazy {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }

    fun hasPermissions(): Boolean = BleTransportLogic.RUNTIME_PERMISSIONS.all {
        context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    fun isBluetoothOn(): Boolean = adapter?.isEnabled == true

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            stopScan()
            _phase.value = BleTransportLogic.onDeviceFound()
            val auto = BleRobustnessLogic.useAutoConnect(maxOf(_reconnect.value.attempt, 1))
            gatt = result.device.connectGatt(context, auto, gattCallback)
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            _lastError.value = "scan BLE fallita (codice $errorCode)"
            _phase.value = BleTransportLogic.onScanFailed(errorCode)
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (gatt !== g) return // guardia generazione: GATT non piu' corrente, callback ignorata
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                _phase.value = BleTransportLogic.onGattConnected()
                g.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                _phase.value = BleTransportLogic.onDisconnected()
                g.close(); gatt = null
                notifyingSinceSec = null
                // Passo 381: codice registrato e riconnessione decisa
                // dalla logica pura (mai dopo uno stop dell'utente).
                val (next, decision) = BleReconnectLogic.onDisconnected(
                    _reconnect.value, status, System.currentTimeMillis() / 1000)
                _reconnect.value = next
                if (decision.shouldRetry) scheduleRetry(next.generation, decision.delaySec)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(UUID.fromString(HeartRateMeasurement.SERVICE_UUID))
            val characteristic = service?.getCharacteristic(
                UUID.fromString(HeartRateMeasurement.MEASUREMENT_UUID))
            if (characteristic == null) {
                _lastError.value = "servizio Heart Rate non trovato sul dispositivo"
                _phase.value = BleTransportLogic.onServicesDiscovered(false)
                return
            }
            g.setCharacteristicNotification(characteristic, true)
            val cccd = characteristic.getDescriptor(UUID.fromString(BleTransportLogic.CCCD_UUID))
            if (cccd == null) {
                _lastError.value = "descrittore notifiche battito assente"
                _phase.value = BleTransportLogic.onServicesDiscovered(false)
                return
            }
            val written = g.writeDescriptor(cccd, BleTransportLogic.CCCD_ENABLE_NOTIFICATION)
            if (written != BluetoothGatt.GATT_SUCCESS) {
                _lastError.value = "attivazione notifiche battito rifiutata"
                _phase.value = BleTransportLogic.onServicesDiscovered(false)
            }
        }

        override fun onDescriptorWrite(
            g: BluetoothGatt,
            descriptor: android.bluetooth.BluetoothGattDescriptor,
            status: Int,
        ) {
            if (descriptor.uuid == UUID.fromString(BleTransportLogic.CCCD_UUID)) {
                _phase.value = if (status == BluetoothGatt.GATT_SUCCESS)
                    BleTransportLogic.onServicesDiscovered(true)
                else BleTransportLogic.onServicesDiscovered(false)
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    notifyingSinceSec = System.currentTimeMillis() / 1000
                    _reconnect.value = BleReconnectLogic.onConnected(_reconnect.value)
                }
            }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid != UUID.fromString(HeartRateMeasurement.MEASUREMENT_UUID)) return
            val sample = runCatching { HeartRateMeasurement.parse(value) }.getOrNull()
            if (sample == null) {
                _stats.value = _stats.value.copy(rejected = _stats.value.rejected + 1)
                return
            }
            _stats.value = BleHeartRateSession.accept(_stats.value, sample, System.currentTimeMillis())
            lastSampleSec = System.currentTimeMillis() / 1000
            onSample?.invoke(sample)
        }
    }

    private fun scheduleRetry(generation: Int, delaySec: Long) {
        pendingRetry?.let { retryHandler.removeCallbacks(it) }
        val runnable = Runnable {
            if (BleReconnectLogic.retryDue(_reconnect.value, generation, System.currentTimeMillis() / 1000)) {
                beginScan()
            }
        }
        pendingRetry = runnable
        retryHandler.postDelayed(runnable, delaySec * 1000)
    }

    /**
     * Passo 381: watchdog del flusso — se le notifiche sono attive
     * ma il battito tace oltre soglia, la connessione si ricostruisce
     * con la disciplina di BleReconnectLogic. Chiamato dai tick del
     * monitoraggio; ritorna vero se ha deciso la ricostruzione.
     */
    fun rebuildIfFlowDead(nowSec: Long): Boolean {
        if (_reconnect.value.stoppedByUser) return false
        if (!BleRobustnessLogic.flowDead(nowSec, notifyingSinceSec, lastSampleSec)) return false
        val (next, decision) = BleReconnectLogic.onFlowDead(_reconnect.value, nowSec)
        _reconnect.value = next
        notifyingSinceSec = null
        gatt?.disconnect(); gatt?.close(); gatt = null
        _phase.value = BleTransportLogic.onDisconnected()
        if (decision.shouldRetry) scheduleRetry(next.generation, decision.delaySec)
        return decision.shouldRetry
    }

    /** Avvia scan+connessione se prerequisiti ok; altrimenti dichiara la fase mancante. */
    fun start() {
        _reconnect.value = BleReconnectLogic.onStart(_reconnect.value)
        beginScan()
    }

    private fun beginScan() {
        if (!hasPermissions()) { _phase.value = BlePhase.NO_PERMISSION; return }
        val ad = adapter
        if (ad == null || !ad.isEnabled) { _phase.value = BlePhase.BLUETOOTH_OFF; return }
        val scanner = ad.bluetoothLeScanner ?: run {
            _lastError.value = "scanner BLE non disponibile"; _phase.value = BlePhase.FAILED; return
        }
        _phase.value = BlePhase.SCANNING
        scanning = true
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid.fromString(HeartRateMeasurement.SERVICE_UUID)).build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(listOf(filter), settings, scanCallback)
    }

    fun stop() {
        _reconnect.value = BleReconnectLogic.onStopByUser(_reconnect.value)
        pendingRetry?.let { retryHandler.removeCallbacks(it) }; pendingRetry = null
        notifyingSinceSec = null
        stopScan()
        gatt?.disconnect(); gatt?.close(); gatt = null
        _phase.value = BlePhase.IDLE
    }

    private fun stopScan() {
        if (!scanning) return
        scanning = false
        if (hasPermissions()) runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }
}
