package it.roadpilot.car

import it.roadpilot.preview.OfflinePreviewPack
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.OnRequestPermissionsListener
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.CarInfo
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.hardware.info.Mileage
import androidx.car.app.hardware.info.Model
import androidx.car.app.hardware.info.Speed
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.ParkedOnlyOnClickListener
import androidx.car.app.model.Row
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Android Auto entry point. Vehicle information is shown only when the connected host returns it.
 * This is a safe setup/status screen, not yet a certified turn-by-turn navigation experience.
 */
class RoadPilotCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = roadPilotHostValidator(this)

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = RoadPilotCarScreen(carContext)
    }
}

// Check the AndroidX package/signature allowlist, even in the private QA APK.
internal fun roadPilotHostValidator(context: android.content.Context): HostValidator =
    HostValidator.Builder(context)
        .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
        .build()

private class RoadPilotCarScreen(carContext: CarContext) : Screen(carContext) {
    private var openingOffline = false
    private var modelText = WAITING_HOST
    private val sessionGate = VehicleSessionGate()
    private val cleanups = mutableListOf<() -> Unit>()
    private val readings = mutableMapOf<VehicleField, VehicleHostValue>()
    private val fallback = mutableMapOf<VehicleField, String>()
    private var expiryJob: Job? = null

    private fun take(field: VehicleField, value: CarValue<Float>) {
        readings[field] = VehicleHostValue(field, value.status, value.value, SystemClock.elapsedRealtime())
    }

    private fun scheduleNextExpiry() {
        expiryJob?.cancel()
        expiryJob = null
        val now = SystemClock.elapsedRealtime()
        val delayMs = readings.values.mapNotNull { it.expiresAt() }.filter { it > now }.minOrNull()?.minus(now)
        if (delayMs != null) {
            expiryJob = lifecycleScope.launch {
                delay(delayMs)
                expiryJob = null
                invalidate()
                scheduleNextExpiry()
            }
        }
    }

    private fun reading(field: VehicleField): String = readings[field]?.display(SystemClock.elapsedRealtime())
        ?: fallback[field] ?: WAITING_HOST

