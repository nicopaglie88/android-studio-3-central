package it.evoluzione.evo4

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.ScrollView
import android.widget.TextView
import it.evoluzione.evo4.data.health.HealthConnectManifestLogic

/**
 * Schermata «perche' EVO usa i dati Health Connect» (lotto 492).
 *
 * Health Connect richiede un'activity che risponda a
 * androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE: e' la destinazione
 * del link sulla privacy nella schermata di sistema dei permessi e,
 * tramite l'activity-alias VIEW_PERMISSION_USAGE, il punto di rientro
 * dalle Impostazioni di sistema su Android 14+. Senza questa activity
 * (guasto provato sul campo sulla build 811) la richiesta permessi
 * tornava subito con insieme concesso vuoto e nessuna schermata.
 * Activity leggera senza Compose: solo il testo di spiegazione.
 */
class PermissionsRationaleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val padding = (24 * resources.displayMetrics.density).toInt()
        val text = TextView(this).apply {
            text = HealthConnectManifestLogic.rationaleText()
            textSize = 16f
            gravity = Gravity.START
            setPadding(padding, padding, padding, padding)
        }
        setContentView(ScrollView(this).apply { addView(text) })
    }
}
