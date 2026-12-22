package it.sonda.pickup

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.reflect.KClass

/** ANALISI FITBIT 2.0 — banco di prova per EVO 4.0.
 *  Tre pagine: HOME (i dati di oggi, chiari), DATI (sessioni rilevate,
 *  confronti, basi Sonda: Health Connect completo + API Google, soglie,
 *  log, export su file), CANALE (istantanee verso Supabase che Yoghi
 *  legge quando Nicola chiede un'analisi). */
class MainActivity : ComponentActivity() {
    companion object { const val ANON_DEFAULT = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InZwYmlmcXFlbmVrdmhnYmRlYW93Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTUwNjk0OTksImV4cCI6MjExMDY0NTQ5OX0.fIpXVxaxWnCTei5Ftgak-lf38yXh5k90KeUragZuczs" }

    private lateinit var pageHome: LinearLayout
    private lateinit var pageDati: LinearLayout
    private lateinit var pageCanale: LinearLayout
    private lateinit var dashView: TextView
    private lateinit var statusView: TextView
    private lateinit var sessionsView: TextView
    private lateinit var hcView: TextView
    private lateinit var hcAllView: TextView
    private lateinit var apiLog: TextView
    private lateinit var logsView: TextView
    private lateinit var soglieMsg: TextView
    private lateinit var canaleMsg: TextView
    private lateinit var cidEt: EditText
    private lateinit var csecEt: EditText
    private lateinit var sbUrlEt: EditText
    private lateinit var sbAnonEt: EditText
    private lateinit var sbTokenEt: EditText
    private var apiSummary = JSONObject()
    private var hcCounts = JSONObject()
    private val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.ITALY)
    private val fmtDay = SimpleDateFormat("dd/MM", Locale.ITALY)

    private val hcPerms = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(WeightRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(RestingHeartRateRecord::class),
        HealthPermission.getReadPermission(RespiratoryRateRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(StepsCadenceRecord::class),
        HealthPermission.getReadPermission(FloorsClimbedRecord::class),
        HealthPermission.getReadPermission(ElevationGainedRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class)
    )
    private val hcContract = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { refreshAll() }

    private val runtimePerms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { startMonitor() }

    private fun tv(text: String, size: Float = 14f): TextView {
        val t = TextView(this); t.text = text; t.textSize = size; t.setPadding(8, 6, 8, 6); return t
    }
    private fun btn(label: String, onClick: () -> Unit): Button {
        val b = Button(this); b.text = label; b.setOnClickListener { onClick() }; return b
    }
    private fun et(hint: String, value: String): EditText {
        val e = EditText(this); e.hint = hint; e.setText(value); e.textSize = 13f; return e
    }
    private fun page(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("pickup", Context.MODE_PRIVATE)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 24, 24, 24) }
        root.addView(tv("ANALISI FITBIT", 20f))
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.addView(btn("HOME") { showPage(0) })
        tabs.addView(btn("DATI") { showPage(1) })
        tabs.addView(btn("CANALE") { showPage(2) })
        root.addView(tabs)

        // ---------- HOME ----------
        pageHome = page()
        dashView = tv("Carico i dati di oggi…", 15f); pageHome.addView(dashView)
        statusView = tv("—"); pageHome.addView(statusView)
        pageHome.addView(btn("AGGIORNA HOME") { refreshAll() })
        pageHome.addView(btn("AVVIA MONITORAGGIO 24/7") { askPermsThenStart() })
        pageHome.addView(btn("FERMA MONITORAGGIO") {
            startService(Intent(this, MonitorService::class.java).setAction(MonitorService.ACTION_STOP))
            refreshAll()
        })
        pageHome.addView(btn("PERMESSI HEALTH CONNECT") { hcContract.launch(hcPerms) })
        root.addView(pageHome)

