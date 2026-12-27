package it.roadpilot.preview

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

/**
 * One in-memory fix on explicit user action. No subscription, position log, background
 * permission, or use of wall time to decide freshness. Must be used on the UI thread.
 */
internal class ParkedPreviewLocation(private val context: Context) {
    private val request = CurrentLocationRequest.Builder()
        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
        .setMaxUpdateAgeMillis(0)
        .setDurationMillis(8_000)
        .build()
    private var pending: CancellationTokenSource? = null

    fun hasPrecisePermission() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // Check before the request and again at delivery.
    fun requestCurrent(complete: (ParkedRouteSelection.Position?) -> Unit) {
        cancel()
        if (!hasPrecisePermission()) {
            complete(null)
            return
        }
        val operation = CancellationTokenSource()
        pending = operation
        try {
            LocationServices.getFusedLocationProviderClient(context.applicationContext)
                .getCurrentLocation(request, operation.token)
                .addOnCompleteListener(context.mainExecutor) { task ->
                    if (pending !== operation) return@addOnCompleteListener
                    pending = null
                    complete(if (task.isSuccessful && hasPrecisePermission()) usable(task.result) else null)
                }
        } catch (_: SecurityException) {
            pending = null
            complete(null)
        } catch (_: IllegalStateException) {
            pending = null
            complete(null)
        }
    }

    fun cancel() {
        val old = pending
        pending = null
        old?.cancel()
    }

    @Suppress("DEPRECATION")
    private fun usable(location: Location?): ParkedRouteSelection.Position? {
        val sample = location ?: return null
        if (!sample.hasAccuracy()) return null
        if (if (Build.VERSION.SDK_INT >= 31) sample.isMock else sample.isFromMockProvider) return null
        val point = PreviewGate.Point(sample.latitude, sample.longitude)
        val now = SystemClock.elapsedRealtimeNanos()
        val timestamp = sample.elapsedRealtimeNanos
        val acc = sample.accuracy.toDouble()
        if (timestamp <= 0 || timestamp > now || now - timestamp > MAX_AGE_NANOS ||
            !acc.isFinite() || acc <= 0 || acc > MAX_ACCURACY_METERS || PreviewGate.segment(point) == null) return null
        return ParkedRouteSelection.Position(point, timestamp, acc)
    }

    internal companion object {
        const val MAX_AGE_SECONDS = 12L
        const val MAX_AGE_NANOS = MAX_AGE_SECONDS * 1_000_000_000
        const val MAX_ACCURACY_METERS = 30.0
    }
}
