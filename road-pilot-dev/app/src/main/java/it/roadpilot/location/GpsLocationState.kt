package it.roadpilot.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Date
import kotlin.math.roundToInt

data class GpsFix(
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Float?,
    val bearingDegrees: Float?,
    val accuracyMeters: Float?,
    val receivedAtMillis: Long,
)

data class GpsLocationState(
    val hasPermission: Boolean,
    val fix: GpsFix?,
)

@Composable
fun rememberGpsLocationState(): Pair<GpsLocationState, () -> Unit> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember(context) {
        mutableStateOf(context.hasAnyLocationPermission())
    }
    var fix by remember { mutableStateOf<GpsFix?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = context.hasAnyLocationPermission()
    }
    val requestPermission = {
        permissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            )
        )
    }

    DisposableEffect(context, lifecycleOwner) {
        val permissionObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = context.hasAnyLocationPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(permissionObserver)
        onDispose { lifecycleOwner.lifecycle.removeObserver(permissionObserver) }
    }

    DisposableEffect(context, lifecycleOwner, hasPermission) {
        if (!hasPermission) {
            fix = null
            onDispose { }
        } else {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L)
                .setMinUpdateIntervalMillis(1_000L)
                .setMinUpdateDistanceMeters(2f)
                .setWaitForAccurateLocation(false)
                .build()
            var previousFilteredSpeed: Float? = null
            var subscribed = false

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val location = result.lastLocation ?: return
                    val accuracy = location.takeIf { it.hasAccuracy() }?.accuracy
                    val rawSpeed = location.speed.takeIf {
                        location.hasSpeed() && it.isFinite() && it in 0f..100f &&
                            (accuracy == null || accuracy <= 50f) &&
                            (!location.hasSpeedAccuracy() || location.speedAccuracyMetersPerSecond <= 3f)
                    }?.times(3.6f)
                    val filteredSpeed = rawSpeed?.let { speed ->
                        previousFilteredSpeed?.let { it * 0.65f + speed * 0.35f } ?: speed
                    }
                    if (filteredSpeed != null) previousFilteredSpeed = filteredSpeed

                    fix = GpsFix(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        speedKmh = filteredSpeed,
                        bearingDegrees = location.takeIf {
                            it.hasBearing() && it.hasSpeed() && it.speed >= 0.6f
                        }?.bearing,
                        accuracyMeters = accuracy,
                        receivedAtMillis = System.currentTimeMillis(),
                    )
                }
            }

            fun startUpdates() {
                if (!subscribed && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    try {
                        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
                        subscribed = true
                    } catch (_: SecurityException) {
                        hasPermission = context.hasAnyLocationPermission()
                    }
                }
            }

            val locationObserver = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> startUpdates()
                    Lifecycle.Event.ON_STOP -> {
                        client.removeLocationUpdates(callback)
                        subscribed = false
                        fix = null
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(locationObserver)
            startUpdates()
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(locationObserver)
                client.removeLocationUpdates(callback)
            }
        }
    }

    return GpsLocationState(hasPermission = hasPermission, fix = fix) to requestPermission
}

private fun Context.hasAnyLocationPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

fun GpsFix.speedLabel(): String? = speedKmh?.roundToInt()?.toString()

fun GpsFix.accuracyLabel(): String = accuracyMeters?.roundToInt()?.let { "Precisione ±${it} m" } ?: "Precisione non disponibile"

fun GpsFix.coordinateLabel(): String = "%.5f, %.5f".format(latitude, longitude)

fun GpsFix.headingLabel(): String? = bearingDegrees?.roundToInt()?.let { "$it°" }

fun GpsFix.updateTimeLabel(): String = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(Date(receivedAtMillis))
