package it.sonda.pickup

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

/** Pickup Dati — banco di prova per la rilevazione automatica degli
 *  allenamenti, da collaudare qui prima di portarla in EVO 4.0.
 *  Il monitoraggio continuo vive in MonitorService; qui: permessi,
 *  stato, sessioni rilevate, confronto con Health Connect, export. */
class MainActivity : ComponentActivity() {
    private lateinit var statusView: TextView
    private lateinit var sessionsView: TextView
    private lateinit var hcView: TextView
    private val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.ITALY)

    private val hcPerms = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)
    )
    private val hcContract = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { refreshStatus() }

    private val runtimePerms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { startMonitor() }

    private fun tv(text: String, size: Float = 14f): TextView {
        val t = TextView(this); t.text = text; t.textSize = size; t.setPadding(8, 6, 8, 6); return t
    }
    private fun btn(label: String, onClick: () -> Unit): Button {
        val b = Button(this); b.text = label; b.setOnClickListener { onClick() }; return b
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 24, 24, 24) }
        root.addView(tv("PICKUP DATI — rilevazione automatica", 18f))
        root.addView(tv("Banco di prova per EVO 4.0: legge i segnali 24/7 (riconoscimento attività di Google, contapassi del telefono, battito dal Fitbit, GPS durante l'attività) e rileva da sola gli allenamenti: attività sostenuta oltre 5 minuti = sessione, con distinzione fuori/dentro dal percorso GPS. Le sessioni rilevate si confrontano con quelle che registra Google Health."))
        statusView = tv("—"); root.addView(statusView)
        root.addView(btn("AVVIA MONITORAGGIO 24/7") { askPermsThenStart() })
        root.addView(btn("FERMA MONITORAGGIO") {
            startService(Intent(this, MonitorService::class.java).setAction(MonitorService.ACTION_STOP))
            refreshStatus()
        })
        root.addView(btn("PERMESSI HEALTH CONNECT (confronto)") { hcContract.launch(hcPerms) })
        root.addView(btn("AGGIORNA STATO") { refreshStatus() })
        root.addView(tv("SESSIONI RILEVATE DA PICKUP", 16f))
        sessionsView = tv("—"); root.addView(sessionsView)
        root.addView(btn("CONFRONTO: COSA HA REGISTRATO GOOGLE HEALTH (7 giorni)") { confrontoHc() })
        hcView = tv(""); root.addView(hcView)
        root.addView(btn("EXPORT COMPLETO (sessioni + eventi + log motore)") { exportAll() })
        val scroll = ScrollView(this); scroll.addView(root)
        setContentView(scroll)
        refreshStatus()
    }

    override fun onResume() { super.onResume(); refreshStatus() }

    private fun askPermsThenStart() {
        val need = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 29 && ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 31) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.BLUETOOTH_SCAN)
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) runtimePerms.launch(need.toTypedArray()) else startMonitor()
    }

    private fun startMonitor() {
        val i = Intent(this, MonitorService::class.java).setAction(MonitorService.ACTION_START)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        refreshStatus()
    }

    private fun refreshStatus() {
        try {
            val running = getSharedPreferences("pickup", Context.MODE_PRIVATE).getBoolean("running", false)
            val f = File(filesDir, "status.json")
            if (f.exists()) {
                val o = JSONObject(f.readText())
                statusView.text = "Monitoraggio: ${if (running) "ATTIVO" else "FERMO"}\n" +
                    "Attività ora: ${o.optString("attivita")} · Stato: ${o.optString("stato")}\n" +
                    "Passi da avvio (sensore telefono): ${o.optInt("passi_da_avvio")}\n" +
                    "Battito: ${if (o.optBoolean("hr_collegato")) o.optInt("hr").toString() + " bpm (Fitbit collegato)" else "Fitbit non collegato"}\n" +
                    "Sessioni rilevate: ${o.optInt("sessioni")} · Candidati scartati: ${o.optInt("candidati_scartati")}\n" +
                    o.optString("hc")
            } else statusView.text = "Monitoraggio: ${if (running) "ATTIVO" else "FERMO"} (stato non ancora scritto)"
        } catch (e: Exception) { statusView.text = "Stato non leggibile: ${e.message}" }
        renderSessions()
    }

    private fun renderSessions() {
        try {
            val f = File(filesDir, "sessions.jsonl")
            if (!f.exists()) { sessionsView.text = "(nessuna sessione rilevata finora)"; return }
            val lines = f.readLines().filter { it.isNotBlank() }
            if (lines.isEmpty()) { sessionsView.text = "(nessuna sessione rilevata finora)"; return }
            val sb = StringBuilder()
            for (line in lines.asReversed()) {
                val o = JSONObject(line)
                sb.append("• ").append(o.optString("tipo")).append(" · ").append(o.optString("luogo"))
                    .append(" · ").append(fmt.format(Date(o.optLong("inizio")))).append(" → ").append(fmt.format(Date(o.optLong("fine"))))
                    .append(" · ").append(o.optLong("durata_min")).append(" min · ").append(o.optInt("passi")).append(" passi")
                if (o.optInt("hr_campioni") > 0) sb.append(" · HR medio ").append(o.optInt("hr_medio")).append(", max ").append(o.optInt("hr_max"))
                sb.append(" · percorso ").append(o.optInt("percorso_m")).append(" m\n")
            }
            sessionsView.text = sb.toString()
        } catch (e: Exception) { sessionsView.text = "Sessioni non leggibili: ${e.message}" }
    }

    private fun confrontoHc() {
        hcView.text = "Leggo Health Connect…"
        lifecycleScope.launch {
            try {
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                val now = Instant.now()
                val ex = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class,
                    TimeRangeFilter.between(now.minusSeconds(7 * 86_400), now))).records
                val sb = StringBuilder("Allenamenti registrati in Health Connect (ultimi 7 giorni): ${ex.size}\n")
                for (r in ex.sortedByDescending { it.startTime }) {
                    sb.append("• ").append(fmt.format(Date.from(r.startTime))).append(" → ").append(fmt.format(Date.from(r.endTime)))
                        .append(" · tipo ").append(r.exerciseType).append(" · ").append(r.title ?: "").append("\n")
                }
                sb.append("\nConfronta orari e durate con le sessioni rilevate da Pickup qui sopra: devono coincidere. Le differenze sono esattamente ciò che dobbiamo capire prima di portare la rilevazione in EVO.")
                hcView.text = sb.toString()
            } catch (e: Exception) { hcView.text = "Health Connect non leggibile: ${e.message}. Concedi i permessi col pulsante sopra." }
        }
    }

    private fun exportAll() {
        val sb = StringBuilder()
        sb.append("PICKUP DATI — EXPORT ").append(fmt.format(Date())).append("\n\n")
        try { sb.append("STATO:\n").append(File(filesDir, "status.json").readText()).append("\n\n") } catch (e: Exception) { }
        sb.append("SESSIONI RILEVATE:\n")
        try {
            val f = File(filesDir, "sessions.jsonl")
            if (f.exists()) sb.append(f.readText()) else sb.append("(nessuna)\n")
        } catch (e: Exception) { sb.append("(non leggibili)\n") }
        sb.append("\nLOG MOTORE (ultime 200 righe):\n")
        try {
            val lines = File(filesDir, "engine_log.txt").readLines()
            sb.append(lines.takeLast(200).joinToString("\n")).append("\n")
        } catch (e: Exception) { sb.append("(vuoto)\n") }
        sb.append("\nEVENTI RICONOSCIMENTO ATTIVITA' (ultimi 300):\n")
        try {
            val lines = File(filesDir, "ar_events.txt").readLines()
            sb.append(lines.takeLast(300).joinToString("\n")).append("\n")
        } catch (e: Exception) { sb.append("(vuoto)\n") }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Pickup Dati — export")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        startActivity(Intent.createChooser(send, "Condividi export Pickup"))
    }
}
