package it.sonda.fitbit3vie

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Base64
import android.widget.Button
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
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * SONDA FITBIT 3 VIE - tutto sul telefono, sola lettura/raccolta di prova.
 * Via 1: Google Health API (OAuth nel browser del telefono + chiamate REST)
 * Via 2: Health Connect (lettura locale con fonti e timestamp)
 * Via 3: Bluetooth Heart Rate live dal Fitbit Air (0x180D / 0x2A37, con RR)
 */
class MainActivity : ComponentActivity() {
    private val scope = CoroutineScope(Dispatchers.Main)
    private lateinit var log1: TextView
    private lateinit var log2: TextView
    private lateinit var log3: TextView
    private lateinit var clientIdInput: EditText
    private lateinit var clientSecretInput: EditText
    private lateinit var codeInput: EditText
    private var isListening = false
    private var exportAll = JSONObject()
    private val handler = Handler(Looper.getMainLooper())

    // ---------- VIA 2: Health Connect ----------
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
    )
    private val hcContract = registerForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        scope.launch {
            val missing = hcPerms - granted
            if (missing.isNotEmpty()) {
                log2.text = "Permessi NON concessi (${missing.size}): attiva TUTTI gli interruttori nella schermata Health Connect e riprova.\nMancano: ${missing.joinToString { it.substringAfterLast('.') }}"
            } else {
                readHealthConnect(granted)
            }
        }
    }

    // ---------- VIA 3: BLE ----------
    private var gatt: BluetoothGatt? = null
    private var bleRunning = false
    private var bleCount = 0
    private var bleRrSeen = false
    private val bleCsv = StringBuilder("timestamp,bpm,energy_kj,rr_ms\n")
    private val blePerms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { startBleScan() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("sonda", Context.MODE_PRIVATE)
        fun tv(txt: String, size: Float = 14f) = TextView(this).apply { text = txt; textSize = size; setPadding(16, 10, 16, 4) }
        fun btn(txt: String, fn: () -> Unit) = Button(this).apply { text = txt; setOnClickListener { fn() } }
        fun log() = TextView(this).apply { textSize = 12f; setPadding(16, 4, 16, 16) }

        clientIdInput = EditText(this).apply { hint = "Client ID (client desktop Google Cloud)"; setText(prefs.getString("cid", "")) }
        clientSecretInput = EditText(this).apply { hint = "Client secret"; setText(prefs.getString("csec", "")) }
        codeInput = EditText(this).apply { hint = "Se il browser dà errore: copia qui l'indirizzo completo dalla barra del browser" }
        log1 = log(); log2 = log(); log3 = log()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(tv("SONDA FITBIT — 3 VIE", 18f))
            addView(tv("VIA 1 · Google Health API (server)", 16f))
            addView(tv("Crea un client OAuth 'Desktop' nel tuo progetto Google Cloud (API Google Health attiva, te come utente di test) e incolla qui ID e secret. Il consenso si fa nel browser del telefono; il token resta solo in questa app."))
            addView(clientIdInput); addView(clientSecretInput)
            addView(btn("1A · Collega Google (consenso)") {
                prefs.edit().putString("cid", clientIdInput.text.toString().trim())
                    .putString("csec", clientSecretInput.text.toString().trim()).apply()
                startOAuth()
            })
            addView(btn("1B · Scarica campioni ultimi 7 giorni") { scope.launch { fetchApiSamples() } })
            addView(codeInput)
            addView(btn("1C · Usa l'indirizzo incollato sopra") {
                val raw = codeInput.text.toString().trim()
                val code = Regex("code=([^&\\s]+)").find(raw)?.groupValues?.get(1) ?: raw
                if (code.isEmpty()) { log1.text = "Incolla prima l'indirizzo dal browser." }
                else { log1.text = "Scambio il codice..."; Thread { exchangeCode(Uri.decode(code)) }.start() }
            })
            addView(log1)
            addView(tv("VIA 2 · Health Connect (telefono)", 16f))
            addView(btn("2 · Permessi + leggi ultimi 7 giorni") { hcContract.launch(hcPerms) })
            addView(log2)
            addView(tv("VIA 3 · Bluetooth battito live", 16f))
            addView(tv("Prima attiva in Google Health: Connessioni → Fitbit Air → Condividi frequenza cardiaca. Poi avvia la scansione col Fitbit al polso."))
            addView(btn("3 · Avvia / ferma scansione battito") { toggleBle() })
            addView(log3)
            addView(btn("Condividi export completo (JSON/CSV)") { shareExport() })
        }
        setContentView(ScrollView(this).apply { addView(col) })
        log1.text = "Via 1: in attesa."
        log2.text = "Via 2: stato HC = ${HealthConnectClient.getSdkStatus(this)}"
        log3.text = "Via 3: ferma."
    }

    private fun shareExport() {
        exportAll.put("ble_csv", bleCsv.toString())
        val i = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, exportAll.toString(2))
        startActivity(Intent.createChooser(i, "Export sonda 3 vie"))
    }

    // ================= VIA 1: OAuth + Google Health API =================
    private var pkceVerifier = ""
    private fun startOAuth() {
        val cid = clientIdInput.text.toString().trim()
        if (cid.isEmpty()) { log1.text = "Inserisci prima il Client ID."; return }
        val bytes = ByteArray(32); SecureRandom().nextBytes(bytes)
        pkceVerifier = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        getSharedPreferences("sonda", Context.MODE_PRIVATE).edit()
            .putString("verifier", pkceVerifier).putBoolean("awaiting", true).apply()
        val digest = MessageDigest.getInstance("SHA-256").digest(pkceVerifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val scopes = listOf(
            "https://www.googleapis.com/auth/googlehealth.activity_and_fitness.readonly",
            "https://www.googleapis.com/auth/googlehealth.health_metrics_and_measurements.readonly",
            "https://www.googleapis.com/auth/googlehealth.sleep.readonly",
            "https://www.googleapis.com/auth/googlehealth.nutrition.readonly",
            "https://www.googleapis.com/auth/googlehealth.irn.readonly",
            "https://www.googleapis.com/auth/googlehealth.ecg.readonly",
        ).joinToString(" ")
        val redirect = "http://127.0.0.1:8765"
        val url = "https://accounts.google.com/o/oauth2/v2/auth" +
            "?client_id=${enc(cid)}&redirect_uri=${enc(redirect)}&response_type=code" +
            "&scope=${enc(scopes)}&access_type=offline&prompt=consent" +
            "&code_challenge=$challenge&code_challenge_method=S256"
        Thread { waitLoopbackCode() }.start()
        log1.text = "Consenso aperto nel browser: accedi e consenti, poi torna qui."
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }

    override fun onResume() {
        super.onResume()
        val awaiting = getSharedPreferences("sonda", Context.MODE_PRIVATE).getBoolean("awaiting", false)
        if (awaiting && !isListening) Thread { waitLoopbackCode() }.start()
    }

    private fun waitLoopbackCode() {
        if (isListening) return
        isListening = true
        try {
            ServerSocket(8765, 0, InetAddress.getByName("127.0.0.1")).use { srv ->
                srv.soTimeout = 300_000
                val sock = srv.accept()
                val line = sock.getInputStream().bufferedReader().readLine() ?: ""
                val code = Regex("code=([^& ]+)").find(line)?.groupValues?.get(1)
                val body = "<html><body><h1>Consenso ricevuto. Torna alla app Sonda.</h1></body></html>"
                sock.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\n\r\n" + body).toByteArray())
                sock.close()
                if (code != null) exchangeCode(Uri.decode(code))
                else runOnUiThread { log1.text = "Nessun codice ricevuto: $line" }
            }
        } catch (e: Exception) {
            runOnUiThread { log1.text = "Attesa consenso fallita: ${e.message}" }
        } finally { isListening = false }
    }

    private fun exchangeCode(code: String) {
        try {
            val prefs2 = getSharedPreferences("sonda", Context.MODE_PRIVATE)
            val form = "client_id=${enc(prefs2.getString("cid", "") ?: "")}" +
                "&client_secret=${enc(prefs2.getString("csec", "") ?: "")}" +
                "&code=${enc(code)}&code_verifier=${enc(prefs2.getString("verifier", pkceVerifier) ?: pkceVerifier)}" +
                "&grant_type=authorization_code&redirect_uri=${enc("http://127.0.0.1:8765")}"
            val conn = URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"; conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.write(form.toByteArray())
            val txt = conn.inputStream.bufferedReader().readText()
            val tok = JSONObject(txt)
            getSharedPreferences("sonda", Context.MODE_PRIVATE).edit()
                .putString("access", tok.optString("access_token"))
                .putString("refresh", tok.optString("refresh_token"))
                .putBoolean("awaiting", false).apply()
            runOnUiThread { log1.text = "Collegato. Ora premi 1B per scaricare i campioni." }
        } catch (e: Exception) {
            runOnUiThread { log1.text = "Scambio token fallito: ${e.message}" }
        }
    }

    private val apiTypes = mapOf(
        "steps" to "interval", "distance" to "interval", "active-minutes" to "interval",
        "active-zone-minutes" to "interval", "active-energy-burned" to "interval",
        "total-calories" to "interval", "floors" to "interval", "sedentary-period" to "interval",
        "time-in-heart-rate-zone" to "interval", "swim-lengths-data" to "interval",
        "heart-rate" to "sample", "heart-rate-variability" to "sample",
        "oxygen-saturation" to "sample", "vo2-max" to "sample", "run-vo2-max" to "sample",
        "respiratory-rate-sleep-summary" to "sample", "weight" to "sample", "body-fat" to "sample",
        "daily-resting-heart-rate" to "daily", "daily-heart-rate-variability" to "daily",
        "daily-oxygen-saturation" to "daily", "daily-respiratory-rate" to "daily",
        "daily-heart-rate-zones" to "daily", "daily-vo2-max" to "daily",
        "daily-sleep-temperature-derivations" to "daily",
        "sleep" to "session", "exercise" to "session",
        "irregular-rhythm-notification" to "session", "electrocardiogram" to "session",
    )

    private suspend fun fetchApiSamples() {
        val token = getSharedPreferences("sonda", Context.MODE_PRIVATE).getString("access", "") ?: ""
        if (token.isEmpty()) { log1.text = "Prima collega Google (1A)."; return }
        log1.text = "Scarico campioni..."
        val dir = File(filesDir, "api_out").apply { mkdirs() }
        val summary = JSONObject()
        val sb = StringBuilder()
        withContext(Dispatchers.IO) {
            for ((type, kind) in apiTypes) {
                // Piano verificato (EVO passo 236): list SENZA filtro, solo
                // pageSize + paginazione nextPageToken. Il filtro con campi
                // inventati restituiva HTTP 400 su tutti i tipi.
                val pageSize = if (type == "sleep" || type == "exercise") 25 else 1000
                var pageToken: String? = null
                var total = 0
                var httpCode = 0
                var errMsg = ""
                val pages = JSONArray()
                try {
                    var page = 0
                    do {
                        val u = StringBuilder("https://health.googleapis.com/v4/users/me/dataTypes/$type/dataPoints?pageSize=$pageSize")
                        if (!pageToken.isNullOrEmpty()) u.append("&pageToken=").append(enc(pageToken!!))
                        val conn = URL(u.toString()).openConnection() as HttpURLConnection
                        conn.setRequestProperty("Authorization", "Bearer $token")
                        httpCode = conn.responseCode
                        val body = (if (httpCode in 200..299) conn.inputStream else conn.errorStream)
                            ?.bufferedReader()?.readText() ?: ""
                        if (page == 0) File(dir, "$type.json").writeText(body)
                        if (httpCode !in 200..299) {
                            errMsg = try { JSONObject(body).optJSONObject("error")?.optString("message") ?: body.take(160) } catch (e: Exception) { body.take(160) }
                            break
                        }
                        val jo = JSONObject(body)
                        val arr = jo.optJSONArray("dataPoints")
                        total += arr?.length() ?: 0
                        pages.put(arr?.length() ?: 0)
                        pageToken = jo.optString("nextPageToken").ifEmpty { null }
                        page++
                    } while (pageToken != null && page < 5)
                    summary.put(type, JSONObject().put("http", httpCode).put("points", total).put("pages", pages).put("error", errMsg))
                    sb.append("$type: http $httpCode, punti $total${if (errMsg.isNotEmpty()) " - $errMsg" else ""}\n")
                } catch (e: Exception) {
                    summary.put(type, JSONObject().put("error", e.message))
                    sb.append("$type: ERRORE ${e.message}\n")
                }
            }
        }
        exportAll.put("google_health_api", summary)
        log1.text = sb.toString() + "\nGrezzi salvati in ${dir.absolutePath}"
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // ================= VIA 2: Health Connect =================
    private suspend fun <T : androidx.health.connect.client.records.Record> probe(
        client: HealthConnectClient, name: String, klass: kotlin.reflect.KClass<T>,
        startOf: (T) -> Instant, endOf: (T) -> Instant, detail: (T) -> String
    ): JSONObject {
        val end = Instant.now(); val start = end.minus(7, ChronoUnit.DAYS)
        val res = client.readRecords(ReadRecordsRequest(klass, TimeRangeFilter.between(start, end)))
        val sources = res.records.map { it.metadata.dataOrigin.packageName }.toSet()
        val zepp = sources.filter { it.contains("huami") || it.contains("zepp", true) }
        val sb = StringBuilder("\n== $name: ${res.records.size} record ==\nfonti: ${sources.joinToString()}\n")
        if (zepp.isNotEmpty()) sb.append(">>> FONTE ZEPP: $zepp\n")
        res.records.take(5).forEach { sb.append("  ${startOf(it)} .. ${endOf(it)} ${detail(it)}\n") }
        log2.append(sb.toString())
        val arr = JSONArray()
        res.records.forEach { r -> arr.put(JSONObject().put("start", startOf(r).toString())
            .put("end", endOf(r).toString()).put("source", r.metadata.dataOrigin.packageName)
            .put("detail", detail(r))) }
        return JSONObject().put("type", name).put("count", res.records.size)
            .put("sources", JSONArray(sources.toList())).put("records", arr)
    }

    private suspend fun readHealthConnect(granted: Set<String>) {
        val client = HealthConnectClient.getOrCreate(this)
        log2.text = "Lettura ultimi 7 giorni (solo tipi concessi)..."
        val all = JSONArray()
        suspend fun runIf(perm: String, block: suspend () -> JSONObject) {
            if (granted.contains(perm)) { try { all.put(block()) } catch (e: Exception) { log2.append("\nERRORE lettura: ${e.message}") } }
        }
        runIf(HealthPermission.getReadPermission(StepsRecord::class)) { probe(client, "Passi", StepsRecord::class, { it.startTime }, { it.endTime }, { "${it.count} passi" }) }
        runIf(HealthPermission.getReadPermission(HeartRateRecord::class)) { probe(client, "Battito", HeartRateRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size} primo=${it.samples.firstOrNull()?.beatsPerMinute} bpm" }) }
        runIf(HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)) { probe(client, "HRV RMSSD", HeartRateVariabilityRmssdRecord::class, { it.time }, { it.time }, { "${it.heartRateVariabilityMillis} ms" }) }
        runIf(HealthPermission.getReadPermission(SleepSessionRecord::class)) { probe(client, "Sonno", SleepSessionRecord::class, { it.startTime }, { it.endTime }, { "fasi=${it.stages.size}" }) }
        runIf(HealthPermission.getReadPermission(WeightRecord::class)) { probe(client, "Peso", WeightRecord::class, { it.time }, { it.time }, { "${it.weight.inKilograms} kg" }) }
        runIf(HealthPermission.getReadPermission(OxygenSaturationRecord::class)) { probe(client, "SpO2", OxygenSaturationRecord::class, { it.time }, { it.time }, { "${it.percentage.value} %" }) }
        runIf(HealthPermission.getReadPermission(RestingHeartRateRecord::class)) { probe(client, "FC riposo", RestingHeartRateRecord::class, { it.time }, { it.time }, { "${it.beatsPerMinute} bpm" }) }
        runIf(HealthPermission.getReadPermission(RespiratoryRateRecord::class)) { probe(client, "Respiro", RespiratoryRateRecord::class, { it.time }, { it.time }, { "${it.rate} /min" }) }
        runIf(HealthPermission.getReadPermission(ExerciseSessionRecord::class)) { probe(client, "Allenamenti", ExerciseSessionRecord::class, { it.startTime }, { it.endTime }, { "tipo=${it.exerciseType}" }) }
        runIf(HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class)) { probe(client, "Calorie totali", TotalCaloriesBurnedRecord::class, { it.startTime }, { it.endTime }, { "${it.energy.inKilocalories} kcal" }) }
        runIf(HealthPermission.getReadPermission(DistanceRecord::class)) { probe(client, "Distanza", DistanceRecord::class, { it.startTime }, { it.endTime }, { "${it.distance.inMeters} m" }) }
        exportAll.put("health_connect", all)
    }

    // ================= VIA 3: BLE Heart Rate =================
    private val hrService = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
    private val hrMeasure = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
    private val cccd = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private fun toggleBle() {
        if (bleRunning) { stopBle(); return }
        val need = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.BLUETOOTH_SCAN)
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (need.isNotEmpty()) { blePerms.launch(need.toTypedArray()); return }
        startBleScan()
    }

    @SuppressLint("MissingPermission")
    private fun startBleScan() {
        val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter == null || !adapter.isEnabled) { log3.text = "Bluetooth spento o assente."; return }
        bleRunning = true; bleCount = 0; bleRrSeen = false
        log3.text = "Scansione servizio Heart Rate (15 s)..."
        val scanner = adapter.bluetoothLeScanner
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(hrService)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        val cb = object : ScanCallback() {
            override fun onScanResult(type: Int, result: ScanResult) {
                scanner.stopScan(this)
                connectBle(result.device)
            }
            override fun onScanFailed(errorCode: Int) { log3.text = "Scansione fallita: $errorCode"; bleRunning = false }
        }
        scanner.startScan(listOf(filter), settings, cb)
        handler.postDelayed({ if (bleRunning && gatt == null) { try { scanner.stopScan(cb) } catch (e: Exception) { }; log3.text = "Nessun dispositivo Heart Rate trovato in 15 s. Controlla condivisione battito attiva e Fitbit vicino."; bleRunning = false } }, 15000)
    }

    @SuppressLint("MissingPermission")
    private fun connectBle(device: BluetoothDevice) {
        log3.text = "Connessione a ${device.address}..."
        gatt = device.connectGatt(this, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) g.discoverServices()
            }
            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val ch = g.getService(hrService)?.getCharacteristic(hrMeasure)
                if (ch == null) { runOnUiThread { log3.text = "Servizio Heart Rate non trovato sul dispositivo." }; return }
                g.setCharacteristicNotification(ch, true)
                val desc = ch.getDescriptor(cccd)
                if (desc != null) {
                    if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(desc, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                    else { @Suppress("DEPRECATION") desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE; @Suppress("DEPRECATION") g.writeDescriptor(desc) }
                }
                runOnUiThread { log3.text = "Collegato: in ascolto del battito..." }
            }
            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION") val v = ch.value; if (v != null) onHr(v)
            }
            override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) { onHr(value) }
        })
    }

    private fun onHr(data: ByteArray) {
        if (data.isEmpty()) return
        val flags = data[0].toInt(); var idx = 1
        val bpm: Int
        if (flags and 0x01 != 0) { bpm = (data[idx].toInt() and 0xFF) or ((data[idx + 1].toInt() and 0xFF) shl 8); idx += 2 }
        else { bpm = data[idx].toInt() and 0xFF; idx += 1 }
        var energy: Int? = null
        if (flags and 0x08 != 0) { energy = (data[idx].toInt() and 0xFF) or ((data[idx + 1].toInt() and 0xFF) shl 8); idx += 2 }
        val rr = mutableListOf<Double>()
        if (flags and 0x10 != 0) {
            while (idx + 1 < data.size) { rr.add(((data[idx].toInt() and 0xFF) or ((data[idx + 1].toInt() and 0xFF) shl 8)) * 1000.0 / 1024.0); idx += 2 }
        }
        bleCount++; if (rr.isNotEmpty()) bleRrSeen = true
        val ts = Instant.now().toString()
        bleCsv.append("$ts,$bpm,${energy ?: ""},${rr.joinToString(";") { "%.1f".format(it) }}\n")
        runOnUiThread { log3.text = "Campioni: $bleCount · ultimo: $bpm bpm · RR: ${if (rr.isEmpty()) "assenti" else rr.joinToString { "%.0f".format(it) } + " ms"} · energia: ${energy ?: "-"}\nEsito RR finora: ${if (bleRrSeen) "il Fitbit INVIA gli intervalli RR" else "solo bpm"}" }
    }

    @SuppressLint("MissingPermission")
    private fun stopBle() {
        bleRunning = false
        try { gatt?.disconnect(); gatt?.close() } catch (e: Exception) { }
        gatt = null
        log3.text = "Fermata. Campioni totali: $bleCount · RR: ${if (bleRrSeen) "presenti" else "mai ricevuti"} · CSV pronto nell'export."
        exportAll.put("ble_samples", bleCount); exportAll.put("ble_rr_seen", bleRrSeen)
    }
}
