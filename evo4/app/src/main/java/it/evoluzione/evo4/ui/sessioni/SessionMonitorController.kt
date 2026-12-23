package it.evoluzione.evo4.ui.sessioni

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import it.evoluzione.evo4.data.ble.AndroidBleHeartRateClient

/**
 * Campionamento Android del monitoraggio sessioni (passo 357):
 * sensore contapassi del telefono (TYPE_STEP_COUNTER) per la cadenza
 * su 2 min e campioni HR dal client BLE esistente; ogni campione
 * produce un tick per SessionMonitorLogic e il motore del passo 355.
 * Le decisioni (cadenza, tick, stato) restano nella logica pura.
 *
 * Onesta': questo controller NON e' un servizio in background e NON
 * viene avviato automaticamente: vive finche' l'app lo tiene attivo
 * (avvio esplicito). Il servizio foreground 24/7 stile sonda resta
 * dichiarato NON collegato in work-state finche' non e' costruito e
 * provato; l'Activity Recognition non e' collegata (nessuna
 * dipendenza Play Services aggiunta): il movimento arriva dalla
 * cadenza, come nel canale provato dalla sonda.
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
    private var lastHrBpm: Int? = null
    private var lastHrAtSec: Long = Long.MIN_VALUE

    fun hasStepSensor(): Boolean = stepSensor != null

    fun start(nowSec: Long) {
        state = SessionMonitorLogic.start(state, nowSec)
        stepSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
        bleClient?.onSample = { sample ->
            lastHrBpm = sample.heartRateBpm
            lastHrAtSec = System.currentTimeMillis() / 1000
        }
        onState(state)
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        state = SessionMonitorLogic.stop(state)
        onState(state)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
        val nowSec = System.currentTimeMillis() / 1000
        stepSamples += nowSec to event.values[0].toLong()
        stepSamples.removeAll { it.first < nowSec - SessionMonitorLogic.CADENCE_WINDOW_SEC }
        val cadence = SessionMonitorLogic.cadencePerMin(stepSamples, nowSec)
        val hr = if (nowSec - lastHrAtSec <= 10) lastHrBpm else null
        state = SessionMonitorLogic.onTick(state, SessionMonitorLogic.buildTick(nowSec, null, cadence, hr))
        onState(state)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
