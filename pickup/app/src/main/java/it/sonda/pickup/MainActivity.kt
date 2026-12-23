package it.sonda.pickup

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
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
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WheelchairPushesRecord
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
    private lateinit var candidatiView: TextView
    private lateinit var hcView: TextView
    private lateinit var markerView: TextView
    private lateinit var controlliView: TextView
    private lateinit var hcAllView: TextView
    private lateinit var hcSweepView: TextView
    private var hcAllRecords = JSONArray()
    private lateinit var apiLog: TextView
    private lateinit var mdTokenEt: EditText
    private lateinit var mdLog: TextView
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
        HealthPermission.getReadPermission(BodyFatRecord::class),
        HealthPermission.getReadPermission(Vo2MaxRecord::class),
        HealthPermission.getReadPermission(SkinTemperatureRecord::class),
        HealthPermission.getReadPermission(HydrationRecord::class),
        HealthPermission.getReadPermission(NutritionRecord::class),
        HealthPermission.getReadPermission(BasalMetabolicRateRecord::class),
        HealthPermission.getReadPermission(HeightRecord::class),
        HealthPermission.getReadPermission(BodyTemperatureRecord::class),
        HealthPermission.getReadPermission(BasalBodyTemperatureRecord::class),
        HealthPermission.getReadPermission(BloodGlucoseRecord::class),
        HealthPermission.getReadPermission(BloodPressureRecord::class),
        HealthPermission.getReadPermission(BodyWaterMassRecord::class),
        HealthPermission.getReadPermission(BoneMassRecord::class),
        HealthPermission.getReadPermission(LeanBodyMassRecord::class),
        HealthPermission.getReadPermission(CyclingPedalingCadenceRecord::class),
        HealthPermission.getReadPermission(PowerRecord::class),
        HealthPermission.getReadPermission(WheelchairPushesRecord::class)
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
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 24, 24, 240) }
        // Titolo e schede stanno nell'intestazione fissa (vedi setContentView
        // piu' sotto): qui nel contenuto scorrevole restano solo le pagine.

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
        pageDati.addView(tv("RILEVAMENTI AUTOMATICI — verifica di congruenza", 16f))
        pageDati.addView(tv("Le sessioni che il motore ha rilevato da solo, con gli indizi che le hanno prodotte e una lettura di congruenza: servono a capire se una «camminata» era una camminata vera e uno «sforzo» una sala pesi vera. La lettura è automatica, dagli indizi: la parola finale è la tua."))
        sessionsView = tv("—"); pageDati.addView(sessionsView)
        pageDati.addView(tv("CANDIDATI SCARTATI (iniziati e non confermati)", 16f))
        pageDati.addView(tv("Rilevamenti partiti ma morti prima dei minuti di conferma: se qui c'è un tuo allenamento vero, la soglia va rivista."))
        candidatiView = tv("—"); pageDati.addView(candidatiView)
        pageDati.addView(btn("CONFRONTO: COSA HA REGISTRATO GOOGLE HEALTH (7 giorni)") { confrontoHc() })
        hcView = tv(""); pageDati.addView(hcView)
        pageDati.addView(tv("CONTROLLO MANUALE (solo verifica dell'automatico)", 16f))
        pageDati.addView(tv("Segni tu inizio e fine dell'attività: alla chiusura l'app confronta la tua finestra con le sessioni che il motore ha rilevato da solo e dice se l'avrebbe presa, e con quali dati (passi, battito, pacchetti)."))
        pageDati.addView(btn("INIZIO PESI (controllo)") { startMarker("PESI") })
        pageDati.addView(btn("FINE PESI → CONFRONTA") { endMarker("PESI") })
        pageDati.addView(btn("INIZIO CARDIO (controllo)") { startMarker("CARDIO") })
        pageDati.addView(btn("FINE CARDIO → CONFRONTA") { endMarker("CARDIO") })
        markerView = tv(""); pageDati.addView(markerView)
        controlliView = tv(""); pageDati.addView(controlliView)
        pageDati.addView(tv("HEALTH CONNECT — TUTTI I TIPI (30 giorni)", 16f))
        pageDati.addView(btn("CONTA TUTTI I TIPI") { contaTuttiTipi() })
        hcAllView = tv(""); pageDati.addView(hcAllView)
        pageDati.addView(btn("LEGGI TUTTI I RECORD HC (30 giorni, dettaglio per l'export)") { leggiTuttiRecord() })
        hcSweepView = tv(""); pageDati.addView(hcSweepView)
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
        pageDati.addView(btn("TRACCE TCX (GPS+HR DEGLI ALLENAMENTI)") {
            apiLog.text = "Scarico le tracce TCX degli ultimi allenamenti…"
            lifecycleScope.launch { apiLog.text = GoogleApi.exportTcx(this@MainActivity) }
        })
        apiLog = tv("API: in attesa."); pageDati.addView(apiLog)
        pageDati.addView(tv("VIA 5 · CHIAVI MOBILEDATA (prova canale diretto)", 16f))
        pageDati.addView(tv("Prova del quarto canale: incolla qui il token della tua sessione web Fitbit (il valore del cookie oauth_access_token, o il cookie intero). L'app scarica da sola elenco dispositivi e chiavi del tracker. Le chiavi restano solo su questo telefono: a Yoghi, via Canale, arrivano solo id e scadenze."))
        mdTokenEt = et("Token sessione Fitbit (oauth_access_token)", MdKeys.savedToken(this)); pageDati.addView(mdTokenEt)
        pageDati.addView(btn("PROVA CHIAVI (VIA 5)") {
            mdLog.text = "Interrogo le API dispositivi Fitbit…"
            lifecycleScope.launch { mdLog.text = MdKeys.prova(this@MainActivity, mdTokenEt.text.toString()) }
        })
        mdLog = tv("Via 5: in attesa."); pageDati.addView(mdLog)
        pageDati.addView(tv("SOGLIE DELLA RILEVAZIONE", 16f))
        val eConfirm = et("Minuti di attivita' per confermare la sessione (ora: ${prefs.getInt("thr_confirm_min", 5)})", prefs.getInt("thr_confirm_min", 5).toString())
        val eClose = et("Minuti di fermo per chiudere (ora: ${prefs.getInt("thr_close_min", 3)})", prefs.getInt("thr_close_min", 3).toString())
        val eCad = et("Cadenza minima, passi/min (ora: ${prefs.getInt("thr_cadence", 45)})", prefs.getInt("thr_cadence", 45).toString())
        val ePath = et("Percorso GPS per dire FUORI, metri (ora: ${prefs.getInt("thr_path_m", 150)})", prefs.getInt("thr_path_m", 150).toString())
        val eHr = et("Soglia battito sforzo, bpm (ora: ${prefs.getInt("thr_hr_bpm", 100)})", prefs.getInt("thr_hr_bpm", 100).toString())
        pageDati.addView(eConfirm); pageDati.addView(eClose); pageDati.addView(eCad); pageDati.addView(ePath); pageDati.addView(eHr)
        soglieMsg = tv(""); pageDati.addView(soglieMsg)
        pageDati.addView(btn("SALVA SOGLIE") {
            val ed = prefs.edit()
            ed.putInt("thr_confirm_min", eConfirm.text.toString().toIntOrNull() ?: 5)
            ed.putInt("thr_close_min", eClose.text.toString().toIntOrNull() ?: 3)
            ed.putInt("thr_cadence", eCad.text.toString().toIntOrNull() ?: 45)
            ed.putInt("thr_path_m", ePath.text.toString().toIntOrNull() ?: 150)
            ed.putInt("thr_hr_bpm", eHr.text.toString().toIntOrNull() ?: 100)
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

        // Barra delle schede FISSA IN BASSO (FrameLayout): nella 2.9
        // l'intestazione fissa in alto, pur presente nel codice compilato
        // (verificato nel dex), sul telefono di Nicola non si vedeva; la
        // barra in basso con sfondo scuro e' inequivocabile in ogni schermata.
        val frame = android.widget.FrameLayout(this)
        val scroll = ScrollView(this); scroll.addView(root)
        frame.addView(scroll)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(android.graphics.Color.rgb(38, 38, 38))
            setPadding(10, 10, 10, 10)
        }
        bar.addView(btn("HOME") { showPage(0) })
        bar.addView(btn("DATI") { showPage(1) })
        bar.addView(btn("CANALE") { showPage(2) })
        val barLp = android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        )
        barLp.gravity = android.view.Gravity.BOTTOM
        frame.addView(bar, barLp)
        setContentView(frame)
        // Margini di sistema (2.11): con targetSdk 35+ Android disegna
        // l'app a tutto schermo DIETRO la barra di stato e la barra di
        // navigazione Samsung: era questa la causa di tutto — l'intestazione
        // fissa della 2.9 finiva coperta in alto, la barra della 2.10
        // coperta in basso e la prima riga della dashboard tagliata.
        // Applicando gli insets come padding del contenitore, tutta
        // l'interfaccia sta dentro l'area visibile.
        frame.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(
                insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom
            )
            insets
        }
        GoogleApi.init { msg -> runOnUiThread { if (::apiLog.isInitialized) apiLog.text = msg } }
        showPage(0)
        refreshAll()
    }

    private fun canaleStatoTesto(): String {
        val last = getSharedPreferences("pickup", Context.MODE_PRIVATE).getLong("sb_last_ok", 0L)
        val base = if (last > 0) "Ultimo invio riuscito: ${fmt.format(Date(last))}" else "Nessun invio ancora riuscito."
        val n = ChannelUploader(this).outboxCount()
        return if (n > 0) "$base\nIstantanee in coda: $n — l'app riprova da sola finche' non passano." else base
    }

    private fun showPage(i: Int) {
        pageHome.visibility = if (i == 0) View.VISIBLE else View.GONE
        pageDati.visibility = if (i == 1) View.VISIBLE else View.GONE
        pageCanale.visibility = if (i == 2) View.VISIBLE else View.GONE
        if (i == 1) { renderSessions(); renderCandidati(); renderLogs(); renderMarkers(); renderControlli() }
    }

    override fun onResume() {
        super.onResume()
        GoogleApi.onResumeHook(this)
        // Coda canale (2.16): aprire l'app ritenta le istantanee accodate.
        lifecycleScope.launch {
            try { withContext(Dispatchers.IO) { ChannelUploader(this@MainActivity).flushOutbox() } } catch (e: Exception) { }
            if (::canaleMsg.isInitialized) canaleMsg.text = canaleStatoTesto()
        }
        refreshAll()
        uiHandler.removeCallbacks(autoRefresh)
        uiHandler.post(autoRefresh)
    }

    override fun onPause() {
        super.onPause()
        uiHandler.removeCallbacks(autoRefresh)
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
        renderCandidati()
        loadDashboard()
    }

    // Freschezza dati: verde <=10 s, giallo <=30 s, rosso oltre.
    private fun etaTxt(ms: Long): String = when {
        ms < 0 -> "—"
        ms < 60_000 -> "${ms / 1000} s fa"
        ms < 3_600_000 -> "${ms / 60_000} min fa"
        else -> "${ms / 3_600_000} h fa"
    }

    private fun etaColor(ms: Long): Int = when {
        ms < 0 -> Color.GRAY
        ms <= 10_000 -> Color.rgb(0, 150, 0)
        ms <= 30_000 -> Color.rgb(205, 135, 0)
        else -> Color.RED
    }

    private fun SpannableStringBuilder.colored(t: String, ageMs: Long) {
        val s = length
        append(t)
        setSpan(ForegroundColorSpan(etaColor(ageMs)), s, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun refreshStatus() {
        try {
            val running = getSharedPreferences("pickup", Context.MODE_PRIVATE).getBoolean("running", false)
            val f = File(filesDir, "status.json")
            if (f.exists()) {
                val o = JSONObject(f.readText())
                val now = System.currentTimeMillis()
                val sb = SpannableStringBuilder()
                sb.append("Monitoraggio: ${if (running) "ATTIVO" else "FERMO"} · Attività: ${o.optString("attivita")} · ${o.optString("stato")}\n")
                sb.append("Battito dal vivo: ${if (o.optBoolean("hr_collegato")) o.optInt("hr").toString() + " bpm" else "Fitbit non collegato"} · Pacchetti registrati: ${o.optInt("pacchetti")}")
                val hrTs = o.optLong("hr_ts", 0)
                if (hrTs > 0) { sb.append(" · "); sb.colored(etaTxt(now - hrTs), now - hrTs) }
                sb.append("\n")
                sb.append(o.optString("hc"))
                val hcTs = o.optLong("hc_steps_ts", 0)
                if (hcTs > 0) { sb.append(" · dati passi di "); sb.colored(etaTxt(now - hcTs), now - hcTs) }
                val apiTs = o.optLong("api_ts", 0)
                if (apiTs > 0) {
                    sb.append("\nAPI Google: aggiornati ")
                    sb.colored(etaTxt(now - apiTs), now - apiTs)
                    val info = o.optString("api_info")
                    if (info.isNotEmpty()) sb.append(" · $info")
                }
                val sd = o.optString("sync_ritardo_txt")
                if (sd.isNotEmpty()) sb.append("\nSync Google: $sd")
                statusView.text = sb
            } else statusView.text = "Monitoraggio: ${if (running) "ATTIVO" else "FERMO"}"
        } catch (e: Exception) { statusView.text = "Stato non leggibile: ${e.message}" }
    }

    // Aggiornamento automatico della Home: stato ogni 5 s, dashboard ogni 15 s.
    private val uiHandler = Handler(Looper.getMainLooper())
    private var uiTicks = 0
    private val autoRefresh = object : Runnable {
        override fun run() {
            try {
                refreshStatus()
                uiTicks++
                if (uiTicks % 3 == 0 && ::pageHome.isInitialized && pageHome.visibility == View.VISIBLE) loadDashboard()
            } catch (e: Exception) { }
            uiHandler.postDelayed(this, 5_000)
        }
    }

    // ---------- HOME: dashboard completa (primari + secondari) ----------
    private fun loadDashboard() {
        dashView.text = "Lettura completa da Health Connect…"
        lifecycleScope.launch {
            val sb = SpannableStringBuilder()
            try {
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                val zone = ZoneId.systemDefault()
                val startDay = LocalDate.now().atStartOfDay(zone).toInstant()
                val now = Instant.now()
                val range = TimeRangeFilter.between(startDay, now)
                val week = TimeRangeFilter.between(now.minusSeconds(7 * 86_400), now)
                val month = TimeRangeFilter.between(now.minusSeconds(30L * 86_400), now)
                val quarter = TimeRangeFilter.between(now.minusSeconds(90L * 86_400), now)
                suspend fun <T : androidx.health.connect.client.records.Record> oggi(k: kotlin.reflect.KClass<T>) =
                    client.readRecords(ReadRecordsRequest(k, range)).records
                suspend fun <T : androidx.health.connect.client.records.Record> ultimi(k: kotlin.reflect.KClass<T>, tr: TimeRangeFilter) =
                    client.readRecords(ReadRecordsRequest(k, tr)).records
                fun d(i: Instant) = fmtDay.format(Date.from(i))
                fun kg(v: Double) = String.format(Locale.ITALY, "%.1f", v)

                // Versione REALE dal pacchetto installato (2.19): mai una
                // stringa scritta a mano — la 2.18 mostrava «2.17» perche'
                // l'etichetta era rimasta quella vecchia pur essendo
                // installata la versione nuova (video di Nicola, 23/12).
                val verApp = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
                sb.append("══ ANALISI FITBIT $verApp · PRIMARI (oggi, salvo data indicata) ══\n")
                val stepsRec = oggi(StepsRecord::class)
                // Totale ufficiale Health Connect (deduplicato: niente doppi
                // conteggi da record sovrapposti), come fa Google Health.
                val passiUfficiali = try {
                    client.aggregate(androidx.health.connect.client.request.AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range))[StepsRecord.COUNT_TOTAL] ?: stepsRec.sumOf { it.count }
                } catch (e: Exception) { stepsRec.sumOf { it.count } }
                sb.append("Passi: $passiUfficiali")
                val passiTs = stepsRec.maxOfOrNull { it.endTime.toEpochMilli() } ?: 0L
                if (passiTs > 0) { val age = System.currentTimeMillis() - passiTs; sb.append(" · dati di "); sb.colored(etaTxt(age), age) }
                sb.append("\n")
                val perFonte = stepsRec.groupBy { it.metadata.dataOrigin.packageName }
                    .entries.map { it.key to it.value.sumOf { r -> r.count } }.sortedByDescending { it.second }
                sb.append("  grezzi per fonte: " + perFonte.joinToString(" · ") { "${it.first.substringAfterLast('.')} ${it.second}" } + "\n")
                val distUfficiale = try {
                    client.aggregate(androidx.health.connect.client.request.AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), range))[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: oggi(DistanceRecord::class).sumOf { it.distance.inMeters }
                } catch (e: Exception) { oggi(DistanceRecord::class).sumOf { it.distance.inMeters } }
                sb.append("Distanza: ${Math.round(distUfficiale)} m\n")
                val calTotUfficiale = try {
                    client.aggregate(androidx.health.connect.client.request.AggregateRequest(setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL), range))[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: oggi(TotalCaloriesBurnedRecord::class).sumOf { it.energy.inKilocalories }
                } catch (e: Exception) { oggi(TotalCaloriesBurnedRecord::class).sumOf { it.energy.inKilocalories } }
                // Nota: in questa versione della libreria le calorie attive non
                // hanno una metrica di aggregazione: resta la somma dei record.
                val calAttUfficiale = oggi(ActiveCaloriesBurnedRecord::class).sumOf { it.energy.inKilocalories }
                sb.append("Calorie totali: ${Math.round(calTotUfficiale)} kcal · attive: ${Math.round(calAttUfficiale)} kcal\n")
                val hrSamples = oggi(HeartRateRecord::class).flatMap { it.samples }
                if (hrSamples.isNotEmpty()) {
                    sb.append("Battito: ultimo ${hrSamples.maxByOrNull { it.time }?.beatsPerMinute} · medio ${hrSamples.sumOf { it.beatsPerMinute } / hrSamples.size} · max ${hrSamples.maxOf { it.beatsPerMinute }} bpm (${hrSamples.size} campioni)")
                    val hrAge = System.currentTimeMillis() - (hrSamples.maxOfOrNull { it.time.toEpochMilli() } ?: 0L)
                    sb.append(" · campione di "); sb.colored(etaTxt(hrAge), hrAge)
                    sb.append("\n")
                } else sb.append("Battito: —\n")
                val rest = ultimi(RestingHeartRateRecord::class, week).maxByOrNull { it.time }
                sb.append("Battito a riposo: ${rest?.let { "${it.beatsPerMinute} bpm (${d(it.time)})" } ?: "—"}\n")
                val hrv = ultimi(HeartRateVariabilityRmssdRecord::class, week).maxByOrNull { it.time }
                sb.append("HRV (RMSSD): ${hrv?.let { "${kg(it.heartRateVariabilityMillis)} ms (${d(it.time)})" } ?: "—"}\n")
                val spo2 = ultimi(OxygenSaturationRecord::class, week).maxByOrNull { it.time }
                if (spo2 != null) {
                    sb.append("SpO2: ${spo2.percentage.value}% (${d(spo2.time)})\n")
                } else {
                    // In Health Connect l'SpO2 non arriva: ripiego sull'ultimo
                    // valore scaricato dall'API Google (pagina Dati).
                    val hint = try { File(filesDir, "api_out/spo2_last.txt").readText().trim() } catch (e: Exception) { "" }
                    if (hint.contains("|")) {
                        val v = hint.substringBefore("|")
                        val ts = hint.substringAfter("|")
                        sb.append("SpO2: $v% (da API Google${if (ts.isNotEmpty()) ", campione del ${ts.take(10)}" else ""})\n")
                    } else {
                        sb.append("SpO2: — (in Health Connect non arriva: si scarica dall'API Google, pagina Dati)\n")
                    }
                }
                val resp = ultimi(RespiratoryRateRecord::class, week).maxByOrNull { it.time }
                sb.append("Frequenza respiratoria: ${resp?.let { "${it.rate} /min (${d(it.time)})" } ?: "—"}\n")
                // Temperatura notturna assoluta: solo dall'API Google.
                val tempHint = try { File(filesDir, "api_out/temp_last.txt").readText().trim() } catch (e: Exception) { "" }
                if (tempHint.count { it == '|' } >= 2) {
                    val tv = tempHint.split("|")
                    sb.append("Temperatura notturna (API): ${tv[0]} °C${if (tv[1].isNotEmpty()) " · baseline ${tv[1]} °C" else ""}${if (tv[2].isNotEmpty()) " · notte ${tv[2]}" else ""}\n")
                } else {
                    sb.append("Temperatura notturna (API): — (arriva dal download API, pagina Dati)\n")
                }
                val sleep = ultimi(SleepSessionRecord::class, TimeRangeFilter.between(now.minusSeconds(36 * 3600), now)).maxByOrNull { it.endTime }
                if (sleep != null) {
                    val mins = (sleep.endTime.epochSecond - sleep.startTime.epochSecond) / 60
                    sb.append("Sonno: ${fmt.format(Date.from(sleep.startTime))} → ${fmt.format(Date.from(sleep.endTime))} (${mins / 60}h ${mins % 60}m, ${sleep.stages.size} fasi)\n")
                } else sb.append("Sonno: nessun dato recente\n")
                val weight = ultimi(WeightRecord::class, quarter).maxByOrNull { it.time }
                sb.append("Peso: ${weight?.let { "${kg(it.weight.inKilograms)} kg (${d(it.time)})" } ?: "—"}\n")
                val allen = oggi(ExerciseSessionRecord::class)
                sb.append("Allenamenti oggi: ${allen.size}\n")

                sb.append("\n══ SECONDARI ══\n")
                sb.append("Dislivello: ${kg(oggi(ElevationGainedRecord::class).sumOf { it.elevation.inMeters })} m · Piani: ${oggi(FloorsClimbedRecord::class).sumOf { it.floors }.toInt()}\n")
                val vel = oggi(SpeedRecord::class).flatMap { it.samples }
                sb.append("Velocità max oggi: ${if (vel.isNotEmpty()) "${kg(vel.maxOf { it.speed.inMetersPerSecond } * 3.6)} km/h" else "—"}\n")
                val cad = oggi(StepsCadenceRecord::class).flatMap { it.samples }
                sb.append("Cadenza passi media: ${if (cad.isNotEmpty()) "${cad.sumOf { it.rate } / cad.size} /min" else "—"}\n")
                val fat = ultimi(BodyFatRecord::class, quarter).maxByOrNull { it.time }
                sb.append("Grasso corporeo: ${fat?.let { "${it.percentage.value}% (${d(it.time)})" } ?: "—"}\n")
                val vo2 = ultimi(Vo2MaxRecord::class, month).maxByOrNull { it.time }
                sb.append("VO2 max: ${vo2?.let { "${it.vo2MillilitersPerMinuteKilogram} ml/kg/min (${d(it.time)})" } ?: "—"}\n")
                val bmr = ultimi(BasalMetabolicRateRecord::class, month).maxByOrNull { it.time }
                sb.append("Metabolismo basale: ${bmr?.let { "${it.basalMetabolicRate.inKilocaloriesPerDay} kcal/giorno (${d(it.time)})" } ?: "—"}\n")
                val height = ultimi(HeightRecord::class, quarter).maxByOrNull { it.time }
                sb.append("Altezza: ${height?.let { "${it.height.inMeters} m" } ?: "—"}\n")
                val acqua = ultimi(BodyWaterMassRecord::class, quarter).maxByOrNull { it.time }
                val ossea = ultimi(BoneMassRecord::class, quarter).maxByOrNull { it.time }
                val magra = ultimi(LeanBodyMassRecord::class, quarter).maxByOrNull { it.time }
                sb.append("Acqua corporea: ${acqua?.let { "${kg(it.mass.inKilograms)} kg" } ?: "—"} · Massa ossea: ${ossea?.let { "${kg(it.mass.inKilograms)} kg" } ?: "—"} · Massa magra: ${magra?.let { "${kg(it.mass.inKilograms)} kg" } ?: "—"}\n")
                val pelle = ultimi(SkinTemperatureRecord::class, month).maxByOrNull { it.endTime }
                sb.append("Temperatura pelle: ${pelle?.let { "${it.deltas.size} variazioni (${d(it.endTime)})" } ?: "—"}\n")
                val tcorpo = ultimi(BodyTemperatureRecord::class, month).maxByOrNull { it.time }
                val tbas = ultimi(BasalBodyTemperatureRecord::class, month).maxByOrNull { it.time }
                sb.append("Temperatura corpo: ${tcorpo?.let { "${it.temperature.inCelsius} °C" } ?: "—"} · basale: ${tbas?.let { "${it.temperature.inCelsius} °C" } ?: "—"}\n")
                val idra = oggi(HydrationRecord::class)
                sb.append("Idratazione oggi: ${String.format(Locale.ITALY, "%.2f", idra.sumOf { it.volume.inLiters })} L (${idra.size} registrazioni)\n")
                val nutr = oggi(NutritionRecord::class)
                sb.append("Nutrizione oggi: ${Math.round(nutr.sumOf { it.energy?.inKilocalories ?: 0.0 })} kcal (${nutr.size} pasti)\n")
                val glic = ultimi(BloodGlucoseRecord::class, month).maxByOrNull { it.time }
                sb.append("Glicemia: ${glic?.let { "${it.level.inMillimolesPerLiter} mmol/L (${d(it.time)})" } ?: "—"}\n")
                val press = ultimi(BloodPressureRecord::class, month).maxByOrNull { it.time }
                sb.append("Pressione: ${press?.let { "${it.systolic.inMillimetersOfMercury}/${it.diastolic.inMillimetersOfMercury} mmHg (${d(it.time)})" } ?: "—"}\n")
                val pot = oggi(PowerRecord::class).flatMap { it.samples }
                sb.append("Potenza max oggi: ${if (pot.isNotEmpty()) "${pot.maxOf { it.power.inWatts }.toInt()} W" else "—"}\n")
                val ped = oggi(CyclingPedalingCadenceRecord::class).flatMap { it.samples }
                sb.append("Cadenza pedalata max: ${if (ped.isNotEmpty()) "${ped.maxOf { it.revolutionsPerMinute }.toInt()} rpm" else "—"}\n")
                sb.append("Spinte sedia a rotelle oggi: ${oggi(WheelchairPushesRecord::class).sumOf { it.count }}")
            } catch (e: Exception) {
                sb.append("Dati non leggibili: ${e.message}\nConcedi i permessi Health Connect dal pulsante in Home.")
            }
            dashView.text = sb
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
            for (line in lines.asReversed().take(12)) {
                val o = JSONObject(line)
                val tipo = o.optString("tipo"); val durata = o.optLong("durata_min")
                val passi = o.optInt("passi"); val percorso = o.optInt("percorso_m")
                val hrMedio = o.optInt("hr_medio"); val hrN = o.optInt("hr_campioni")
                sb.append("• ").append(tipo).append(" · ").append(o.optString("luogo"))
                    .append(" · ").append(fmt.format(Date(o.optLong("inizio")))).append(" → ").append(fmt.format(Date(o.optLong("fine"))))
                    .append(" · ").append(durata).append(" min · ").append(passi).append(" passi")
                if (hrN > 0) sb.append(" · HR medio ").append(hrMedio).append(", max ").append(o.optInt("hr_max"))
                sb.append(" · percorso ").append(percorso).append(" m\n")
                val zone = o.optJSONObject("zone")
                if (zone != null) {
                    sb.append("    Sforzo: 100-119 ").append(zone.optDouble("f100_119_min")).append(" min · 120-139 ").append(zone.optDouble("f120_139_min")).append(" min · ≥140 ").append(zone.optDouble("sopra140_min")).append(" min · carico ").append(o.optLong("carico"))
                    if (o.optDouble("respiro_medio", -1.0) > 0) sb.append(" · respiro medio ").append(o.optDouble("respiro_medio")).append("/min")
                    sb.append("\n")
                }
                // Indizi + lettura di congruenza (2.18)
                val cadenza = if (durata > 0 && passi >= 0) passi / durata else -1
                val sig = o.optJSONArray("segnali")
                val sigTxt = if (sig != null && sig.length() > 0) (0 until sig.length()).joinToString("+") { sig.optString(it) } else "n.d. (sessione di versione precedente)"
                sb.append("    Indizi: segnali ").append(sigTxt)
                if (cadenza >= 0) sb.append(" · cadenza media ").append(cadenza).append(" passi/min")
                sb.append("\n")
                val lettura = when (tipo) {
                    "CAMMINATA" -> when {
                        cadenza in 70..140 && percorso >= 150 -> "congruente con una camminata vera (passi e percorso coerenti)"
                        cadenza in 70..140 -> "congruente con camminata (cadenza giusta; percorso GPS corto o assente: al chiuso o segnale debole)"
                        cadenza in 0..49 -> "POCHI passi per una camminata: possibile falso positivo (telefono mosso senza camminare?)"
                        cadenza > 150 -> "cadenza da corsa: forse era corsa, non camminata"
                        else -> "congruenza non valutabile (passi non misurati)"
                    }
                    "CORSA" -> when {
                        cadenza >= 140 -> "congruente con una corsa vera"
                        cadenza in 0..139 -> "cadenza bassa per una corsa: forse camminata veloce"
                        else -> "congruenza non valutabile (passi non misurati)"
                    }
                    "SFORZO" -> when {
                        hrMedio >= 100 && cadenza in 0..49 -> "congruente con sala pesi: battito alto e telefono quasi fermo"
                        hrMedio >= 100 -> "battito alto ma anche passi: piu' simile a cardio che a pesi"
                        hrMedio in 1..99 -> "battito medio basso per uno sforzo: possibile falso positivo"
                        else -> "congruenza non valutabile (battito assente)"
                    }
                    "BICICLETTA" -> if (percorso >= 500) "congruente (percorso lungo da bici)" else "pochi dati GPS: congruenza non valutabile"
                    else -> "congruenza non valutabile"
                }
                sb.append("    Lettura: ").append(lettura).append("\n")
            }
            sessionsView.text = sb.toString()
        } catch (e: Exception) { sessionsView.text = "Sessioni non leggibili: ${e.message}" }
    }

    private fun renderCandidati() {
        try {
            val f = File(filesDir, "candidati.jsonl")
            if (!f.exists()) { candidatiView.text = "(nessun candidato scartato finora)"; return }
            val lines = f.readLines().filter { it.isNotBlank() }
            if (lines.isEmpty()) { candidatiView.text = "(nessun candidato scartato finora)"; return }
            val sb = StringBuilder()
            for (line in lines.asReversed().take(8)) {
                val o = JSONObject(line)
                val sig = o.optJSONArray("segnali")
                val sigTxt = if (sig != null && sig.length() > 0) (0 until sig.length()).joinToString("+") { sig.optString(it) } else "n.d."
                sb.append("• ").append(fmt.format(Date(o.optLong("inizio"))))
                    .append(" · durato ").append(String.format(java.util.Locale.ITALY, "%.1f", o.optLong("durata_s") / 60.0)).append(" min · segnali ").append(sigTxt)
                    .append(" · ").append(o.optString("motivo")).append("\n")
            }
            candidatiView.text = sb.toString()
        } catch (e: Exception) { candidatiView.text = "Candidati non leggibili: ${e.message}" }
    }

    // ---------- CONTROLLO MANUALE: verifica dell'automatico ----------
    private fun markerKey(kind: String) = if (kind == "PESI") "mk_pesi" else "mk_cardio"

    private fun startMarker(kind: String) {
        getSharedPreferences("pickup", Context.MODE_PRIVATE).edit().putLong(markerKey(kind), System.currentTimeMillis()).apply()
        renderMarkers()
    }

    private fun renderMarkers() {
        if (!::markerView.isInitialized) return
        val p = getSharedPreferences("pickup", Context.MODE_PRIVATE)
        val sb = StringBuilder()
        for (kind in listOf("PESI", "CARDIO")) {
            val t = p.getLong(markerKey(kind), 0L)
            if (t > 0) sb.append("$kind: controllo aperto dalle ${fmt.format(Date(t))}\n")
        }
        markerView.text = if (sb.isEmpty()) "Nessun controllo manuale aperto." else sb.toString()
    }

    private fun endMarker(kind: String) {
        val p = getSharedPreferences("pickup", Context.MODE_PRIVATE)
        val start = p.getLong(markerKey(kind), 0L)
        if (start <= 0) { controlliView.text = "Nessun controllo $kind aperto: prima premi INIZIO."; return }
        val end = System.currentTimeMillis()
        p.edit().remove(markerKey(kind)).apply()
        renderMarkers()
        controlliView.text = "Confronto $kind in corso…"
        lifecycleScope.launch {
            val rep = buildControlReport(kind, start, end)
            try { File(filesDir, "controlli.jsonl").appendText(rep.toString() + "\n") } catch (e: Exception) { }
            renderControlli()
        }
    }

    private suspend fun buildControlReport(kind: String, start: Long, end: Long): JSONObject {
        val rep = JSONObject()
        rep.put("tipo", kind); rep.put("inizio", start); rep.put("fine", end)
        rep.put("durata_min", (end - start) / 60_000)
        var coveredMs = 0L
        val autoList = JSONArray()
        try {
            val windows = mutableListOf<Pair<Long, Long>>()
            val f = File(filesDir, "sessions.jsonl")
            if (f.exists()) f.readLines().filter { it.isNotBlank() }.forEach {
                val o = JSONObject(it); windows.add(o.optLong("inizio") to o.optLong("fine"))
            }
            val sf = File(filesDir, "status.json")
            if (sf.exists()) {
                val st = JSONObject(sf.readText())
                if (st.optString("sessione_aperta") == "si") windows.add(st.optLong("sessione_inizio") to end)
            }
            for ((s, e) in windows) {
                val ov = Math.min(e, end) - Math.max(s, start)
                if (ov > 0) { coveredMs += ov; autoList.put(JSONObject().put("inizio", s).put("fine", e).put("sovrapposizione_min", ov / 60_000)) }
            }
        } catch (e: Exception) { }
        rep.put("sessioni_auto", autoList)
        val totalMs = (end - start).coerceAtLeast(1)
        val pct = coveredMs * 100 / totalMs
        rep.put("copertura_pct", pct)
        rep.put("verdetto", when { pct >= 50 -> "RILEVATA dall'automatico"; pct > 0 -> "PARZIALE"; else -> "NON rilevata dall'automatico" })
        var pn = 0; var pSum = 0; var pMax = 0; var withRr = 0; var withEnergy = 0
        try {
            val f = File(filesDir, "hr_packets.txt")
            if (f.exists()) f.forEachLine { line ->
                val parts = line.split(",")
                if (parts.size >= 4) {
                    val t = parts[0].toLongOrNull()
                    if (t != null && t in start..end) {
                        val bpm = parts[3].toIntOrNull() ?: 0
                        val flags = parts[2].toIntOrNull() ?: 0
                        pn++; pSum += bpm; if (bpm > pMax) pMax = bpm
                        if (flags and 0x08 != 0) withRr++
                        if (flags and 0x04 != 0) withEnergy++
                    }
                }
            }
        } catch (e: Exception) { }
        rep.put("hr_pacchetti", JSONObject().put("n", pn).put("medio", if (pn > 0) pSum / pn else 0).put("max", pMax).put("con_rr", withRr).put("con_energia", withEnergy))
        try {
            val client = HealthConnectClient.getOrCreate(this@MainActivity)
            val range = TimeRangeFilter.between(Instant.ofEpochMilli(start), Instant.ofEpochMilli(end))
            val hrRecs = client.readRecords(ReadRecordsRequest(HeartRateRecord::class, range)).records
            val samples = hrRecs.flatMap { it.samples }
            val steps = client.readRecords(ReadRecordsRequest(StepsRecord::class, range)).records.sumOf { it.count }
            val ex = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range)).records.size
            val distM = client.readRecords(ReadRecordsRequest(DistanceRecord::class, range)).records.sumOf { it.distance.inMeters }
            val kcalT = client.readRecords(ReadRecordsRequest(TotalCaloriesBurnedRecord::class, range)).records.sumOf { it.energy.inKilocalories }
            rep.put("hc", JSONObject()
                .put("hr_campioni", samples.size)
                .put("hr_medio", if (samples.isNotEmpty()) samples.sumOf { it.beatsPerMinute } / samples.size else 0)
                .put("hr_max", samples.maxOfOrNull { it.beatsPerMinute } ?: 0)
                .put("passi", steps).put("esercizi", ex)
                .put("distanza_m", Math.round(distM)).put("calorie_totali", Math.round(kcalT)))
        } catch (e: Exception) { rep.put("hc", JSONObject().put("errore", e.message)) }
        return rep
    }

    private fun renderControlli() {
        if (!::controlliView.isInitialized) return
        try {
            val f = File(filesDir, "controlli.jsonl")
            if (!f.exists()) { controlliView.text = "Nessun controllo manuale ancora fatto."; return }
            val lines = f.readLines().filter { it.isNotBlank() }
            if (lines.isEmpty()) { controlliView.text = "Nessun controllo manuale ancora fatto."; return }
            val sb = StringBuilder("CONTROLLI MANUALI (ultimi):\n")
            for (line in lines.takeLast(8).asReversed()) {
                val o = JSONObject(line)
                val pk = o.optJSONObject("hr_pacchetti")
                val hc = o.optJSONObject("hc")
                sb.append("• ").append(o.optString("tipo")).append(" ").append(fmt.format(Date(o.optLong("inizio"))))
                    .append(" → ").append(fmt.format(Date(o.optLong("fine")))).append(" (").append(o.optLong("durata_min")).append(" min)\n")
                    .append("  Automatico: ").append(o.optString("verdetto")).append(" · copertura ").append(o.optInt("copertura_pct")).append("%\n")
                if (pk != null) sb.append("  Pacchetti battito: ").append(pk.optInt("n")).append(" · medio ").append(pk.optInt("medio")).append(" · max ").append(pk.optInt("max")).append(" · con RR ").append(pk.optInt("con_rr")).append(" · con energia ").append(pk.optInt("con_energia")).append("\n")
                if (hc != null && !hc.has("errore")) sb.append("  Health Connect: HR ").append(hc.optInt("hr_campioni")).append(" campioni (medio ").append(hc.optInt("hr_medio")).append(", max ").append(hc.optInt("hr_max")).append(") · passi ").append(hc.optInt("passi")).append(" · distanza ").append(hc.optInt("distanza_m")).append(" m · calorie ").append(hc.optInt("calorie_totali")).append(" · esercizi ").append(hc.optInt("esercizi")).append("\n")
            }
            controlliView.text = sb.toString()
        } catch (e: Exception) { controlliView.text = "Controlli non leggibili: ${e.message}" }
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
                suspend fun add(name: String, block: suspend () -> Pair<Int, Set<String>>) {
                    try {
                        val (n, src) = block()
                        counts.put(name, n)
                        sb.append("$name: $n record · fonti: ${src.joinToString()}\n")
                    } catch (e: SecurityException) { sb.append("$name: permesso non concesso\n") }
                    catch (e: Exception) { sb.append("$name: ERRORE ${e.message}\n") }
                }
                add("Passi") { countType(client, StepsRecord::class) }
                add("Battito") { countType(client, HeartRateRecord::class) }
                add("HRV RMSSD") { countType(client, HeartRateVariabilityRmssdRecord::class) }
                add("Sonno") { countType(client, SleepSessionRecord::class) }
                add("Peso") { countType(client, WeightRecord::class) }
                add("SpO2") { countType(client, OxygenSaturationRecord::class) }
                add("FC riposo") { countType(client, RestingHeartRateRecord::class) }
                add("Respiro") { countType(client, RespiratoryRateRecord::class) }
                add("Allenamenti") { countType(client, ExerciseSessionRecord::class) }
                add("Calorie totali") { countType(client, TotalCaloriesBurnedRecord::class) }
                add("Calorie attive") { countType(client, ActiveCaloriesBurnedRecord::class) }
                add("Distanza") { countType(client, DistanceRecord::class) }
                add("Velocita'") { countType(client, SpeedRecord::class) }
                add("Cadenza passi") { countType(client, StepsCadenceRecord::class) }
                add("Piani") { countType(client, FloorsClimbedRecord::class) }
                add("Dislivello") { countType(client, ElevationGainedRecord::class) }
                add("Grasso corporeo") { countType(client, BodyFatRecord::class) }
                add("VO2 max") { countType(client, Vo2MaxRecord::class) }
                add("Temperatura pelle") { countType(client, SkinTemperatureRecord::class) }
                add("Idratazione") { countType(client, HydrationRecord::class) }
                add("Nutrizione") { countType(client, NutritionRecord::class) }
                add("Metabolismo basale") { countType(client, BasalMetabolicRateRecord::class) }
                add("Altezza") { countType(client, HeightRecord::class) }
                add("Temperatura corpo") { countType(client, BodyTemperatureRecord::class) }
                add("Temperatura basale") { countType(client, BasalBodyTemperatureRecord::class) }
                add("Glicemia") { countType(client, BloodGlucoseRecord::class) }
                add("Pressione") { countType(client, BloodPressureRecord::class) }
                add("Acqua corporea") { countType(client, BodyWaterMassRecord::class) }
                add("Massa ossea") { countType(client, BoneMassRecord::class) }
                add("Massa magra") { countType(client, LeanBodyMassRecord::class) }
                add("Cadenza pedalata") { countType(client, CyclingPedalingCadenceRecord::class) }
                add("Potenza") { countType(client, PowerRecord::class) }
                add("Spinte sedia a rotelle") { countType(client, WheelchairPushesRecord::class) }
                hcCounts = counts
            } catch (e: Exception) { sb.append("Errore: ${e.message}") }
            hcAllView.text = sb.toString()
        }
    }

    // Sweep completo Health Connect con dettaglio per record (parita' Sonda Via 2):
    // i record finiscono nell'export e nel canale, a schermo solo i conteggi.
    private suspend fun <T : Record> probeRec(
        client: HealthConnectClient, name: String, klass: KClass<T>,
        startOf: (T) -> Instant, endOf: (T) -> Instant, detail: (T) -> String
    ): JSONObject {
        val end = Instant.now(); val start = end.minusSeconds(30L * 86_400)
        val res = client.readRecords(ReadRecordsRequest(klass, TimeRangeFilter.between(start, end)))
        val sources = res.records.map { it.metadata.dataOrigin.packageName }.toSet()
        val arr = JSONArray()
        res.records.forEach { r -> arr.put(JSONObject().put("start", startOf(r).toString())
            .put("end", endOf(r).toString()).put("source", r.metadata.dataOrigin.packageName)
            .put("detail", detail(r))) }
        return JSONObject().put("type", name).put("count", res.records.size)
            .put("sources", JSONArray(sources.toList())).put("records", arr)
    }

    private fun leggiTuttiRecord() {
        hcSweepView.text = "Lettura completa Health Connect (30 giorni)…"
        lifecycleScope.launch {
            val sb = StringBuilder()
            val all = JSONArray()
            try {
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                suspend fun run(name: String, block: suspend () -> JSONObject) {
                    try { val o = block(); all.put(o); sb.append("$name: ${o.optInt("count")} record\n") }
                    catch (e: SecurityException) { sb.append("$name: permesso non concesso\n") }
                    catch (e: Exception) { sb.append("$name: ERRORE ${e.message}\n") }
                }
                run("Passi") { probeRec(client, "Passi", StepsRecord::class, { it.startTime }, { it.endTime }, { "${it.count} passi" }) }
                run("Battito") { probeRec(client, "Battito", HeartRateRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size} primo=${it.samples.firstOrNull()?.beatsPerMinute} bpm" }) }
                run("HRV RMSSD") { probeRec(client, "HRV RMSSD", HeartRateVariabilityRmssdRecord::class, { it.time }, { it.time }, { "${it.heartRateVariabilityMillis} ms" }) }
                run("Sonno") { probeRec(client, "Sonno", SleepSessionRecord::class, { it.startTime }, { it.endTime }, { "fasi=${it.stages.size}" }) }
                run("Peso") { probeRec(client, "Peso", WeightRecord::class, { it.time }, { it.time }, { "${it.weight.inKilograms} kg" }) }
                run("SpO2") { probeRec(client, "SpO2", OxygenSaturationRecord::class, { it.time }, { it.time }, { "${it.percentage.value} %" }) }
                run("FC riposo") { probeRec(client, "FC riposo", RestingHeartRateRecord::class, { it.time }, { it.time }, { "${it.beatsPerMinute} bpm" }) }
                run("Respiro") { probeRec(client, "Respiro", RespiratoryRateRecord::class, { it.time }, { it.time }, { "${it.rate} /min" }) }
                run("Allenamenti") { probeRec(client, "Allenamenti", ExerciseSessionRecord::class, { it.startTime }, { it.endTime }, { "tipo=${it.exerciseType}" }) }
                run("Calorie totali") { probeRec(client, "Calorie totali", TotalCaloriesBurnedRecord::class, { it.startTime }, { it.endTime }, { "${it.energy.inKilocalories} kcal" }) }
                run("Calorie attive") { probeRec(client, "Calorie attive", ActiveCaloriesBurnedRecord::class, { it.startTime }, { it.endTime }, { "${it.energy.inKilocalories} kcal" }) }
                run("Distanza") { probeRec(client, "Distanza", DistanceRecord::class, { it.startTime }, { it.endTime }, { "${it.distance.inMeters} m" }) }
                run("Velocita'") { probeRec(client, "Velocita'", SpeedRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size}" }) }
                run("Cadenza passi") { probeRec(client, "Cadenza passi", StepsCadenceRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size}" }) }
                run("Piani") { probeRec(client, "Piani", FloorsClimbedRecord::class, { it.startTime }, { it.endTime }, { "${it.floors} piani" }) }
                run("Dislivello") { probeRec(client, "Dislivello", ElevationGainedRecord::class, { it.startTime }, { it.endTime }, { "${it.elevation.inMeters} m" }) }
                run("Grasso corporeo") { probeRec(client, "Grasso corporeo", BodyFatRecord::class, { it.time }, { it.time }, { "${it.percentage.value} %" }) }
                run("VO2 max") { probeRec(client, "VO2 max", Vo2MaxRecord::class, { it.time }, { it.time }, { "${it.vo2MillilitersPerMinuteKilogram} ml/kg/min" }) }
                run("Temperatura pelle") { probeRec(client, "Temperatura pelle", SkinTemperatureRecord::class, { it.startTime }, { it.endTime }, { "delta=${it.deltas.size}" }) }
                run("Idratazione") { probeRec(client, "Idratazione", HydrationRecord::class, { it.startTime }, { it.endTime }, { "${it.volume.inLiters} L" }) }
                run("Nutrizione") { probeRec(client, "Nutrizione", NutritionRecord::class, { it.startTime }, { it.endTime }, { "${it.name ?: "pasto"} ${it.energy?.inKilocalories} kcal" }) }
                run("Metabolismo basale") { probeRec(client, "Metabolismo basale", BasalMetabolicRateRecord::class, { it.time }, { it.time }, { "${it.basalMetabolicRate.inKilocaloriesPerDay} kcal/giorno" }) }
                run("Altezza") { probeRec(client, "Altezza", HeightRecord::class, { it.time }, { it.time }, { "${it.height.inMeters} m" }) }
                run("Temperatura corpo") { probeRec(client, "Temperatura corpo", BodyTemperatureRecord::class, { it.time }, { it.time }, { "${it.temperature.inCelsius} C" }) }
                run("Temperatura basale") { probeRec(client, "Temperatura basale", BasalBodyTemperatureRecord::class, { it.time }, { it.time }, { "${it.temperature.inCelsius} C" }) }
                run("Glicemia") { probeRec(client, "Glicemia", BloodGlucoseRecord::class, { it.time }, { it.time }, { "${it.level.inMillimolesPerLiter} mmol/L" }) }
                run("Pressione") { probeRec(client, "Pressione", BloodPressureRecord::class, { it.time }, { it.time }, { "${it.systolic.inMillimetersOfMercury}/${it.diastolic.inMillimetersOfMercury} mmHg" }) }
                run("Acqua corporea") { probeRec(client, "Acqua corporea", BodyWaterMassRecord::class, { it.time }, { it.time }, { "${it.mass.inKilograms} kg" }) }
                run("Massa ossea") { probeRec(client, "Massa ossea", BoneMassRecord::class, { it.time }, { it.time }, { "${it.mass.inKilograms} kg" }) }
                run("Massa magra") { probeRec(client, "Massa magra", LeanBodyMassRecord::class, { it.time }, { it.time }, { "${it.mass.inKilograms} kg" }) }
                run("Cadenza pedalata") { probeRec(client, "Cadenza pedalata", CyclingPedalingCadenceRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size}" }) }
                run("Potenza") { probeRec(client, "Potenza", PowerRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size} primo=${it.samples.firstOrNull()?.power?.inWatts} W" }) }
                run("Spinte sedia a rotelle") { probeRec(client, "Spinte sedia a rotelle", WheelchairPushesRecord::class, { it.startTime }, { it.endTime }, { "${it.count} spinte" }) }
                hcAllRecords = all
                sb.append("\nDettaglio completo pronto: finisce nell'EXPORT e nel CANALE.")
            } catch (e: Exception) { sb.append("Errore: ${e.message}") }
            hcSweepView.text = sb.toString()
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
        root.put("health_connect", hcAllRecords)
        try {
            val arr = JSONArray()
            val f = File(filesDir, "controlli.jsonl")
            if (f.exists()) f.readLines().filter { it.isNotBlank() }.forEach { arr.put(JSONObject(it)) }
            root.put("controlli_manuali", arr)
        } catch (e: Exception) { }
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