        // ---------- DATI ----------
        pageDati = page()
        pageDati.addView(tv("SESSIONI RILEVATE IN AUTOMATICO", 16f))
        sessionsView = tv("—"); pageDati.addView(sessionsView)
        pageDati.addView(btn("CONFRONTO: COSA HA REGISTRATO GOOGLE HEALTH (7 giorni)") { confrontoHc() })
        hcView = tv(""); pageDati.addView(hcView)
        pageDati.addView(tv("HEALTH CONNECT — TUTTI I TIPI (30 giorni)", 16f))
        pageDati.addView(btn("CONTA TUTTI I TIPI") { contaTuttiTipi() })
        hcAllView = tv(""); pageDati.addView(hcAllView)
        pageDati.addView(tv("API GOOGLE HEALTH (base Sonda)", 16f))
        pageDati.addView(tv("Client OAuth «Desktop» del progetto Google Cloud (lo stesso della Sonda). ID e secret restano solo in questa app."))
        cidEt = et("Client ID", GoogleApi.savedCid(this)); pageDati.addView(cidEt)
        csecEt = et("Client secret", GoogleApi.savedCsec(this)); pageDati.addView(csecEt)
        pageDati.addView(btn("COLLEGA GOOGLE (consenso)") {
            GoogleApi.saveCredentials(this, cidEt.text.toString().trim(), csecEt.text.toString().trim())
            GoogleApi.connect(this)
        })
        pageDati.addView(btn("SCARICA CAMPIONI (tutti i tipi)") {
            apiLog.text = "Scarico…"
            lifecycleScope.launch {
                val (txt, summary) = GoogleApi.fetchAll(this@MainActivity)
                apiSummary = summary
                apiLog.text = txt
            }
        })
        apiLog = tv("API: in attesa."); pageDati.addView(apiLog)
        pageDati.addView(tv("SOGLIE DELLA RILEVAZIONE", 16f))
        val eConfirm = et("Minuti di attivita' per confermare la sessione (ora: ${prefs.getInt("thr_confirm_min", 5)})", prefs.getInt("thr_confirm_min", 5).toString())
        val eClose = et("Minuti di fermo per chiudere (ora: ${prefs.getInt("thr_close_min", 3)})", prefs.getInt("thr_close_min", 3).toString())
        val eCad = et("Cadenza minima, passi/min (ora: ${prefs.getInt("thr_cadence", 45)})", prefs.getInt("thr_cadence", 45).toString())
        val ePath = et("Percorso GPS per dire FUORI, metri (ora: ${prefs.getInt("thr_path_m", 150)})", prefs.getInt("thr_path_m", 150).toString())
        pageDati.addView(eConfirm); pageDati.addView(eClose); pageDati.addView(eCad); pageDati.addView(ePath)
        soglieMsg = tv(""); pageDati.addView(soglieMsg)
        pageDati.addView(btn("SALVA SOGLIE") {
            val ed = prefs.edit()
            ed.putInt("thr_confirm_min", eConfirm.text.toString().toIntOrNull() ?: 5)
            ed.putInt("thr_close_min", eClose.text.toString().toIntOrNull() ?: 3)
            ed.putInt("thr_cadence", eCad.text.toString().toIntOrNull() ?: 45)
            ed.putInt("thr_path_m", ePath.text.toString().toIntOrNull() ?: 150)
            ed.apply()
            soglieMsg.text = "Soglie salvate: il motore le usa dal giro successivo (30 s)."
        })
        pageDati.addView(tv("DIARIO DEL MOTORE + EVENTI (ultime righe)", 16f))
        pageDati.addView(btn("AGGIORNA LOG") { renderLogs() })
        logsView = tv(""); pageDati.addView(logsView)
        pageDati.addView(btn("EXPORT COMPLETO (file)") { exportFile() })
        root.addView(pageDati)

