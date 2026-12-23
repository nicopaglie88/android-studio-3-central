package it.evoluzione.evo4.ui.sessioni

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import it.evoluzione.evo4.data.ble.AndroidBleHeartRateClient
import it.evoluzione.evo4.data.ble.BleHrMonitorBridge
import it.evoluzione.evo4.data.ble.BleHrMonitorState
import it.evoluzione.evo4.data.ble.BlePhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Campionamento Android del monitoraggio sessioni (passo 357):
 * sensore contapassi del telefono (TYPE_STEP_COUNTER) per la cadenza
 * su 2 min e campioni HR dal client BLE esistente; ogni campione
 * produce un tick per SessionMonitorLogic e il motore del passo 355.
 * Le decisioni (cadenza, tick, stato) restano nella logica pura.
 *
 * Onesta': questo controller NON viene avviato automaticamente:
 * dal passo 360 vive dentro SessionMonitorService (foreground,
 * tipo «health» come la sonda), avviato solo esplicitamente da
 * Allenamento; il comportamento reale del servizio sul dispositivo
 * resta NON provato (work-state). L'Activity Recognition non e'
 * collegata (nessuna dipendenza Play Services aggiunta): il
 * movimento arriva dalla cadenza, come nel canale provato dalla sonda.
 */
class SessionMonitorController(
    context: Context,
    private val bleClient: AndroidBleHeartRateClient?,
    private val onState: (MonitorState) -> Unit,
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    private var state = MonitorState()
    private val stepSamples = mutableListOf<Pair<Long, Long>>()
    private var hrBridge = BleHrMonitorState()
    private var lastCadence: Int? = null
    // Passo 409/410: ultimo respiro REALE ricevuto dalla sorgente
    // Health Connect: dal passo 410 il servizio di monitoraggio lo
    // alimenta col poll del reader HC (RespiratoryRateRecord, solo
    // campioni freschi e in banda, selezione in HealthConnectPlan).
    // Nessun valore ricevuto = null: i tick portano respiro nullo =
    // «respiro n.d.» nell'analisi sforzo, mai un valore inventato.
    @Volatile private var lastBreathPerMin: Double? = null

    /** Aggiorna l'ultimo respiro reale (atti/min); null lo dichiara ignoto. */
    fun updateBreathRate(breathPerMin: Double?) {
        lastBreathPerMin = breathPerMin
    }
    private val scope = CoroutineScope(Dispatchers.Main)
    private var phaseJob: Job? = null

    fun hasStepSensor(): Boolean = stepSensor != null

    fun start(nowSec: Long) {
        state = SessionMonitorLogic.start(state, nowSec)
        stepSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        // Passo 359: client BLE HR agganciato davvero — i campioni
        // passano dal ponte puro (freschezza + watchdog) e ogni
        // campione emette subito un tick con la cadenza corrente.
        bleClient?.let { client ->
            client.onSample = { sample ->
                val atSec = System.currentTimeMillis() / 1000
                hrBridge = BleHrMonitorBridge.onSample(hrBridge, sample.heartRateBpm, atSec)
                emitTick(atSec)
            }
            phaseJob = scope.launch {
                client.phase.collectLatest { phase ->
                    if (phase == BlePhase.NOTIFYING) {
                        hrBridge = BleHrMonitorBridge.onNotifying(hrBridge, System.currentTimeMillis() / 1000)
                    }
                }
            }
            client.start()
        }
        onState(state)
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        phaseJob?.cancel(); phaseJob = null
        bleClient?.stop()
        hrBridge = BleHrMonitorBridge.onStopped(hrBridge)
        state = SessionMonitorLogic.stop(state)
        onState(state)
    }

    private fun emitTick(nowSec: Long) {
        // Passo 381: watchdog reale — flusso morto = il client
        // ricostruisce la connessione con attesa crescente.
        bleClient?.rebuildIfFlowDead(nowSec)
        val hr = BleHrMonitorBridge.hrForTick(hrBridge, nowSec)
        state = SessionMonitorLogic.onTick(state, SessionMonitorLogic.buildTick(nowSec, null, lastCadence, hr, lastBreathPerMin))
        onState(state)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val nowSec = System.currentTimeMillis() / 1000
        stepSamples += nowSec to event.values[0].toLong()
        stepSamples.removeAll { it.first < nowSec - SessionMonitorLogic.CADENCE_WINDOW_SEC }
        lastCadence = SessionMonitorLogic.cadencePerMin(stepSamples, nowSec)
        emitTick(nowSec)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
