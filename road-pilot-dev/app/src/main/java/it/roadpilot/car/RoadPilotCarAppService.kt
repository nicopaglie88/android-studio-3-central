package it.roadpilot.car

import it.roadpilot.preview.OfflinePreviewPack
import android.content.Intent
import android.content.pm.PackageManager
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
    private var carInfo: CarInfo? = null
    private var openingOffline = false
    private var modelText = "In attesa dell'host Android Auto"
    private var fuelText = "In attesa dell'host Android Auto"
    private var rangeText = "In attesa dell'host Android Auto"
    private var speedText = "In attesa dell'host Android Auto"
    private var mileageText = "In attesa dell'host Android Auto"

    private val modelListener = OnCarDataAvailableListener<Model> { data ->
        modelText = listOf(
            labeledValue("Marca", data.manufacturer),
            labeledValue("Modello", data.name),
            labeledValue("Anno", data.year)
        ).joinToString(" · ")
        invalidate()
    }

    private val energyListener = OnCarDataAvailableListener<EnergyLevel> { data ->
        fuelText = labeledValue("Carburante", data.fuelPercent) { "${it.toInt()}%" }
        rangeText = labeledValue("Autonomia stimata", data.rangeRemainingMeters) {
            String.format(Locale.ITALY, "%.1f km", it / 1000f)
        }
        invalidate()
    }

    private val speedListener = OnCarDataAvailableListener<Speed> { data ->
        speedText = labeledValue("Velocità veicolo", data.rawSpeedMetersPerSecond) {
            String.format(Locale.ITALY, "%.0f km/h", it * 3.6f)
        }
        invalidate()
    }

    private val mileageListener = OnCarDataAvailableListener<Mileage> { data ->
        // In Car App Library 1.7 this accessor is unfortunately named "Meters",
        // but the official API documents that the returned odometer value is in kilometers.
        mileageText = labeledValue("Odometro", data.odometerMeters) {
            String.format(Locale.ITALY, "%.1f km", it)
        }
        invalidate()
    }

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
        try {
            val info = carContext.getCarService(CarHardwareManager::class.java).carInfo
            carInfo = info
            val executor = carContext.mainExecutor
            info.fetchModel(executor, modelListener)
            if (hasPermission(CAR_FUEL_PERMISSION)) {
                info.addEnergyLevelListener(executor, energyListener)
            } else {
                fuelText = "Permesso non concesso: usa «Autorizza dati»"
                rangeText = "Permesso non concesso: usa «Autorizza dati»"
            }
            if (hasPermission(CAR_SPEED_PERMISSION)) {
                info.addSpeedListener(executor, speedListener)
            } else {
                speedText = "Permesso non concesso: usa «Autorizza dati»"
            }
            if (hasPermission(CAR_MILEAGE_PERMISSION)) {
                info.addMileageListener(executor, mileageListener)
            } else {
                mileageText = "Permesso non concesso: usa «Autorizza dati»"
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
        carInfo?.let { info ->
            runCatching { info.removeEnergyLevelListener(energyListener) }
            runCatching { info.removeSpeedListener(speedListener) }
            runCatching { info.removeMileageListener(mileageListener) }
        }
        carInfo = null
    }

    private fun setUnavailable(message: String) {
        modelText = message
        fuelText = message
        rangeText = message
        speedText = message
        mileageText = message
        invalidate()
    }

    override fun onGetTemplate() = PaneTemplate.Builder(
        Pane.Builder()
            .addRow(Row.Builder().setTitle("Veicolo · host Android Auto").addText(modelText).build())
            .addRow(Row.Builder().setTitle("Carburante e autonomia · host").addText(fuelText).addText(rangeText).build())
            .addRow(Row.Builder().setTitle("Velocità · host").addText(speedText).build())
            .addRow(Row.Builder().setTitle("Chilometraggio · host").addText(mileageText).build())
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