    init {
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> startCarInfo()
                Lifecycle.Event.ON_STOP -> stopCarInfo()
                else -> Unit
            }
        })
    }

    private fun startCarInfo() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        stopCarInfo()
        val ticket = sessionGate.open()
        try {
            val info: CarInfo = carContext.getCarService(CarHardwareManager::class.java).carInfo
            val executor = carContext.mainExecutor
            val modelListener = OnCarDataAvailableListener<Model> { data ->
                if (!sessionGate.accepts(ticket)) return@OnCarDataAvailableListener
                modelText = listOf(
                    labeledValue("Marca", data.manufacturer),
                    labeledValue("Modello", data.name),
                    labeledValue("Anno", data.year)
                ).joinToString(" · ")
                invalidate()
            }
            info.fetchModel(executor, modelListener)
            if (hasPermission(CAR_FUEL_PERMISSION)) {
                val listener = OnCarDataAvailableListener<EnergyLevel> { data ->
                    if (!sessionGate.accepts(ticket)) return@OnCarDataAvailableListener
                    take(VehicleField.FUEL, data.fuelPercent)
                    take(VehicleField.RANGE, data.rangeRemainingMeters)
                    scheduleNextExpiry()
                    invalidate()
                }
                info.addEnergyLevelListener(executor, listener)
                cleanups.add { info.removeEnergyLevelListener(listener) }
            } else {
                fallback[VehicleField.FUEL] = PERMISSION_HOST
                fallback[VehicleField.RANGE] = PERMISSION_HOST
            }
            if (hasPermission(CAR_SPEED_PERMISSION)) {
                val listener = OnCarDataAvailableListener<Speed> { data ->
                    if (!sessionGate.accepts(ticket)) return@OnCarDataAvailableListener
                    take(VehicleField.SPEED, data.rawSpeedMetersPerSecond)
                    scheduleNextExpiry()
                    invalidate()
                }
                info.addSpeedListener(executor, listener)
                cleanups.add { info.removeSpeedListener(listener) }
            } else {
                fallback[VehicleField.SPEED] = PERMISSION_HOST
            }
            if (hasPermission(CAR_MILEAGE_PERMISSION)) {
                val listener = OnCarDataAvailableListener<Mileage> { data ->
                    if (!sessionGate.accepts(ticket)) return@OnCarDataAvailableListener
                    // Car App Library 1.7 returns kilometres despite the accessor name.
                    take(VehicleField.ODOMETER, data.odometerMeters)
                    scheduleNextExpiry()
                    invalidate()
                }
                info.addMileageListener(executor, listener)
                cleanups.add { info.removeMileageListener(listener) }
            } else {
                fallback[VehicleField.ODOMETER] = PERMISSION_HOST
            }
            invalidate()
        } catch (_: SecurityException) {
            setUnavailable("Permesso host non concesso")
        } catch (_: RuntimeException) {
            setUnavailable("Dati host non accessibili")
        }
    }

    private fun hasPermission(permission: String) =
        carContext.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    private fun requestCarPermissions() {
        val missing = CAR_DATA_PERMISSIONS.filterNot(::hasPermission)
        if (missing.isEmpty()) {
            startCarInfo()
            return
        }
        carContext.requestPermissions(
            missing,
            carContext.mainExecutor,
            OnRequestPermissionsListener { _, _ ->
                // Continue with the fields the user granted; each missing field stays explicit.
                startCarInfo()
            }
        )
    }

    private fun openOfflinePreview() {
        if (openingOffline || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        openingOffline = true
        lifecycleScope.launch {
            try {
                val pack = withContext(Dispatchers.IO) { OfflinePreviewPack.open(carContext.applicationContext) }
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch
                if (pack != null) screenManager.push(OfflineMapPreviewScreen(carContext, pack))
                else androidx.car.app.CarToast.makeText(carContext, "Pacchetto offline verificato non installato", androidx.car.app.CarToast.LENGTH_LONG).show()
            } finally { openingOffline = false }
        }
    }

    private fun stopCarInfo() {
        sessionGate.close()
        expiryJob?.cancel()
        expiryJob = null
        cleanups.forEach { action -> runCatching { action() } }
        cleanups.clear()
        readings.clear()
        fallback.clear()
        modelText = WAITING_HOST
    }

    private fun setUnavailable(message: String) {
        stopCarInfo()
        modelText = message
        VehicleField.entries.forEach { fallback[it] = message }
        invalidate()
    }

    override fun onGetTemplate() = PaneTemplate.Builder(
        Pane.Builder()
            .addRow(Row.Builder().setTitle("Veicolo · host Android Auto").addText(modelText).build())
            .addRow(Row.Builder().setTitle("Carburante e autonomia · host").addText(reading(VehicleField.FUEL)).addText(reading(VehicleField.RANGE)).build())
            .addRow(Row.Builder().setTitle("Velocità · host").addText(reading(VehicleField.SPEED)).build())
            .addRow(Row.Builder().setTitle("Chilometraggio · host").addText(reading(VehicleField.ODOMETER)).build())
            .addAction(Action.Builder().setTitle("Mappa offline")
                .setOnClickListener(ParkedOnlyOnClickListener.create { openOfflinePreview() }).build())
            .build()
    )
        .setHeaderAction(Action.APP_ICON)
        .setActionStrip(
            ActionStrip.Builder()
                .addAction(
                    Action.Builder()
                        .setTitle("Autorizza dati")
                        .setOnClickListener(
                            ParkedOnlyOnClickListener.create { requestCarPermissions() }
                        )
                        .build()
                )
                .build()
        )
        .build()

    private companion object {
        const val WAITING_HOST = "In attesa dell'host Android Auto"
        const val PERMISSION_HOST = "Permesso non concesso: usa «Autorizza dati»"
        const val CAR_FUEL_PERMISSION = "com.google.android.gms.permission.CAR_FUEL"
        const val CAR_SPEED_PERMISSION = "com.google.android.gms.permission.CAR_SPEED"
        const val CAR_MILEAGE_PERMISSION = "com.google.android.gms.permission.CAR_MILEAGE"
        val CAR_DATA_PERMISSIONS = listOf(
            CAR_FUEL_PERMISSION,
            CAR_SPEED_PERMISSION,
            CAR_MILEAGE_PERMISSION
        )
    }

    private fun <T : Any> labeledValue(
        label: String,
        value: CarValue<T>,
        format: (T) -> String = { it.toString() }
    ): String {
        if (value.status == CarValue.STATUS_SUCCESS) {
            value.value?.let { return "$label: ${format(it)}" }
        }
        val state = when (value.status) {
            CarValue.STATUS_UNIMPLEMENTED -> "non supportato dall'host"
            CarValue.STATUS_UNAVAILABLE -> "non disponibile"
            else -> "in attesa"
        }
        return "$label: $state"
    }
}