        // ---------- CANALE ----------
        pageCanale = page()
        pageCanale.addView(tv("CANALE VERSO YOGHI", 16f))
        pageCanale.addView(tv("Da qui l'app manda un'istantanea dei dati (stato, sessioni, diario del motore, eventi) sul tuo database Supabase. Quando dirai a Yoghi «fai un'analisi», lui la legge da li' e studia come si comportano i dati, per migliorare l'elaborazione in vista di EVO 4.0. L'app puo' solo inviare, mai leggere."))
        sbUrlEt = et("Indirizzo Supabase", prefs.getString("sb_url", "https://vpbifqqenekvhgbdeaow.supabase.co") ?: "")
        sbAnonEt = et("Chiave anon Supabase", prefs.getString("sb_anon", ANON_DEFAULT) ?: ANON_DEFAULT)
        sbTokenEt = et("Codice canale (te lo da' Yoghi)", prefs.getString("sb_token", "") ?: "")
        pageCanale.addView(sbUrlEt); pageCanale.addView(sbAnonEt); pageCanale.addView(sbTokenEt)
        pageCanale.addView(btn("SALVA IMPOSTAZIONI CANALE") {
            prefs.edit().putString("sb_url", sbUrlEt.text.toString().trim())
                .putString("sb_anon", sbAnonEt.text.toString().trim())
                .putString("sb_token", sbTokenEt.text.toString().trim()).apply()
            canaleMsg.text = "Impostazioni canale salvate."
        })
        val cbAuto = CheckBox(this); cbAuto.text = "Invia da sola un'istantanea a ogni fine sessione"
        cbAuto.isChecked = prefs.getBoolean("auto_send", false)
        cbAuto.setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("auto_send", checked).apply() }
        pageCanale.addView(cbAuto)
        pageCanale.addView(btn("INVIA ISTANTANEA ORA") {
            canaleMsg.text = "Invio in corso…"
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) { ChannelUploader(this@MainActivity).send() }
                canaleMsg.text = res
            }
        })
        canaleMsg = tv(canaleStatoTesto()); pageCanale.addView(canaleMsg)
        root.addView(pageCanale)

        val scroll = ScrollView(this); scroll.addView(root)
        setContentView(scroll)
        GoogleApi.init { msg -> runOnUiThread { if (::apiLog.isInitialized) apiLog.text = msg } }
        showPage(0)
        refreshAll()
    }

    private fun canaleStatoTesto(): String {
        val last = getSharedPreferences("pickup", Context.MODE_PRIVATE).getLong("sb_last_ok", 0L)
        return if (last > 0) "Ultimo invio riuscito: ${fmt.format(Date(last))}" else "Nessun invio ancora riuscito."
    }

    private fun showPage(i: Int) {
        pageHome.visibility = if (i == 0) View.VISIBLE else View.GONE
        pageDati.visibility = if (i == 1) View.VISIBLE else View.GONE
        pageCanale.visibility = if (i == 2) View.VISIBLE else View.GONE
        if (i == 1) { renderSessions(); renderLogs() }
    }

    override fun onResume() {
        super.onResume()
        GoogleApi.onResumeHook(this)
        refreshAll()
    }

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
        refreshAll()
    }

    private fun refreshAll() {
        refreshStatus()
        renderSessions()
        loadDashboard()
    }

    private fun refreshStatus() {
        try {
            val running = getSharedPreferences("pickup", Context.MODE_PRIVATE).getBoolean("running", false)
            val f = File(filesDir, "status.json")
            if (f.exists()) {
                val o = JSONObject(f.readText())
                statusView.text = "Monitoraggio: ${if (running) "ATTIVO" else "FERMO"} · Attività: ${o.optString("attivita")} · ${o.optString("stato")}\n" +
                    "Battito dal vivo: ${if (o.optBoolean("hr_collegato")) o.optInt("hr").toString() + " bpm" else "Fitbit non collegato"} · Pacchetti registrati: ${o.optInt("pacchetti")}\n" +
                    o.optString("hc")
            } else statusView.text = "Monitoraggio: ${if (running) "ATTIVO" else "FERMO"}"
        } catch (e: Exception) { statusView.text = "Stato non leggibile: ${e.message}" }
    }

    // ---------- HOME: i dati di oggi da Health Connect ----------
    private fun loadDashboard() {
        lifecycleScope.launch {
            val sb = StringBuilder()
            try {
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                val zone = ZoneId.systemDefault()
                val startDay = LocalDate.now().atStartOfDay(zone).toInstant()
                val now = Instant.now()
                val range = TimeRangeFilter.between(startDay, now)
                val steps = client.readRecords(ReadRecordsRequest(StepsRecord::class, range)).records.sumOf { it.count }
                val dist = client.readRecords(ReadRecordsRequest(DistanceRecord::class, range)).records.sumOf { it.distance.inMeters }
                val kcal = client.readRecords(ReadRecordsRequest(TotalCaloriesBurnedRecord::class, range)).records.sumOf { it.energy.inKilocalories }
                val hrRecs = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range)).records
                val hrSamples = hrRecs.flatMap { it.samples }
                val hrLast = hrSamples.maxByOrNull { it.time }?.beatsPerMinute
                val hrAvg = if (hrSamples.isNotEmpty()) hrSamples.sumOf { it.beatsPerMinute } / hrSamples.size else null
                val week = TimeRangeFilter.between(now.minusSeconds(7 * 86_400), now)
                val rest = client.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, week)).records.maxByOrNull { it.time }?.beatsPerMinute
                val sleep = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(now.minusSeconds(36 * 3600), now))).records.maxByOrNull { it.endTime }
                val weight = client.readRecords(ReadRecordsRequest(WeightRecord::class, TimeRangeFilter.between(now.minusSeconds(30L * 86_400), now))).records.maxByOrNull { it.time }
                val spo2 = client.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, week)).records.maxByOrNull { it.time }
                sb.append("OGGI\n")
                sb.append("Passi: $steps · Distanza: ${Math.round(dist)} m · Calorie totali: ${Math.round(kcal)} kcal\n")
                sb.append("Battito: ${hrLast?.toString() ?: "—"} bpm (ultimo) · medio ${hrAvg?.toString() ?: "—"} · a riposo ${rest?.toString() ?: "—"}\n")
                if (sleep != null) {
                    val mins = (sleep.endTime.epochSecond - sleep.startTime.epochSecond) / 60
                    sb.append("Sonno: ${fmt.format(Date.from(sleep.startTime))} → ${fmt.format(Date.from(sleep.endTime))} (${mins / 60}h ${mins % 60}m, ${sleep.stages.size} fasi)\n")
                } else sb.append("Sonno: nessun dato recente\n")
                sb.append("Peso: ${weight?.let { String.format(Locale.ITALY, "%.1f kg (%s)", it.weight.inKilograms, fmtDay.format(Date.from(it.time))) } ?: "—"}")
                sb.append(" · SpO2: ${spo2?.let { "${it.percentage.value}%" } ?: "—"}")
            } catch (e: Exception) {
                sb.append("Dati di oggi non leggibili: ${e.message}\nConcedi i permessi Health Connect dal pulsante in Home.")
            }
            dashView.text = sb.toString()
        }
    }

    // ---------- DATI ----------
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
                sb.append("\nConfronta orari e durate con le sessioni rilevate qui sopra: devono coincidere. Le differenze sono ciò che dobbiamo capire prima di portare la rilevazione in EVO.")
                hcView.text = sb.toString()
            } catch (e: Exception) { hcView.text = "Health Connect non leggibile: ${e.message}. Concedi i permessi dal pulsante in Home." }
        }
    }

    private suspend fun <T : Record> countType(client: HealthConnectClient, klass: KClass<T>): Pair<Int, Set<String>> {
        val end = Instant.now(); val start = end.minusSeconds(30L * 86_400)
        val res = client.readRecords(ReadRecordsRequest(klass, TimeRangeFilter.between(start, end)))
        return res.records.size to res.records.map { it.metadata.dataOrigin.packageName }.toSet()
    }

    private fun contaTuttiTipi() {
        hcAllView.text = "Conto tutti i tipi (30 giorni)…"
        lifecycleScope.launch {
            val sb = StringBuilder()
            val counts = JSONObject()
            try {
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                val granted = PermissionController.getInstance(this@MainActivity).getGrantedPermissions()
                suspend fun add(name: String, perm: KClass<*>, block: suspend () -> Pair<Int, Set<String>>) {
                    if (!granted.contains(HealthPermission.getReadPermission(perm as KClass<out Record>))) { sb.append("$name: permesso non concesso\n"); return }
                    try {
                        val (n, src) = block()
                        counts.put(name, n)
                        sb.append("$name: $n record · fonti: ${src.joinToString()}\n")
                    } catch (e: Exception) { sb.append("$name: ERRORE ${e.message}\n") }
                }
                add("Passi", StepsRecord::class) { countType(client, StepsRecord::class) }
                add("Battito", HeartRateRecord::class) { countType(client, HeartRateRecord::class) }
                add("HRV RMSSD", HeartRateVariabilityRmssdRecord::class) { countType(client, HeartRateVariabilityRmssdRecord::class) }
                add("Sonno", SleepSessionRecord::class) { countType(client, SleepSessionRecord::class) }
                add("Peso", WeightRecord::class) { countType(client, WeightRecord::class) }
                add("SpO2", OxygenSaturationRecord::class) { countType(client, OxygenSaturationRecord::class) }
                add("FC riposo", RestingHeartRateRecord::class) { countType(client, RestingHeartRateRecord::class) }
                add("Respiro", RespiratoryRateRecord::class) { countType(client, RespiratoryRateRecord::class) }
                add("Allenamenti", ExerciseSessionRecord::class) { countType(client, ExerciseSessionRecord::class) }
                add("Calorie totali", TotalCaloriesBurnedRecord::class) { countType(client, TotalCaloriesBurnedRecord::class) }
                add("Calorie attive", ActiveCaloriesBurnedRecord::class) { countType(client, ActiveCaloriesBurnedRecord::class) }
                add("Distanza", DistanceRecord::class) { countType(client, DistanceRecord::class) }
                add("Velocita'", SpeedRecord::class) { countType(client, SpeedRecord::class) }
                add("Cadenza passi", StepsCadenceRecord::class) { countType(client, StepsCadenceRecord::class) }
                add("Piani", FloorsClimbedRecord::class) { countType(client, FloorsClimbedRecord::class) }
                add("Dislivello", ElevationGainedRecord::class) { countType(client, ElevationGainedRecord::class) }
                add("Grasso corporeo", BodyFatRecord::class) { countType(client, BodyFatRecord::class) }
                hcCounts = counts
            } catch (e: Exception) { sb.append("Errore: ${e.message}") }
            hcAllView.text = sb.toString()
        }
    }

    private fun renderLogs() {
        val sb = StringBuilder()
        try {
            val lines = File(filesDir, "engine_log.txt").readLines()
            sb.append("DIARIO DEL MOTORE (ultime 25):\n").append(lines.takeLast(25).joinToString("\n")).append("\n\n")
        } catch (e: Exception) { sb.append("Diario vuoto.\n\n") }
        try {
            val lines = File(filesDir, "ar_events.txt").readLines()
            sb.append("EVENTI ATTIVITA' (ultimi 25, epoch,tipo,transizione):\n").append(lines.takeLast(25).joinToString("\n"))
        } catch (e: Exception) { sb.append("Nessun evento attivita'.") }
        logsView.text = sb.toString()
    }

    private fun exportFile() {
        val root = JSONObject()
        root.put("app", "Analisi Fitbit 2.0")
        root.put("exportedAt", System.currentTimeMillis())
        try { root.put("stato", JSONObject(File(filesDir, "status.json").readText())) } catch (e: Exception) { }
        try {
            val arr = JSONArray()
            val f = File(filesDir, "sessions.jsonl")
            if (f.exists()) f.readLines().filter { it.isNotBlank() }.forEach { arr.put(JSONObject(it)) }
            root.put("sessioni", arr)
        } catch (e: Exception) { }
        root.put("api_google", apiSummary)
        root.put("hc_conteggi", hcCounts)
        try { root.put("log_motore", File(filesDir, "engine_log.txt").readLines().takeLast(200).joinToString("\n")) } catch (e: Exception) { }
        try { root.put("eventi_attivita", File(filesDir, "ar_events.txt").readLines().takeLast(300).joinToString("\n")) } catch (e: Exception) { }
        try { root.put("pacchetti_battito", File(filesDir, "hr_packets.txt").readLines().takeLast(5000).joinToString("\n")) } catch (e: Exception) { }
        try {
            val dir = File(cacheDir, "export").apply { mkdirs() }
            val f = File(dir, "export-analisi-fitbit.json")
            f.writeText(root.toString(2))
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "it.sonda.pickup.fileprovider", f)
            val i = Intent(Intent.ACTION_SEND).setType("application/json")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, "Export Analisi Fitbit"))
        } catch (e: Exception) {
            val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, root.toString())
            startActivity(Intent.createChooser(i, "Export Analisi Fitbit"))
        }
    }
}
