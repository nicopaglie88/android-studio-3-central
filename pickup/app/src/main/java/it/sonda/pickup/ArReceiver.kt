package it.sonda.pickup

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import java.io.File

/** Riceve le transizioni del riconoscimento attivita' (camminata, corsa,
 *  fermo, veicolo...), le registra su file con l'orario esatto e, se il
 *  monitoraggio e' attivo, sveglia il servizio per farle valutare subito. */
class ArReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            if (!ActivityTransitionResult.hasResult(intent)) return
            val result = ActivityTransitionResult.extractResult(intent) ?: return
            val f = File(context.filesDir, "ar_events.txt")
            val sb = StringBuilder()
            for (e in result.transitionEvents) {
                val act = when (e.activityType) {
                    DetectedActivity.WALKING -> "WALKING"
                    DetectedActivity.RUNNING -> "RUNNING"
                    DetectedActivity.ON_FOOT -> "ON_FOOT"
                    DetectedActivity.ON_BICYCLE -> "BICICLETTA"
                    DetectedActivity.IN_VEHICLE -> "VEICOLO"
                    DetectedActivity.STILL -> "FERMO"
                    else -> "ALTRO" + e.activityType
                }
                val tr = if (e.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) "INIZIO" else "FINE"
                sb.append(System.currentTimeMillis()).append(",").append(act).append(",").append(tr).append("\n")
            }
            f.appendText(sb.toString())
            val running = context.getSharedPreferences("pickup", Context.MODE_PRIVATE).getBoolean("running", false)
            if (running) {
                try {
                    context.startService(Intent(context, MonitorService::class.java).setAction(MonitorService.ACTION_PING))
                } catch (e: Exception) { }
            }
        } catch (e: Exception) { }
    }
}
