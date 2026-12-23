package it.sonda.pickup

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** Motore di rilevazione Pickup: gira 24/7 in un servizio in primo piano.
 *  Segnali: riconoscimento attivita' di Google, contapassi del telefono,
 *  battito BLE dal Fitbit, GPS solo durante le sessioni candidate.
 *  Regola: attivita' sostenuta per 5 minuti = sessione; si chiude dopo
 *  3 minuti di fermo; il GPS distingue fuori (percorso) da dentro (tapis). */
class MonitorService : Service() {
    companion object {
        const val ACTION_START = "it.sonda.pickup.START"
        const val ACTION_STOP = "it.sonda.pickup.STOP"
        const val ACTION_PING = "it.sonda.pickup.PING"
        private const val NOTIF_ID = 42
        private const val CHANNEL = "pickup_monitor"
    }

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.IO)
    private var started = false

    // Contapassi
    private var sensorManager: SensorManager? = null
    private var baseCumulative = -1f
    private var lastCumulative = -1f
    private val stepHistory = ArrayDeque<Pair<Long, Float>>()

    // Riconoscimento attivita'
    private val activeActivities = mutableSetOf<String>()
    private var arProcessedLines = 0

    // Motore sessioni
    private var candidateStart = 0L
    private var candidateLastSignal = 0L
    private var sessionOpen = false
    private var sessionStart = 0L
    private var sessionLastSignal = 0L
    private var sessionStepsBase = -1f
    private var sawRunning = false
    private var sawBicycle = false
    private var sawWalk = false
    private var sawHr = false
    private var candidatesDiscarded = 0
    // Sorgenti di segnale viste nel candidato/sessione corrente (2.18):
    // finiscono nella sessione e nei candidati scartati, per la verifica
    // di congruenza nella pagina Rilevamenti.
    private val sigSources = mutableSetOf<String>()
    // Analisi sforzo (2.14): campioni respiro da Health Connect e FC a riposo.
    private val respSamples = ArrayList<Pair<Long, Double>>()
    private var restingHrCache = 0

    // GPS (solo durante candidato/sessione)
    private var locManager: LocationManager? = null
    private var gpsOn = false
    private val gpsFixes = ArrayList<Location>()

    // BLE battito
    private var gatt: BluetoothGatt? = null
    private var hrConnected = false
    private var hrLast = 0
    // BLE 2.17 (da ricerca #6): stato del tentativo in corso, attesa
    // crescente tra i tentativi e memoria della prima connessione diretta
    // riuscita — da li' in poi le riconnessioni le aspetta il sistema
    // (autoConnect), che riaggancia da solo quando il bracciale torna a
    // trasmettere (finestra di condivisione Google Health riaperta).
    private var blePending = false
    private var blePendingAuto = false
    private var blePendingSince = 0L
    private var bleProssimoTentativo = 0L
    private var bleFallimenti = 0
    private var bleDirettoFatto = false
    private val hrSamples = ArrayList<Pair<Long, Int>>()
    private val hrService = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
    private val hrMeasure = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
    private val cccd = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private var hcSnapshot = "HC: non ancora letto"
    private var lastHcPoll = 0L
    private var hrLastMs = 0L
    private var hcStepsTs = 0L
    private var lastApiPoll = 0L
    private var apiTs = 0L
    private var apiInfo = ""
    private var stopping = false
    private var syncDelayTxt = ""

    // Misura il ritardo reale della sincronizzazione Google: quando un
    // allenamento compare in Health Connect per la prima volta, il ritardo
    // e' (momento della comparsa - fine dell'allenamento).
    private fun misuraRitardoSync(recs: List<ExerciseSessionRecord>) {
        try {
            val f = File(filesDir, "hc_ex_seen.txt")
            val firstRun = !f.exists()
            val seen = if (firstRun) mutableSetOf<String>() else f.readLines().filter { it.isNotBlank() }.toMutableSet()
            val now = System.currentTimeMillis()
            var changed = false
            for (r in recs) {
                val key = r.startTime.toEpochMilli().toString()
                if (key !in seen) {
                    seen.add(key); changed = true
                    if (!firstRun) {
                        val delayMin = (now - r.endTime.toEpochMilli()) / 60_000
                        if (delayMin >= 0) {
                            val hh = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALY).format(java.util.Date(r.startTime.toEpochMilli()))
                            syncDelayTxt = "allenamento delle $hh comparso con ritardo ≈ $delayMin min"
                            engineLog("Sync Google: $syncDelayTxt")
                        }
                    }
                }
            }
            if (changed) f.writeText(seen.toList().takeLast(60).joinToString("\n"))
        } catch (e: Exception) { }
    }

    // Aggiornamento API forzato dal servizio: scarica i tipi chiave cosi'
    // dashboard e canale trovano dati recenti senza aprire la pagina Dati.
    private fun autoFetchApi() {
        scope.launch {
            try {
                GoogleApi.init { }
                val (txt, _) = GoogleApi.fetchLight(this@MonitorService)
                apiTs = System.currentTimeMillis()
                apiInfo = txt.lines().filter { it.isNotBlank() }.take(3).joinToString(" · ")
                engineLog("API Google: aggiornamento automatico completato")
            } catch (e: Exception) { apiInfo = "errore: ${e.message}" }
        }
    }
    private var packetsCount = 0

    // Soglie regolabili dalla pagina Dati (impostazioni), lette a ogni giro.
    private fun thrConfirmMs(): Long = getSharedPreferences("pickup", Context.MODE_PRIVATE).getInt("thr_confirm_min", 5).coerceIn(1, 60) * 60_000L
    private fun thrCloseMs(): Long = getSharedPreferences("pickup", Context.MODE_PRIVATE).getInt("thr_close_min", 3).coerceIn(1, 30) * 60_000L
    private fun thrCadence(): Double = getSharedPreferences("pickup", Context.MODE_PRIVATE).getInt("thr_cadence", 45).coerceIn(10, 120).toDouble()
    private fun thrPathM(): Double = getSharedPreferences("pickup", Context.MODE_PRIVATE).getInt("thr_path_m", 150).coerceIn(20, 2000).toDouble()
    private fun thrHrBpm(): Int = getSharedPreferences("pickup", Context.MODE_PRIVATE).getInt("thr_hr_bpm", 100).coerceIn(70, 160)

    private val stepListener = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val v = e.values[0]
            val now = System.currentTimeMillis()
            if (baseCumulative < 0f) baseCumulative = v
            lastCumulative = v
            stepHistory.addLast(now to v)
            while (stepHistory.size > 2 && now - stepHistory.first().first > 900_000) stepHistory.removeFirst()
        }
        override fun onAccuracyChanged(s: Sensor?, a: Int) { }
    }

    private val locListener = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            if (loc.accuracy <= 60f) gpsFixes.add(Location(loc))
        }
        override fun onStatusChanged(p: String?, s: Int, e: Bundle?) { }
        override fun onProviderEnabled(p: String) { }
        override fun onProviderDisabled(p: String) { }
    }

    private val tick = object : Runnable {
        override fun run() {
            // Un errore nel tick non deve mai uccidere la catena dei tick.
            try { engineTick() } catch (e: Exception) { engineLog("tick: errore contenuto (${e.message})") }
            try { svuotaCodaCanale() } catch (e: Exception) { }
            handler.postDelayed(this, 30_000)
        }
    }

    // Coda canale (2.16): se ci sono istantanee accodate per guasti di
    // rete, ritenta al massimo ogni ~3 minuti finche' non passano.
    private var lastOutboxTry = 0L
    private fun svuotaCodaCanale() {
        val now = System.currentTimeMillis()
        if (now - lastOutboxTry < 180_000) return
        val up = ChannelUploader(this)
        if (up.outboxCount() == 0) return
        lastOutboxTry = now
        scope.launch {
            try {
                val n = up.flushOutbox()
                if (n > 0) engineLog("CANALE: inviate $n istantanee che erano in coda")
            } catch (e: Exception) { }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopMonitor(); return START_NOT_STICKY }
            ACTION_PING -> { processArEvents(); engineTick() }
            else -> { if (!started) startMonitor() }
        }
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startMonitor() {
        started = true
        getSharedPreferences("pickup", Context.MODE_PRIVATE).edit().putBoolean("running", true).apply()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Pickup monitoraggio", NotificationManager.IMPORTANCE_LOW))
        val notif = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("Pickup Dati — monitoraggio attivo")
            .setContentText("Rilevazione automatica in corso")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        else startForeground(NOTIF_ID, notif)
        // Contapassi
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        if (stepSensor != null) sensorManager?.registerListener(stepListener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
        else engineLog("Sensore contapassi NON presente sul telefono")
        // Riconoscimento attivita'
        try {
            val acts = listOf(DetectedActivity.WALKING, DetectedActivity.ON_FOOT, DetectedActivity.RUNNING,
                DetectedActivity.ON_BICYCLE, DetectedActivity.IN_VEHICLE, DetectedActivity.STILL)
            val transitions = ArrayList<ActivityTransition>()
            for (a in acts) {
                transitions.add(ActivityTransition.Builder().setActivityType(a).setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER).build())
                transitions.add(ActivityTransition.Builder().setActivityType(a).setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_EXIT).build())
            }
            val pi = PendingIntent.getBroadcast(this, 0,
                Intent(this, ArReceiver::class.java).setAction("it.sonda.pickup.AR"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            ActivityRecognition.getClient(this).requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), pi)
            engineLog("Monitoraggio avviato: contapassi + riconoscimento attivita' attivi")
        } catch (e: Exception) { engineLog("Riconoscimento attivita' non avviato: ${e.message}") }
        locManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try { val pf = File(filesDir, "hr_packets.txt"); if (pf.exists()) packetsCount = pf.readLines().count { it.isNotBlank() } } catch (e: Exception) { }
        arProcessedLines = getSharedPreferences("pickup", Context.MODE_PRIVATE).getInt("ar_lines", 0)
        handler.post(tick)
        writeStatus()
    }

    private fun stopMonitor() {
        stopping = true
        getSharedPreferences("pickup", Context.MODE_PRIVATE).edit().putBoolean("running", false).apply()
        cleanup()
        try { stopForeground(STOP_FOREGROUND_REMOVE) } catch (e: Exception) { }
        stopSelf()
    }

    @SuppressLint("MissingPermission")
    private fun cleanup() {
        handler.removeCallbacks(tick)
        try { sensorManager?.unregisterListener(stepListener) } catch (e: Exception) { }
        try {
            val pi = PendingIntent.getBroadcast(this, 0,
                Intent(this, ArReceiver::class.java).setAction("it.sonda.pickup.AR"),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            ActivityRecognition.getClient(this).removeActivityTransitionUpdates(pi)
        } catch (e: Exception) { }
        stopGps()
        try { gatt?.disconnect(); gatt?.close() } catch (e: Exception) { }
        gatt = null; hrConnected = false; blePending = false
        started = false
        engineLog("Monitoraggio fermato")
        writeStatus()
    }

    override fun onDestroy() {
        // Se la chiusura non e' voluta (sistema), il servizio START_STICKY si
        // riavvia da solo: non marchiamo "fermo" nelle preferenze.
        if (stopping) {
            getSharedPreferences("pickup", Context.MODE_PRIVATE).edit().putBoolean("running", false).apply()
        }
        if (started) cleanup()
        super.onDestroy()
    }

    // ---------- eventi attivita' ----------
    private fun processArEvents() {
        try {
            val f = File(filesDir, "ar_events.txt")
            if (!f.exists()) return
            val lines = f.readLines()
            if (arProcessedLines > lines.size) arProcessedLines = 0
            var i = arProcessedLines
            while (i < lines.size) {
                val parts = lines[i].split(",")
                if (parts.size == 3) {
                    val t = parts[0].toLongOrNull() ?: 0L
                    val act = parts[1]; val tr = parts[2]
                    if (tr == "INIZIO") {
                        activeActivities.add(act)
                        if (act == "WALKING" || act == "ON_FOOT" || act == "RUNNING" || act == "BICICLETTA") signalAt(t, act)
                    } else activeActivities.remove(act)
                }
                i++
            }
            arProcessedLines = lines.size
            getSharedPreferences("pickup", Context.MODE_PRIVATE).edit().putInt("ar_lines", arProcessedLines).apply()
        } catch (e: Exception) { }
    }

    private fun signalAt(t: Long, source: String) {
        if (source == "RUNNING") sawRunning = true
        if (source == "BICICLETTA") sawBicycle = true
        if (source == "WALKING" || source == "ON_FOOT" || source == "CADENZA") sawWalk = true
        if (source == "BATTITO") sawHr = true
        sigSources.add(source)
        if (sessionOpen) { sessionLastSignal = t; return }
        if (candidateStart == 0L) { candidateStart = t; engineLog("Candidato iniziato ($source)") }
        candidateLastSignal = t
    }

    // ---------- motore ----------
    // Battito elevato sostenuto: almeno 6 campioni negli ultimi 3 minuti,
    // su un arco di almeno 2 minuti, con media >= soglia (default 100 bpm).
    private fun hrElevated(now: Long): Boolean {
        val from = now - 180_000
        var sum = 0; var n = 0; var first = 0L; var last = 0L
        for (s in hrSamples) {
            if (s.first >= from) { sum += s.second; n++; if (first == 0L) first = s.first; last = s.first }
        }
        if (n < 6 || last - first < 120_000) return false
        return sum / n >= thrHrBpm()
    }

    private fun cadencePerMin(now: Long): Double {
        val from = now - 120_000
        var first: Pair<Long, Float>? = null
        var last: Pair<Long, Float>? = null
        for (p in stepHistory) { if (p.first >= from) { if (first == null) first = p; last = p } }
        if (first == null || last == null || first === last) return 0.0
        val mins = (last.first - first.first) / 60_000.0
        if (mins < 0.7) return 0.0
        return (last.second - first.second) / mins
    }

    private fun cumulativeAt(t: Long): Float {
        var v = -1f
        for (p in stepHistory) { if (p.first <= t + 30_000) v = p.second }
        return if (v >= 0f) v else lastCumulative
    }

    private fun engineTick() {
        if (!started) return
        processArEvents()
        val now = System.currentTimeMillis()
        val cad = cadencePerMin(now)
        if (cad >= thrCadence()) signalAt(now, "CADENZA")
        // Segnale battito (2.14): media HR degli ultimi 3 minuti sopra la
        // soglia sforzo -> anche la sala pesi (telefono fermo) diventa
        // rilevabile. Il battito live era collegato durante i pesi del
        // 23/12 ma il motore non lo usava come segnale: 0 sessioni.
        if (hrElevated(now)) signalAt(now, "BATTITO")
        // conferma: attivita' sostenuta oltre la soglia (default 5 minuti)
        if (!sessionOpen && candidateStart > 0 && now - candidateStart >= thrConfirmMs() && now - candidateLastSignal <= 90_000) openSession()
        // candidato morto
        if (!sessionOpen && candidateStart > 0 && now - candidateLastSignal > 90_000) {
            engineLog("Candidato scartato (segnale perso prima dei 5 minuti)")
            candidatesDiscarded++
            // Registro scartati (2.18): quanto e' durato, con quali segnali,
            // perche' non e' diventato sessione — serve a giudicare i falsi
            // negativi nella pagina Rilevamenti.
            try {
                val c = JSONObject()
                c.put("inizio", candidateStart); c.put("ultimo_segnale", candidateLastSignal)
                c.put("durata_s", (candidateLastSignal - candidateStart) / 1000)
                c.put("segnali", org.json.JSONArray(sigSources.toList()))
                c.put("motivo", "segnale perso prima dei ${thrConfirmMs() / 60000} minuti di conferma")
                File(filesDir, "candidati.jsonl").appendText(c.toString() + "\n")
            } catch (e: Exception) { }
            candidateStart = 0; sawRunning = false; sawBicycle = false; sawWalk = false; sawHr = false; sigSources.clear()
        }
        // chiusura: nessun segnale da troppo tempo (default 3 minuti)
        if (sessionOpen && now - sessionLastSignal >= thrCloseMs()) closeSession()
        // GPS solo se serve
        if (candidateStart > 0 || sessionOpen) startGps() else stopGps()
        // BLE: mantieni il battito agganciato (gestore 2.17)
        bleGestisci(now)
        // Health Connect: lettura frequente (20 s) per avere i dati il prima
        // possibile appena Google Health li scrive.
        if (now - lastHcPoll > 20_000) { lastHcPoll = now; pollHealthConnect() }
        // API Google: aggiornamento leggero forzato ogni 5 minuti, se collegata.
        if (now - lastApiPoll > 300_000) {
            val hasRefresh = getSharedPreferences("pickup_google", Context.MODE_PRIVATE).getString("refresh", "")?.isNotEmpty() == true
            if (hasRefresh) { lastApiPoll = now; autoFetchApi() }
        }
        writeStatus()
        updateNotification(cad)
    }

    private fun openSession() {
        sessionOpen = true
        sessionStart = candidateStart
        sessionLastSignal = candidateLastSignal
        sessionStepsBase = cumulativeAt(sessionStart)
        engineLog("SESSIONE APERTA dalle " + java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALY).format(java.util.Date(sessionStart)))
    }

    private fun closeSession() {
        val end = sessionLastSignal
        val stepsEnd = cumulativeAt(end)
        val steps = if (sessionStepsBase >= 0f && stepsEnd >= 0f) (stepsEnd - sessionStepsBase).toInt() else -1
        val type = when { sawBicycle -> "BICICLETTA"; sawRunning -> "CORSA"; sawWalk -> "CAMMINATA"; sawHr -> "SFORZO"; else -> "CAMMINATA" }
        var path = 0.0; var fixes = 0
        var prev: Location? = null
        for (loc in gpsFixes) {
            if (loc.time in sessionStart..(end + 60_000)) {
                fixes++
                if (prev != null) path += prev.distanceTo(loc)
                prev = loc
            }
        }
        val place = when {
            type == "BICICLETTA" -> "n.d."
            fixes >= 3 && path >= thrPathM() -> "FUORI"
            fixes >= 3 -> "DENTRO"
            else -> "n.d."
        }
        var hrSum = 0; var hrMax = 0; var hrN = 0
        for (s in hrSamples) if (s.first in sessionStart..(end + 60_000)) { hrSum += s.second; if (s.second > hrMax) hrMax = s.second; hrN++ }
        // Analisi sforzo (2.14): minuti per fascia di battito e indice di
        // carico stile Edwards (bande assolute pesate 1..5: <90, 90-109,
        // 110-129, 130-149, >=150). Intervalli tra campioni cappati a 30 s.
        var z1 = 0.0; var z2 = 0.0; var z3 = 0.0; var z4 = 0.0; var carico = 0.0
        val win = hrSamples.filter { it.first in sessionStart..(end + 60_000) }
        for (i in 0 until win.size - 1) {
            val dt = minOf(win[i + 1].first - win[i].first, 30_000L) / 60_000.0
            if (dt <= 0) continue
            val b = win[i].second
            when {
                b < 90 -> { z1 += dt; carico += dt * 1 }
                b < 100 -> { z1 += dt; carico += dt * 2 }
                b < 110 -> { z2 += dt; carico += dt * 2 }
                b < 120 -> { z2 += dt; carico += dt * 3 }
                b < 130 -> { z3 += dt; carico += dt * 3 }
                b < 140 -> { z3 += dt; carico += dt * 4 }
                b < 150 -> { z4 += dt; carico += dt * 4 }
                else -> { z4 += dt; carico += dt * 5 }
            }
        }
        // Respiro nella finestra (da Health Connect, se Google lo ha scritto).
        var respSum = 0.0; var respN = 0
        for (s in respSamples) if (s.first in sessionStart..(end + 60_000)) { respSum += s.second; respN++ }
        val o = JSONObject()
        o.put("tipo", type); o.put("luogo", place)
        o.put("segnali", org.json.JSONArray(sigSources.toList()))
        o.put("inizio", sessionStart); o.put("fine", end)
        o.put("durata_min", (end - sessionStart) / 60_000)
        o.put("passi", steps); o.put("percorso_m", Math.round(path))
        o.put("fix_gps", fixes)
        o.put("hr_medio", if (hrN > 0) hrSum / hrN else -1); o.put("hr_max", if (hrN > 0) hrMax else -1); o.put("hr_campioni", hrN)
        if (hrN > 0) {
            val zone = JSONObject()
            zone.put("sotto100_min", Math.round(z1 * 10) / 10.0)
            zone.put("f100_119_min", Math.round(z2 * 10) / 10.0)
            zone.put("f120_139_min", Math.round(z3 * 10) / 10.0)
            zone.put("sopra140_min", Math.round(z4 * 10) / 10.0)
            o.put("zone", zone)
            o.put("carico", Math.round(carico))
            o.put("hr_riposo_base", restingHrCache)
        }
        o.put("respiro_medio", if (respN > 0) Math.round(respSum / respN * 10) / 10.0 else -1.0); o.put("respiro_campioni", respN)
        try { File(filesDir, "sessions.jsonl").appendText(o.toString() + "\n") } catch (e: Exception) { }
        engineLog("SESSIONE CHIUSA: $type $place, ${(end - sessionStart) / 60_000} min, $steps passi, percorso ${Math.round(path)} m, HR medio ${if (hrN > 0) (hrSum / hrN).toString() else "—"}, carico ${Math.round(carico)}")
        sessionOpen = false; candidateStart = 0; sawRunning = false; sawBicycle = false; sawWalk = false; sawHr = false; sigSources.clear()
        gpsFixes.clear()
        // Canale: invio automatico dell'istantanea a fine sessione, se attivo.
        val pp = getSharedPreferences("pickup", Context.MODE_PRIVATE)
        if (pp.getBoolean("auto_send", false) && !(pp.getString("sb_token", "") ?: "").isEmpty()) {
            scope.launch { try { ChannelUploader(this@MonitorService).send() } catch (e: Exception) { } }
        }
    }

    // ---------- GPS ----------
    @SuppressLint("MissingPermission")
    private fun startGps() {
        if (gpsOn) return
        try {
            locManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4_000, 3f, locListener)
            gpsOn = true
        } catch (e: Exception) { }
    }

    private fun stopGps() {
        if (!gpsOn) return
        try { locManager?.removeUpdates(locListener) } catch (e: Exception) { }
        gpsOn = false
    }

    // ---------- BLE battito (connessione diretta all'associato, come Sonda 1.12) ----------
    @SuppressLint("MissingPermission")
    private fun tryConnectBle() {
        try {
            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return
            if (!adapter.isEnabled) return
            val saved = getSharedPreferences("pickup", Context.MODE_PRIVATE).getString("ble_addr", null)
            var dev: BluetoothDevice? = null
            // Prima aggancio: dispositivo gia' connesso al telefono a livello
            // di sistema (es. tenuto da Google Health) — parita' Sonda 1.10.
            try {
                val bm = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
                dev = bm.getConnectedDevices(android.bluetooth.BluetoothProfile.GATT).firstOrNull {
                    (try { it.name ?: "" } catch (e: Exception) { "" }).contains("fitbit", ignoreCase = true) ||
                        (!saved.isNullOrEmpty() && it.address == saved)
                }
            } catch (e: Exception) { }
            if (dev == null && !saved.isNullOrEmpty()) dev = try { adapter.getRemoteDevice(saved) } catch (e: Exception) { null }
            if (dev == null) dev = adapter.bondedDevices?.firstOrNull { (it.name ?: "").contains("fitbit", ignoreCase = true) }
            if (dev != null) { bleScanMisses = 0; connectGattTo(dev, bleDirettoFatto); return }
            // Ultima risorsa: scansione breve (parita' Sonda) — solo dopo
            // tentativi diretti falliti, mai come via principale.
            bleScanMisses++
            if (bleScanMisses >= 2 && !bleScanning) startBleScan(adapter)
        } catch (e: Exception) { }
    }

    private var bleScanMisses = 0
    private var bleScanning = false

    private fun startBleScan(adapter: android.bluetooth.BluetoothAdapter) {
        try {
            val scanner = adapter.bluetoothLeScanner ?: return
            bleScanning = true
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    try {
                        val d = result.device
                        val nm = result.scanRecord?.deviceName ?: (try { d.name } catch (e: Exception) { null }) ?: ""
                        val saved = getSharedPreferences("pickup", Context.MODE_PRIVATE).getString("ble_addr", null)
                        val hasHr = result.scanRecord?.serviceUuids?.any { it.uuid == hrService } == true
                        if (nm.contains("fitbit", ignoreCase = true) || hasHr || (!saved.isNullOrEmpty() && d.address == saved)) {
                            try { scanner.stopScan(this) } catch (e: Exception) { }
                            bleScanning = false
                            connectGattTo(d, false)
                        }
                    } catch (e: Exception) { }
                }
            }
            scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb)
            engineLog("Scansione Bluetooth di riserva avviata")
            scope.launch { delay(20_000); if (bleScanning) { try { scanner.stopScan(cb) } catch (e: Exception) { }; bleScanning = false } }
        } catch (e: Exception) { bleScanning = false }
    }

    // ---------- BLE 2.17: gestore del collegamento ----------
    // Attesa crescente con variazione casuale tra i tentativi manuali:
    // niente raffiche di riconnessione (sono la causa classica
    // dell'errore 133 e dello stack Bluetooth bloccato).
    private fun bleAttesaMs(): Long {
        val base = minOf(240_000L, 15_000L shl minOf(bleFallimenti, 4))
        return base + (0..10_000).random()
    }

    private fun bleChiudi() {
        try { gatt?.disconnect() } catch (e: Exception) { }
        try { gatt?.close() } catch (e: Exception) { }
        gatt = null; hrConnected = false; blePending = false
    }

    private fun bleGestisci(now: Long) {
        // Watchdog del flusso: risulta collegato ma il battito non arriva
        // da oltre 20 s → il collegamento e' morto in silenzio (finestra
        // di condivisione chiusa o sottoscrizione persa, senza callback
        // di disconnessione): si ricostruisce invece di restare appesi.
        if (hrConnected) {
            if (hrLastMs > 0 && now - hrLastMs > 20_000) {
                engineLog("BLE: collegato ma nessun battito da ${(now - hrLastMs) / 1000} s — ricostruisco il collegamento")
                bleChiudi()
                bleProssimoTentativo = now + 5_000
            }
            return
        }
        // Tentativo in corso: diretto deve chiudersi in ~45 s; con
        // autoConnect il sistema aspetta che il bracciale torni a
        // trasmettere — gli si danno 5 minuti prima di intervenire.
        if (blePending) {
            val limite = if (blePendingAuto) 300_000 else 45_000
            if (now - blePendingSince > limite) {
                engineLog("BLE: tentativo senza esito dopo ${limite / 1000} s — chiudo e riprovo con attesa")
                bleChiudi()
                bleFallimenti++
                bleProssimoTentativo = now + bleAttesaMs()
            }
            return
        }
        if (now >= bleProssimoTentativo) tryConnectBle()
    }

    private fun connectGattTo(dev: BluetoothDevice, auto: Boolean) {
        bleChiudi()
        blePending = true; blePendingAuto = auto; blePendingSince = System.currentTimeMillis()
        try {
            gatt = dev.connectGatt(this, auto, object : BluetoothGattCallback() {
                override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        engineLog("BLE: connesso (status $status), cerco il servizio battito")
                        g.discoverServices()
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        // Il codice di stato dice la causa: 133 = errore di
                        // stack, 8 = timeout di supervisione, 19 = chiuso
                        // dal dispositivo, 22 = chiuso dal telefono.
                        // Senza questo dato, sul campo non si distingue la
                        // finestra Google Health chiusa da un guasto vero.
                        engineLog("BLE: disconnesso (status $status)")
                        val corrente = (gatt === g)
                        try { g.close() } catch (e: Exception) { }
                        if (corrente) {
                            gatt = null; hrConnected = false; blePending = false
                            if (status != 0) bleFallimenti++
                            bleProssimoTentativo = System.currentTimeMillis() + bleAttesaMs()
                        }
                    }
                }
                override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                    val ch = g.getService(hrService)?.getCharacteristic(hrMeasure)
                    if (ch == null) {
                        engineLog("BLE: servizio battito assente (status $status), chiudo")
                        try { g.disconnect(); g.close() } catch (e: Exception) { }
                        if (gatt === g) { gatt = null; hrConnected = false; blePending = false; bleFallimenti++; bleProssimoTentativo = System.currentTimeMillis() + bleAttesaMs() }
                        return
                    }
                    g.setCharacteristicNotification(ch, true)
                    try { getSharedPreferences("pickup", Context.MODE_PRIVATE).edit().putString("ble_addr", g.device.address).apply() } catch (e: Exception) { }
                    val d = ch.getDescriptor(cccd)
                    if (d != null) {
                        if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                        else { @Suppress("DEPRECATION") d.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE; @Suppress("DEPRECATION") g.writeDescriptor(d) }
                    }
                    hrConnected = true; blePending = false; bleFallimenti = 0; bleDirettoFatto = true
                    engineLog("Battito collegato (${g.device.address})")
                }
                override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) { onHr(value) }
                @Deprecated("legacy") override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) { @Suppress("DEPRECATION") onHr(ch.value ?: return) }
            }, BluetoothDevice.TRANSPORT_LE)
        } catch (e: Exception) { blePending = false }
    }

    private fun onHr(data: ByteArray) {
        if (data.size < 2) return
        val flags = data[0].toInt()
        val bpm = if (flags and 1 != 0) {
            if (data.size < 3) return
            (data[1].toInt() and 0xFF) or ((data[2].toInt() and 0xFF) shl 8)
        } else data[1].toInt() and 0xFF
        hrLast = bpm
        val now = System.currentTimeMillis()
        hrLastMs = now
        // Registro pacchetti grezzi (come la Sonda): epoch, hex, flag, bpm.
        try {
            val hex = data.joinToString("") { "%02x".format(it) }
            File(filesDir, "hr_packets.txt").appendText("$now,$hex,$flags,$bpm\n")
            packetsCount++
        } catch (e: Exception) { }
        hrSamples.add(now to bpm)
        while (hrSamples.size > 2 && now - hrSamples.first().first > 7_200_000) hrSamples.removeAt(0)
    }

    // ---------- Health Connect (confronto) ----------
    private fun pollHealthConnect() {
        scope.launch {
            try {
                val client = HealthConnectClient.getOrCreate(this@MonitorService)
                val nowI = Instant.now()
                val startDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
                val stepsRecs = client.readRecords(ReadRecordsRequest(StepsRecord::class, TimeRangeFilter.between(startDay, nowI))).records
                val steps = stepsRecs.sumOf { it.count }
                hcStepsTs = stepsRecs.maxOfOrNull { it.endTime.toEpochMilli() } ?: 0L
                val exRecs = client.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(nowI.minusSeconds(86_400), nowI))).records
                val ex = exRecs.size
                misuraRitardoSync(exRecs)
                hcSnapshot = "HC oggi: passi $steps · allenamenti ultime 24h: $ex"
                // Sforzo (2.14): respiro e FC a riposo da HC, in sottofondo.
                try {
                    val rr = client.readRecords(ReadRecordsRequest(androidx.health.connect.client.records.RespiratoryRateRecord::class, TimeRangeFilter.between(nowI.minusSeconds(86_400), nowI))).records
                    respSamples.clear()
                    for (r in rr) respSamples.add(r.time.toEpochMilli() to r.rate)
                } catch (e: Exception) { }
                try {
                    val rest = client.readRecords(ReadRecordsRequest(androidx.health.connect.client.records.RestingHeartRateRecord::class, TimeRangeFilter.between(nowI.minusSeconds(7 * 86_400), nowI))).records
                    rest.maxByOrNull { it.time }?.let { restingHrCache = it.beatsPerMinute.toInt() }
                } catch (e: Exception) { }
            } catch (e: Exception) { hcSnapshot = "HC: lettura non riuscita (${e.message})" }
        }
    }

    // ---------- stato / log ----------
    private fun engineLog(msg: String) {
        try {
            val ts = java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.ITALY).format(java.util.Date())
            File(filesDir, "engine_log.txt").appendText("$ts — $msg\n")
        } catch (e: Exception) { }
    }

    private fun sessionsCount(): Int = try {
        val f = File(filesDir, "sessions.jsonl"); if (f.exists()) f.readLines().count { it.isNotBlank() } else 0
    } catch (e: Exception) { 0 }

    private fun writeStatus() {
        try {
            val o = JSONObject()
            o.put("running", started)
            o.put("attivita", if (activeActivities.isEmpty()) "—" else activeActivities.joinToString("+"))
            o.put("stato", when { sessionOpen -> "SESSIONE IN CORSO"; candidateStart > 0 -> "CANDIDATO (in attesa dei 5 minuti)"; else -> "FERMO / in ascolto" })
            o.put("passi_da_avvio", if (baseCumulative >= 0f && lastCumulative >= 0f) (lastCumulative - baseCumulative).toInt() else -1)
            o.put("hr", hrLast); o.put("hr_collegato", hrConnected); o.put("pacchetti", packetsCount)
            o.put("hr_ts", hrLastMs)
            o.put("hc_poll_ts", lastHcPoll); o.put("hc_steps_ts", hcStepsTs)
            o.put("api_ts", apiTs); o.put("api_info", apiInfo)
            o.put("sync_ritardo_txt", syncDelayTxt)
            o.put("sessioni", sessionsCount()); o.put("candidati_scartati", candidatesDiscarded)
            o.put("hc", hcSnapshot)
            o.put("aggiornato", System.currentTimeMillis())
            File(filesDir, "status.json").writeText(o.toString())
        } catch (e: Exception) { }
    }

    private fun updateNotification(cad: Double) {
        try {
            val stato = when { sessionOpen -> "Sessione in corso"; candidateStart > 0 -> "Possibile attivita' in corso…"; else -> "In ascolto" }
            val notif = NotificationCompat.Builder(this, CHANNEL)
                .setContentTitle("Pickup Dati — $stato")
                .setContentText("Passi da avvio: ${if (baseCumulative >= 0f && lastCumulative >= 0f) (lastCumulative - baseCumulative).toInt() else 0} · Cadenza: ${cad.toInt()}/min · HR: ${if (hrConnected) hrLast.toString() else "—"}")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setOngoing(true).build()
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID, notif)
        } catch (e: Exception) { }
    }
}
