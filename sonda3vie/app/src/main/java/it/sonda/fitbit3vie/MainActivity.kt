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
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.WheelchairPushesRecord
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
import java.net.InetSocketAddress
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
    private val flowLog = StringBuilder()
    private var bleScanning = false
    private var scanCb: ScanCallback? = null
    private val seenDevices = LinkedHashMap<String, String>()
    private var exportAll = JSONObject()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var log4: TextView
    // VIA 4: sessioni pesi/cardio — statistica pacchetti grezzi HR in finestra
    private val hrStats = mutableListOf<LongArray>() // epochMs, bpm, hasRR, hasEnergy, lenBytes
    private val hrRaw = StringBuilder() // righe: ISO,hex,flags
    private var recOn = false
    private var locPoints = mutableListOf<FloatArray>() // lat, lon, accuracy
    private var locListener: android.location.LocationListener? = null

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
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SpeedRecord::class),
        HealthPermission.getReadPermission(StepsCadenceRecord::class),
        HealthPermission.getReadPermission(FloorsClimbedRecord::class),
        HealthPermission.getReadPermission(ElevationGainedRecord::class),
        HealthPermission.getReadPermission(Vo2MaxRecord::class),
        HealthPermission.getReadPermission(BodyFatRecord::class),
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
        HealthPermission.getReadPermission(WheelchairPushesRecord::class),
        "android.permission.health.READ_EXERCISE_ROUTE",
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
    private var firstHrDevice: BluetoothDevice? = null
    private var directTried = false
    private var gattConnected = false
    private var bleCount = 0
    private var bleRrSeen = false
    private val bleCsv = StringBuilder("timestamp,bpm,energy_kj,rr_ms\n")
    private val blePerms = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { directTried = false; startBle() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("sonda", Context.MODE_PRIVATE)
        fun tv(txt: String, size: Float = 14f) = TextView(this).apply { text = txt; textSize = size; setPadding(16, 10, 16, 4) }
        fun btn(txt: String, fn: () -> Unit) = Button(this).apply { text = txt; setOnClickListener { fn() } }
        fun log() = TextView(this).apply { textSize = 12f; setPadding(16, 4, 16, 16) }

        clientIdInput = EditText(this).apply { hint = "Client ID (client desktop Google Cloud)"; setText(prefs.getString("cid", "")) }
        clientSecretInput = EditText(this).apply { hint = "Client secret"; setText(prefs.getString("csec", "")) }
        codeInput = EditText(this).apply { hint = "Se il browser dà errore: copia qui l'indirizzo completo dalla barra del browser" }
        log1 = log(); log2 = log(); log3 = log(); log4 = log()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(tv("SONDA FITBIT — 3 VIE", 18f))
            addView(tv("VIA 1 · Google Health API (server)", 16f))
            addView(tv("Crea un client OAuth 'Desktop' nel tuo progetto Google Cloud (API Google Health attiva, te come utente di test) e incolla qui ID e secret. Il consenso si fa nel browser del telefono; il token resta solo in questa app."))
            addView(clientIdInput); addView(clientSecretInput)
            addView(btn("1A · Collega Google (consenso)") {
                prefs.edit().putString("cid", clientIdInput.text.toString().trim())
                    .putString("csec", clientSecretInput.text.toString().trim()).apply()
                connectGoogle()
            })
            addView(btn("1B · Scarica campioni (sweep completo)") { scope.launch { fetchApiSamples() } })
            addView(codeInput)
            addView(btn("1C · Usa l'indirizzo incollato sopra") {
                val raw = codeInput.text.toString().trim()
                val code = Regex("code=([^&\\s]+)").find(raw)?.groupValues?.get(1) ?: raw
                if (code.isEmpty()) { log1.text = "Incolla prima l'indirizzo dal browser." }
                else { log1.text = "Scambio il codice..."; Thread { exchangeCode(Uri.decode(code)) }.start() }
            })
            addView(log1)
            addView(tv("VIA 2 · Health Connect (telefono)", 16f))
            addView(btn("2 · Permessi + leggi ultimi 30 giorni (tutti i tipi)") { hcContract.launch(hcPerms) })
            addView(log2)
            addView(tv("VIA 3 · Bluetooth battito live", 16f))
            addView(tv("Prima attiva in Google Health: Connessioni → Fitbit Air → Condividi frequenza cardiaca. Poi avvia la scansione col Fitbit al polso."))
            addView(btn("3 · Avvia / ferma scansione battito") { toggleBle() })
            addView(log3)
            addView(tv("VIA 4 · Sessioni pesi / cardio (prova in allenamento)", 16f))
            addView(tv("Segna INIZIO e FINE di pesi e cardio: registro ogni pacchetto battito grezzo (byte e flag) e poi estraggo i dati di quella finestra da Bluetooth e Health Connect. Tieni la Sonda aperta e la Via 3 collegata durante l'allenamento."))
            addView(btn("4A · ▶ INIZIO PESI") { markSession("PESI", true) })
            addView(btn("4B · ■ FINE PESI") { markSession("PESI", false) })
            addView(btn("4C · ▶ INIZIO CARDIO (riconosce da solo: fuori o tapis)") { if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) { @Suppress("DEPRECATION") requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 992) }; markSession("CARDIO", true); startGps() })
            addView(btn("4D · ■ FINE CARDIO") { closeCardio() })
            addView(btn("4E · Estrai dati delle sessioni") { scope.launch { extractSessions() } })
            addView(btn("4F · ▶/■ Registrazione continua (resta attiva a schermo spento)") { toggleRecording() })
            addView(log4)
            addView(btn("Condividi export completo (JSON/CSV)") { shareExport() })
        }
        setContentView(ScrollView(this).apply { addView(col) })
        log1.text = "Via 1: in attesa."
        log2.text = "Via 2: stato HC = ${HealthConnectClient.getSdkStatus(this)}"
        log3.text = "Via 3: ferma."
        val ricaricati = loadPackets()
        if (ricaricati > 0) log3.text = "Via 3: ferma. Registro pacchetti ricaricato da file: $ricaricati campioni (anche da sessioni precedenti)."
        log4.text = renderSessions()
    }

    private fun shareExport() {
        exportAll.put("ble_csv", bleCsv.toString())
        exportAll.put("marcatori_sessioni", loadMarkers())
        exportAll.put("hr_raw_hex", hrRaw.toString())
        // Export come FILE (v1.13): il testo gigante dentro l'intent di
        // condivisione veniva rifiutato/troncato; il file passa sempre.
        try {
            val dir = File(cacheDir, "export").apply { mkdirs() }
            val f = File(dir, "export-sonda.json")
            f.writeText(exportAll.toString(2))
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "it.sonda.fitbit3vie.fileprovider", f)
            val i = Intent(Intent.ACTION_SEND).setType("application/json")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(i, "Export sonda 3 vie"))
        } catch (e: Exception) {
            val i = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, exportAll.toString(2))
            startActivity(Intent.createChooser(i, "Export sonda 3 vie"))
        }
    }

    // ================= VIA 1: OAuth + Google Health API =================
    private var pkceVerifier = ""

    private fun status1(msg: String) {
        flowLog.append(msg).append("\n")
        runOnUiThread { log1.text = flowLog.toString() }
    }

    /** 1A: se esiste un collegamento salvato lo rinnova senza consenso;
     *  il consenso completo parte solo se il rinnovo fallisce. */
    private fun connectGoogle() {
        flowLog.clear()
        val prefs = getSharedPreferences("sonda", Context.MODE_PRIVATE)
        // Codice gia' ricevuto ma scambio fallito (es. DNS): riprova lo scambio
        // senza rifare il consenso, se il codice ha meno di 10 minuti.
        val pending = prefs.getString("pending_code", "") ?: ""
        val pendingAge = System.currentTimeMillis() - prefs.getLong("pending_ts", 0L)
        if (pending.isNotEmpty() && pendingAge < 10 * 60 * 1000L) {
            status1("Passo 1: ho un codice gia' ricevuto ${pendingAge / 1000} s fa e non ancora scambiato: riprovo lo scambio senza rifare il consenso.")
            Thread { exchangeCode(pending) }.start()
            return
        }
        val hasRefresh = !(prefs.getString("refresh", "") ?: "").isEmpty()
        if (hasRefresh) {
            status1("Passo 1: trovato un collegamento salvato, provo a rinnovarlo senza consenso...")
            Thread {
                if (refreshAccessToken()) status1("ESITO: collegato (rinnovo riuscito). Ora premi 1B.")
                else { status1("Rinnovo non riuscito: passo al consenso completo."); startOAuth() }
            }.start()
        } else {
            status1("Passo 1: nessun collegamento salvato, serve il consenso completo.")
            startOAuth()
        }
    }

    private fun startOAuth() {
        val cid = clientIdInput.text.toString().trim()
        if (cid.isEmpty()) { status1("ERRORE al passo 1: manca il Client ID nel campo sopra."); return }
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
        if (!isListening) Thread { waitLoopbackCode() }.start()
        status1("Passo 2: ascolto del ritorno attivo sulla porta locale. Apro il consenso nel browser: accedi, consenti e torna qui.")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            status1("ERRORE al passo 2: nessun browser disponibile (${e.message}).")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 992 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startGps()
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
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 8765))
            srv.use { s ->
                s.soTimeout = 300_000
                val sock = s.accept()
                val line = sock.getInputStream().bufferedReader().readLine() ?: ""
                val code = Regex("code=([^& ]+)").find(line)?.groupValues?.get(1)
                val err = Regex("error=([^& ]+)").find(line)?.groupValues?.get(1)
                val body = "<html><body><h1>Consenso ricevuto. Torna alla app Sonda.</h1></body></html>"
                sock.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\n\r\n" + body).toByteArray())
                sock.close()
                when {
                    code != null -> {
                        val decoded = Uri.decode(code)
                        getSharedPreferences("sonda", Context.MODE_PRIVATE).edit()
                            .putString("pending_code", decoded).putLong("pending_ts", System.currentTimeMillis()).apply()
                        status1("Passo 3: codice di ritorno ricevuto dal browser e salvato.")
                        exchangeCode(decoded)
                    }
                    err != null -> status1("ERRORE al passo 3: Google ha rifiutato il consenso (error=$err).")
                    else -> status1("ERRORE al passo 3: ritorno senza codice: $line")
                }
            }
        } catch (e: Exception) {
            status1("ERRORE al passo 2/3: ascolto del ritorno fallito (${e.javaClass.simpleName}: ${e.message}). Se il browser mostra la pagina di errore, usa il campo 1C con l'indirizzo copiato.")
        } finally { isListening = false }
    }

    private fun tokenPost(form: String): JSONObject {
        val conn = URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        conn.outputStream.write(form.toByteArray())
        val codeHttp = conn.responseCode
        val body = (if (codeHttp in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText() ?: ""
        val jo = JSONObject(body)
        if (codeHttp !in 200..299) {
            val err = jo.optString("error"); val desc = jo.optString("error_description")
            throw IllegalStateException("HTTP $codeHttp $err $desc")
        }
        return jo
    }

    private fun saveTokens(tok: JSONObject) {
        val ed = getSharedPreferences("sonda", Context.MODE_PRIVATE).edit()
            .putString("access", tok.optString("access_token"))
            .putLong("access_ts", System.currentTimeMillis())
            .putBoolean("awaiting", false)
        val r = tok.optString("refresh_token")
        if (r.isNotEmpty()) ed.putString("refresh", r)
        ed.apply()
    }

    private fun exchangeCode(code: String) {
        status1("Passo 4: scambio il codice con il token di accesso...")
        val prefs2 = getSharedPreferences("sonda", Context.MODE_PRIVATE)
        val form = "client_id=${enc(prefs2.getString("cid", "") ?: "")}" +
            "&client_secret=${enc(prefs2.getString("csec", "") ?: "")}" +
            "&code=${enc(code)}&code_verifier=${enc(prefs2.getString("verifier", pkceVerifier) ?: pkceVerifier)}" +
            "&grant_type=authorization_code&redirect_uri=${enc("http://127.0.0.1:8765")}"
        // Fino a 4 tentativi: i fallimenti di rete/DNS sono transitori e il
        // codice resta valido ~10 minuti se non e' mai arrivato a Google.
        var lastErr = ""
        for (attempt in 1..4) {
            try {
                saveTokens(tokenPost(form))
                prefs2.edit().remove("pending_code").remove("pending_ts").apply()
                status1("ESITO: collegato (tentativo $attempt). Ora premi 1B per scaricare i campioni.")
                return
            } catch (e: Exception) {
                lastErr = e.message ?: e.toString()
                status1("Tentativo $attempt fallito: $lastErr")
                if (attempt < 4) { try { Thread.sleep(3000) } catch (ie: InterruptedException) { } }
            }
        }
        status1("ERRORE al passo 4 (scambio token) dopo 4 tentativi: $lastErr\nIl codice ricevuto resta salvato: premi 1A entro 10 minuti e riprovo lo scambio senza rifare il consenso. Se l'errore parla di DNS/host, cambia rete (Wi-Fi ↔ dati mobili) e riprova.")
    }

    /** Rinnova l'access token col refresh token salvato. True se riuscito. */
    private fun refreshAccessToken(): Boolean {
        val prefs2 = getSharedPreferences("sonda", Context.MODE_PRIVATE)
        val refresh = prefs2.getString("refresh", "") ?: ""
        if (refresh.isEmpty()) return false
        return try {
            val form = "client_id=${enc(prefs2.getString("cid", "") ?: "")}" +
                "&client_secret=${enc(prefs2.getString("csec", "") ?: "")}" +
                "&refresh_token=${enc(refresh)}&grant_type=refresh_token"
            saveTokens(tokenPost(form))
            true
        } catch (e: Exception) {
            status1("Dettaglio rinnovo: ${e.message}")
            false
        }
    }

    private val apiTypes = mapOf(
        "steps" to "interval", "distance" to "interval", "active-minutes" to "interval",
        "active-zone-minutes" to "interval", "active-energy-burned" to "interval",
        "total-calories" to "interval", "floors" to "interval", "sedentary-period" to "interval",
        "time-in-heart-rate-zone" to "interval", "swim-lengths-data" to "interval",
        "altitude" to "interval", "basal-energy-burned" to "interval", "activity-level" to "interval",
        "heart-rate" to "sample", "heart-rate-variability" to "sample",
        "oxygen-saturation" to "sample", "vo2-max" to "sample", "run-vo2-max" to "sample",
        "respiratory-rate-sleep-summary" to "sample", "weight" to "sample", "body-fat" to "sample",
        "blood-glucose" to "sample", "core-body-temperature" to "sample",
        "height" to "sample", "bmi" to "sample", "nutrition-log" to "sample",
        "daily-resting-heart-rate" to "daily", "daily-heart-rate-variability" to "daily",
        "daily-oxygen-saturation" to "daily", "daily-respiratory-rate" to "daily",
        "daily-heart-rate-zones" to "daily", "daily-vo2-max" to "daily",
        "daily-sleep-temperature-derivations" to "daily",
        "sleep" to "session", "exercise" to "session",
        "irregular-rhythm-notification" to "session", "electrocardiogram" to "session",
        "hydration-log" to "session",
    )

    private suspend fun fetchApiSamples() {
        val prefs0 = getSharedPreferences("sonda", Context.MODE_PRIVATE)
        var token = prefs0.getString("access", "") ?: ""
        if (token.isEmpty()) { log1.text = "Prima collega Google (1A)."; return }
        // I token in modalita' test durano circa 1 ora: rinnovo preventivo.
        val age = System.currentTimeMillis() - prefs0.getLong("access_ts", 0L)
        if (age > 50 * 60 * 1000L) {
            log1.text = "Token scaduto o vecchio: rinnovo in corso..."
            val ok = withContext(Dispatchers.IO) { refreshAccessToken() }
            if (ok) token = prefs0.getString("access", "") ?: token
            else { log1.text = "Rinnovo fallito: premi 1A e rifai il consenso."; return }
        }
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
        val end = Instant.now(); val start = end.minus(30, ChronoUnit.DAYS)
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
        log2.text = "Lettura ultimi 30 giorni, TUTTI i tipi (sweep completo)..."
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
        runIf(HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class)) { probe(client, "Calorie attive", ActiveCaloriesBurnedRecord::class, { it.startTime }, { it.endTime }, { "${it.energy.inKilocalories} kcal" }) }
        runIf(HealthPermission.getReadPermission(SpeedRecord::class)) { probe(client, "Velocita", SpeedRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size} primo=${it.samples.firstOrNull()?.speed?.inMetersPerSecond} m/s" }) }
        runIf(HealthPermission.getReadPermission(StepsCadenceRecord::class)) { probe(client, "Cadenza passi", StepsCadenceRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size} primo=${it.samples.firstOrNull()?.rate} /min" }) }
        runIf(HealthPermission.getReadPermission(FloorsClimbedRecord::class)) { probe(client, "Piani", FloorsClimbedRecord::class, { it.startTime }, { it.endTime }, { "${it.floors} piani" }) }
        runIf(HealthPermission.getReadPermission(ElevationGainedRecord::class)) { probe(client, "Dislivello", ElevationGainedRecord::class, { it.startTime }, { it.endTime }, { "${it.elevation.inMeters} m" }) }
        runIf(HealthPermission.getReadPermission(Vo2MaxRecord::class)) { probe(client, "VO2max HC", Vo2MaxRecord::class, { it.time }, { it.time }, { "${it.vo2MillilitersPerMinuteKilogram} ml/kg/min" }) }
        runIf(HealthPermission.getReadPermission(BodyFatRecord::class)) { probe(client, "Grasso corporeo", BodyFatRecord::class, { it.time }, { it.time }, { "${it.percentage.value} %" }) }
        runIf(HealthPermission.getReadPermission(SkinTemperatureRecord::class)) { probe(client, "Temperatura pelle", SkinTemperatureRecord::class, { it.startTime }, { it.endTime }, { "(conteggio nel titolo)" }) }
        runIf(HealthPermission.getReadPermission(HydrationRecord::class)) { probe(client, "Idratazione", HydrationRecord::class, { it.startTime }, { it.endTime }, { "${it.volume.inLiters} L" }) }
        runIf(HealthPermission.getReadPermission(NutritionRecord::class)) { probe(client, "Nutrizione", NutritionRecord::class, { it.startTime }, { it.endTime }, { "${it.name ?: "pasto"} ${it.energy?.inKilocalories} kcal" }) }
        runIf(HealthPermission.getReadPermission(BasalMetabolicRateRecord::class)) { probe(client, "Metabolismo basale", BasalMetabolicRateRecord::class, { it.time }, { it.time }, { "${it.basalMetabolicRate.inKilocaloriesPerDay} kcal/giorno" }) }
        runIf(HealthPermission.getReadPermission(HeightRecord::class)) { probe(client, "Altezza", HeightRecord::class, { it.time }, { it.time }, { "${it.height.inMeters} m" }) }
        runIf(HealthPermission.getReadPermission(BodyTemperatureRecord::class)) { probe(client, "Temperatura corpo", BodyTemperatureRecord::class, { it.time }, { it.time }, { "${it.temperature.inCelsius} C" }) }
        runIf(HealthPermission.getReadPermission(BasalBodyTemperatureRecord::class)) { probe(client, "Temperatura basale", BasalBodyTemperatureRecord::class, { it.time }, { it.time }, { "${it.temperature.inCelsius} C" }) }
        runIf(HealthPermission.getReadPermission(BloodGlucoseRecord::class)) { probe(client, "Glicemia", BloodGlucoseRecord::class, { it.time }, { it.time }, { "${it.level.inMillimolesPerLiter} mmol/L" }) }
        runIf(HealthPermission.getReadPermission(BloodPressureRecord::class)) { probe(client, "Pressione", BloodPressureRecord::class, { it.time }, { it.time }, { "${it.systolic.inMillimetersOfMercury}/${it.diastolic.inMillimetersOfMercury} mmHg" }) }
        runIf(HealthPermission.getReadPermission(BodyWaterMassRecord::class)) { probe(client, "Acqua corporea", BodyWaterMassRecord::class, { it.time }, { it.time }, { "${it.mass.inKilograms} kg" }) }
        runIf(HealthPermission.getReadPermission(BoneMassRecord::class)) { probe(client, "Massa ossea", BoneMassRecord::class, { it.time }, { it.time }, { "${it.mass.inKilograms} kg" }) }
        runIf(HealthPermission.getReadPermission(LeanBodyMassRecord::class)) { probe(client, "Massa magra", LeanBodyMassRecord::class, { it.time }, { it.time }, { "${it.mass.inKilograms} kg" }) }
        runIf(HealthPermission.getReadPermission(CyclingPedalingCadenceRecord::class)) { probe(client, "Cadenza pedalata", CyclingPedalingCadenceRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size}" }) }
        runIf(HealthPermission.getReadPermission(PowerRecord::class)) { probe(client, "Potenza", PowerRecord::class, { it.startTime }, { it.endTime }, { "campioni=${it.samples.size} primo=${it.samples.firstOrNull()?.power?.inWatts} W" }) }
        runIf(HealthPermission.getReadPermission(WheelchairPushesRecord::class)) { probe(client, "Spinte sedia a rotelle", WheelchairPushesRecord::class, { it.startTime }, { it.endTime }, { "${it.count} spinte" }) }
        exportAll.put("health_connect", all)
    }

    // ================= VIA 3: BLE Heart Rate =================
    private val hrService = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
    private val hrMeasure = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
    private val cccd = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private fun toggleBle() {
        if (bleRunning || bleScanning) { stopBle(); return }
        val need = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.BLUETOOTH_SCAN)
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (need.isNotEmpty()) { blePerms.launch(need.toTypedArray()); return }
        directTried = false
        startBle()
    }

    /** Via principale per il battito: connessione DIRETTA al Fitbit gia'
     *  associato al telefono (indirizzo salvato o dispositivo associato
     *  «Fitbit»), senza scansione — si aggancia anche se non si annuncia.
     *  Se la diretta non riesce, si passa alla scansione classica. */
    @SuppressLint("MissingPermission")
    private fun startBle() {
        val mgr = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = mgr.adapter
        if (adapter == null) { log3.text = "CAUSA: questo telefono non ha Bluetooth LE utilizzabile dall'app."; return }
        if (!adapter.isEnabled) { log3.text = "CAUSA: Bluetooth spento. Accendilo e riprova."; return }
        bleRunning = true
        val savedAddr = getSharedPreferences("sonda", Context.MODE_PRIVATE).getString("ble_addr", null)
        var dev: BluetoothDevice? = null
        if (!savedAddr.isNullOrEmpty()) { try { dev = adapter.getRemoteDevice(savedAddr) } catch (e: Exception) { } }
        var bondedNames = ""
        if (dev == null) {
            try {
                val bonded = adapter.bondedDevices ?: emptySet()
                bondedNames = bonded.map { it.name ?: "(senza nome)" }.joinToString()
                dev = bonded.firstOrNull { val n = it.name ?: ""; n.contains("fitbit", ignoreCase = true) || n.equals("Air", ignoreCase = true) }
            } catch (e: Exception) { }
        }
        if (dev != null && !directTried) {
            directTried = true
            val devF = dev
            log3.text = "Provo la connessione DIRETTA a ${devF.name ?: "Fitbit"} (${devF.address}), senza scansione: si aggancia anche se il Fitbit non si annuncia."
            connectBle(devF)
            handler.postDelayed({
                if (bleRunning && !gattConnected && !bleScanning) {
                    try { gatt?.disconnect(); gatt?.close() } catch (e: Exception) { }
                    gatt = null
                    log3.text = "Connessione diretta non riuscita in 20 s: passo alla scansione."
                    startBleScan()
                }
            }, 20000)
        } else {
            if (dev == null) log3.text = "Nessun Fitbit tra i dispositivi associati al telefono (associati: ${if (bondedNames.isEmpty()) "nessuno" else bondedNames}). Passo alla scansione."
            startBleScan()
        }
    }

    private fun renderBleScan(header: String) {
        val sb = StringBuilder(header).append("\n")
        if (seenDevices.isEmpty()) sb.append("(nessun dispositivo visto finora)\n")
        seenDevices.entries.take(15).forEach { sb.append("• ").append(it.value).append("\n") }
        log3.text = sb.toString()
    }

    /** Se il Fitbit e' gia' connesso al telefono (lo tiene Google Health) non
     *  si annuncia in scansione: provo a leggere il battito dalla connessione
     *  gia' attiva. Ritorna true se ho avviato un tentativo. */
    private fun tryConnectedDevices(): Boolean {
        return try {
            val mgr = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val savedAddr = getSharedPreferences("sonda", Context.MODE_PRIVATE).getString("ble_addr", null)
            val connected = mgr.getConnectedDevices(BluetoothProfile.GATT)
            val candidates = connected.filter { savedAddr.isNullOrEmpty() || it.address.equals(savedAddr, ignoreCase = true) }
            if (candidates.isEmpty()) false
            else {
                bleScanning = false
                log3.text = "Il Fitbit potrebbe essere già connesso al telefono (lo tiene Google Health) e quindi invisibile in scansione. Provo a leggere il battito dalla connessione già attiva: ${candidates.first().address} (dispositivi connessi: ${connected.size})."
                connectBle(candidates.first())
                true
            }
        } catch (e: Exception) { false }
    }

    @SuppressLint("MissingPermission")
    private fun startBleScan() {
        val mgr = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = mgr.adapter
        // Diagnostica iniziale: ogni causa possibile viene detta, non taciuta.
        if (adapter == null) { log3.text = "CAUSA: questo telefono non ha Bluetooth LE utilizzabile dall'app."; return }
        if (!adapter.isEnabled) { log3.text = "CAUSA: Bluetooth spento. Accendilo e riprova."; return }
        val scanOk = Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        val connOk = Build.VERSION.SDK_INT < 31 || ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        bleRunning = true; bleScanning = true
        seenDevices.clear()
        firstHrDevice = null
        val savedAddr = getSharedPreferences("sonda", Context.MODE_PRIVATE).getString("ble_addr", null)
        renderBleScan("Diagnostica: Bluetooth acceso, permesso scansione=${if (scanOk) "sì" else "NO"}, permesso connessione=${if (connOk) "sì" else "NO"}.\n${if (!savedAddr.isNullOrEmpty()) "Cerco SOLO il tuo Fitbit (indirizzo salvato $savedAddr): nessun altro dispositivo viene agganciato." else "Scansione 30 s: mi aggancio solo a un dispositivo riconosciuto come Fitbit (nome con «fitbit»); l'indirizzo verra' salvato alla prima connessione riuscita."}")
        if (tryConnectedDevices()) return
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) { log3.text = "CAUSA: scanner BLE non disponibile (Bluetooth appena acceso? riprova)."; bleRunning = false; bleScanning = false; return }
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        val cb = object : ScanCallback() {
            override fun onScanResult(type: Int, result: ScanResult) {
                val addr = result.device.address
                val uuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString().substring(4, 8) } ?: emptyList()
                var name = result.scanRecord?.deviceName
                if (name.isNullOrEmpty()) { try { name = result.device.name } catch (e: Exception) { } }
                val hasHr = result.scanRecord?.serviceUuids?.any { it.uuid == hrService } == true
                seenDevices[addr] = "$addr ${name ?: "(senza nome)"} rssi=${result.rssi} servizi=${if (uuids.isEmpty()) "nessuno dichiarato" else uuids.joinToString()}${if (hasHr) "  <<< HEART RATE" else ""}"
                runOnUiThread { renderBleScan("Scansione in corso... dispositivi visti: ${seenDevices.size}") }
                if (hasHr && gatt == null) {
                    if (firstHrDevice == null) firstHrDevice = result.device
                    val isSaved = !savedAddr.isNullOrEmpty() && addr.equals(savedAddr, ignoreCase = true)
                    val isFitbitName = (name ?: "").contains("fitbit", ignoreCase = true)
                    if (isSaved || isFitbitName) {
                        try { scanner.stopScan(this) } catch (e: Exception) { }
                        bleScanning = false
                        connectBle(result.device)
                    }
                }
            }
            override fun onScanFailed(errorCode: Int) {
                bleScanning = false; bleRunning = false
                runOnUiThread { log3.text = "CAUSA: scansione fallita con codice $errorCode (1=già attiva, 2=app non registrata, 3=errore interno, 4=funzione non supportata)." }
            }
        }
        scanCb = cb
        val scanFilters = if (!savedAddr.isNullOrEmpty()) listOf(ScanFilter.Builder().setDeviceAddress(savedAddr).build()) else emptyList<ScanFilter>()
        try { scanner.startScan(scanFilters, settings, cb) }
        catch (e: Exception) { log3.text = "CAUSA: avvio scansione fallito: ${e.message}"; bleRunning = false; bleScanning = false; return }
        handler.postDelayed({
            if (bleScanning) {
                try { scanner.stopScan(cb) } catch (e: Exception) { }
                bleScanning = false
                val fallback = firstHrDevice
                if (gatt == null && fallback != null) {
                    log3.text = "Nessun dispositivo riconosciuto come Fitbit in 30 s: mi collego al primo dispositivo con servizio battito visto (${fallback.address}). Se non e' il tuo Fitbit, ferma e riprova."
                    connectBle(fallback)
                } else {
                    bleRunning = false
                    val hrSeen = seenDevices.values.any { it.contains("HEART RATE") }
                    renderBleScan("Esito scansione 30 s: ${seenDevices.size} dispositivi visti, servizio Heart Rate ${if (hrSeen) "visto" else "MAI annunciato"}.\n${if (!hrSeen) "Se il Fitbit Air è al polso e vicino ma non annuncia Heart Rate, la causa è lato Fitbit/Google Health: attiva Connessioni → Fitbit Air → Condividi frequenza cardiaca (con «Sempre visibile») e riprova." else ""}")
                }
            }
        }, 30000)
    }

    @SuppressLint("MissingPermission")
    private fun connectBle(device: BluetoothDevice) {
        log3.text = "Connessione a ${device.address}..."
        gattConnected = false
        gatt = device.connectGatt(this, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) { gattConnected = true; g.discoverServices() }
                else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    val wasConnected = gattConnected
                    gattConnected = false
                    try { g.close() } catch (e: Exception) { }
                    if (gatt === g) gatt = null
                    runOnUiThread {
                        if (bleRunning && !wasConnected && !bleScanning) { log3.text = "Connessione diretta fallita: passo alla scansione."; startBleScan() }
                        else if (bleRunning && wasConnected) { bleRunning = false; log3.text = "Connessione al Fitbit caduta. Premi 3 per riavviare." }
                    }
                }
            }
            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val ch = g.getService(hrService)?.getCharacteristic(hrMeasure)
                if (ch == null) { try { g.disconnect(); g.close() } catch (e: Exception) { }; gatt = null; runOnUiThread { log3.text = "Quel dispositivo connesso non ha il servizio battito: passo alla scansione normale."; if (!bleScanning) startBleScan() }; return }
                g.setCharacteristicNotification(ch, true)
                try { getSharedPreferences("sonda", Context.MODE_PRIVATE).edit().putString("ble_addr", g.device.address).apply() } catch (e: Exception) { }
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
        hrStats.add(longArrayOf(System.currentTimeMillis(), bpm.toLong(), if (rr.isNotEmpty()) 1L else 0L, if (energy != null) 1L else 0L, data.size.toLong()))
        hrRaw.append("$ts hex=${data.joinToString("") { "%02x".format(it) }} flags=$flags\n")
        try { packetsFile().appendText("${System.currentTimeMillis()}|$ts|$bpm|${energy ?: ""}|${rr.joinToString(";") { "%.1f".format(it) }}|${data.joinToString("") { "%02x".format(it) }}|$flags|${data.size}\n") } catch (e: Exception) { }
        runOnUiThread { log3.text = "Campioni: $bleCount · ultimo: $bpm bpm · RR: ${if (rr.isEmpty()) "assenti" else rr.joinToString { "%.0f".format(it) } + " ms"} · energia: ${energy ?: "-"}\nUltimo pacchetto: ${data.size} byte, flags=$flags (bit RR=${(flags shr 4) and 1}, bit energia=${(flags shr 3) and 1}, bit contatto=${(flags shr 2) and 1})\nEsito RR finora: ${if (bleRrSeen) "il Fitbit INVIA gli intervalli RR" else "solo bpm"}" }
    }

    @SuppressLint("MissingPermission")
    private fun stopBle() {
        if (bleScanning) {
            try {
                val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
                scanCb?.let { adapter?.bluetoothLeScanner?.stopScan(it) }
            } catch (e: Exception) { }
            bleScanning = false
        }
        bleRunning = false
        directTried = false
        gattConnected = false
        try { gatt?.disconnect(); gatt?.close() } catch (e: Exception) { }
        gatt = null
        log3.text = "Fermata. Dispositivi visti in scansione: ${seenDevices.size} · Campioni battito: $bleCount · RR: ${if (bleRrSeen) "presenti" else "mai ricevuti"} · CSV pronto nell'export."
        exportAll.put("ble_samples", bleCount); exportAll.put("ble_rr_seen", bleRrSeen)
        exportAll.put("ble_seen_devices", JSONArray(seenDevices.values.toList()))
    }

    // ================= VIA 4: registrazione continua + pacchetti su file =================
    private fun packetsFile() = File(filesDir, "hr_packets.txt")

    /** Ricarica da file i pacchetti registrati nelle sessioni precedenti:
     *  l'estrazione funziona anche se l'app e' stata chiusa o riavviata. */
    private fun loadPackets(): Int {
        val f = packetsFile()
        if (!f.exists()) return 0
        var n = 0
        try {
            f.forEachLine { line ->
                val p = line.split("|")
                if (p.size >= 8) {
                    val epoch = p[0].toLongOrNull() ?: return@forEachLine
                    val bpm = p[2].toIntOrNull() ?: return@forEachLine
                    val hasRr = p[4].isNotEmpty()
                    val hasEn = p[3].isNotEmpty()
                    val len = p[7].toIntOrNull() ?: 3
                    hrStats.add(longArrayOf(epoch, bpm.toLong(), if (hasRr) 1L else 0L, if (hasEn) 1L else 0L, len.toLong()))
                    hrRaw.append("${p[1]} hex=${p[5]} flags=${p[6]}\n")
                    bleCsv.append("${p[1]},${p[2]},${p[3]},${p[4]}\n")
                    if (hasRr) bleRrSeen = true
                    n++
                }
            }
        } catch (e: Exception) { }
        bleCount += n
        return n
    }

    /** Campionamento GPS durante il CARDIO: alla chiusura la sessione viene
     *  classificata da sola — percorso GPS >= 150 m: CAMMINATA FUORI,
     *  altrimenti TAPIS ROULANT; punti utili < 2: resta CARDIO. */
    private fun startGps() {
        locPoints = mutableListOf()
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
            val lm = getSystemService(android.location.LocationManager::class.java)
            val l = android.location.LocationListener { loc -> locPoints.add(floatArrayOf(loc.latitude.toFloat(), loc.longitude.toFloat(), loc.accuracy)) }
            locListener = l
            lm.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER, 10000L, 5f, l)
            try { lm.requestLocationUpdates(android.location.LocationManager.NETWORK_PROVIDER, 10000L, 5f, l) } catch (e: Exception) { }
        } catch (e: Exception) { }
    }

    private fun closeCardio() {
        try {
            val lm = getSystemService(android.location.LocationManager::class.java)
            locListener?.let { lm.removeUpdates(it) }
        } catch (e: Exception) { }
        locListener = null
        val pts = locPoints.filter { it[2] <= 60f }
        var path = 0.0
        for (i in 1 until pts.size) path += haversine(pts[i - 1], pts[i])
        val label = when {
            pts.size < 2 -> "CARDIO"
            path >= 150.0 -> "CAMMINATA FUORI"
            else -> "TAPIS ROULANT"
        }
        val m = loadMarkers()
        for (i in m.length() - 1 downTo 0) {
            val o = m.getJSONObject(i)
            if (o.getString("tipo") == "CARDIO" && o.isNull("fine")) {
                o.put("tipo", label)
                o.put("fine", Instant.now().toString())
                break
            }
        }
        saveMarkers(m)
        log4.text = "Sessione CARDIO chiusa e classificata da sola: $label (percorso GPS ${path.toInt()} m, punti utili ${pts.size}).\n" + renderSessions()
    }

    private fun haversine(a: FloatArray, b: FloatArray): Double {
        val r = 6371000.0
        val dLat = Math.toRadians((b[0] - a[0]).toDouble())
        val dLon = Math.toRadians((b[1] - a[1]).toDouble())
        val s = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(a[0].toDouble())) * kotlin.math.cos(Math.toRadians(b[0].toDouble())) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        return 2 * r * kotlin.math.asin(kotlin.math.sqrt(s))
    }

    /** 4F: servizio in primo piano che tiene viva la registrazione a schermo
     *  spento; se il battito non e' collegato, avvia anche la Via 3. */
    private fun toggleRecording() {
        if (recOn) {
            try { stopService(Intent(this, HrKeepAliveService::class.java)) } catch (e: Exception) { }
            recOn = false
            log4.text = "Registrazione continua FERMATA.\n" + renderSessions()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            @Suppress("DEPRECATION") requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 991)
        }
        try {
            val i = Intent(this, HrKeepAliveService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            recOn = true
            log4.text = "Registrazione continua ATTIVA: la Sonda resta viva a schermo spento e salva ogni pacchetto su file.\n" + renderSessions()
            if (gatt == null && !bleScanning) toggleBle()
        } catch (e: Exception) {
            log4.text = "Registrazione continua non avviata: ${e.message}\n" + renderSessions()
        }
    }

    // ================= VIA 4: marcatori sessione + estrazione =================
    private fun loadMarkers(): JSONArray {
        val raw = getSharedPreferences("sonda", Context.MODE_PRIVATE).getString("sess_markers", "[]") ?: "[]"
        return try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
    }

    private fun saveMarkers(m: JSONArray) {
        getSharedPreferences("sonda", Context.MODE_PRIVATE).edit().putString("sess_markers", m.toString()).apply()
    }

    private fun markSession(tipo: String, inizio: Boolean) {
        val m = loadMarkers()
        val now = Instant.now().toString()
        if (inizio) {
            for (i in 0 until m.length()) {
                val o = m.getJSONObject(i)
                if (o.getString("tipo") == tipo && o.isNull("fine")) o.put("fine", now)
            }
            m.put(JSONObject().put("tipo", tipo).put("inizio", now).put("fine", JSONObject.NULL))
        } else {
            var closed = false
            for (i in m.length() - 1 downTo 0) {
                val o = m.getJSONObject(i)
                if (o.getString("tipo") == tipo && o.isNull("fine")) { o.put("fine", now); closed = true; break }
            }
            if (!closed) { log4.text = "Nessuna sessione $tipo aperta da chiudere.\n" + renderSessions(); return }
        }
        saveMarkers(m)
        log4.text = renderSessions()
    }

    private fun renderSessions(): String {
        val m = loadMarkers()
        if (m.length() == 0) return "Via 4: nessuna sessione segnata. Premi INIZIO quando cominci (pesi o cardio) e FINE quando termini."
        val sb = StringBuilder("Sessioni segnate:\n")
        for (i in 0 until m.length()) {
            val o = m.getJSONObject(i)
            sb.append("• ${o.getString("tipo")}: ${o.getString("inizio")} → ${if (o.isNull("fine")) "IN CORSO" else o.getString("fine")}\n")
        }
        sb.append("\nA fine allenamento premi 4E per estrarre i dati delle finestre.")
        return sb.toString()
    }

    private suspend fun extractSessions() {
        val m = loadMarkers()
        if (m.length() == 0) { log4.text = "Nessuna sessione da estrarre: segna prima INIZIO/FINE."; return }
        log4.text = "Estrazione in corso..."
        val client = try { HealthConnectClient.getOrCreate(this) } catch (e: Exception) { null }
        var granted: Set<String> = emptySet()
        if (client != null) { try { granted = client.permissionController.getGrantedPermissions() } catch (e: Exception) { } }
        val out = JSONArray()
        val sb = StringBuilder()
        for (i in 0 until m.length()) {
            val o = m.getJSONObject(i)
            val tipo = o.getString("tipo")
            val t0 = Instant.parse(o.getString("inizio"))
            val t1 = if (o.isNull("fine")) Instant.now() else Instant.parse(o.getString("fine"))
            val win = hrStats.filter { it[0] in t0.toEpochMilli()..t1.toEpochMilli() }
            val bpms = win.map { it[1].toInt() }
            val withRr = win.count { it[2] == 1L }
            val withEn = win.count { it[3] == 1L }
            val lens = win.map { it[4].toInt() }.toSet()
            val rep = JSONObject().put("tipo", tipo).put("inizio", t0.toString()).put("fine", t1.toString())
                .put("ble_campioni", win.size)
                .put("ble_bpm_min", bpms.minOrNull() ?: 0).put("ble_bpm_max", bpms.maxOrNull() ?: 0)
                .put("ble_bpm_medio", if (bpms.isEmpty()) 0.0 else bpms.average())
                .put("ble_pacchetti_con_RR", withRr).put("ble_pacchetti_con_energia", withEn)
                .put("ble_lunghezze_pacchetto", JSONArray(lens.toList()))
            sb.append("\n== $tipo ==\n${t0} → ${t1}\n")
            sb.append("Bluetooth: ${win.size} campioni · bpm min ${bpms.minOrNull() ?: "-"} / medio ${if (bpms.isEmpty()) "-" else "%.0f".format(bpms.average())} / max ${bpms.maxOrNull() ?: "-"} · pacchetti con RR: $withRr · con energia: $withEn · lunghezze pacchetto: ${lens.joinToString()}\n")
            if (client != null) {
                val trf = TimeRangeFilter.between(t0, t1)
                suspend fun <T : androidx.health.connect.client.records.Record> rd(perm: String, klass: kotlin.reflect.KClass<T>): List<T>? {
                    if (!granted.contains(perm)) return null
                    return try { client.readRecords(ReadRecordsRequest(klass, trf)).records } catch (e: Exception) { null }
                }
                val ex = rd(HealthPermission.getReadPermission(ExerciseSessionRecord::class), ExerciseSessionRecord::class)
                if (ex == null) sb.append("Health Connect: permesso allenamenti non concesso (premi il pulsante 2 e attiva tutti gli interruttori).\n")
                else {
                    sb.append("Health Connect: ${ex.size} sessioni di allenamento nella finestra")
                    ex.forEach { sb.append(" [tipo=${it.exerciseType} ${it.startTime} → ${it.endTime}]") }
                    sb.append("\n")
                    rep.put("hc_sessioni", ex.size)
                }
                val hr = rd(HealthPermission.getReadPermission(HeartRateRecord::class), HeartRateRecord::class)
                if (hr != null) { val n = hr.sumOf { it.samples.size }; sb.append("HC battito: ${hr.size} record, $n campioni\n"); rep.put("hc_bpm_campioni", n) }
                val st = rd(HealthPermission.getReadPermission(StepsRecord::class), StepsRecord::class)
                if (st != null) { val n = st.sumOf { it.count }; sb.append("HC passi nella finestra: $n\n"); rep.put("hc_passi", n) }
                val di = rd(HealthPermission.getReadPermission(DistanceRecord::class), DistanceRecord::class)
                if (di != null) { val n = di.sumOf { it.distance.inMeters }; sb.append("HC distanza: ${"%.0f".format(n)} m\n"); rep.put("hc_distanza_m", n) }
                val tc = rd(HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class), TotalCaloriesBurnedRecord::class)
                if (tc != null) { val n = tc.sumOf { it.energy.inKilocalories }; sb.append("HC calorie totali: ${"%.0f".format(n)} kcal\n"); rep.put("hc_calorie_totali", n) }
                val ac = rd(HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class), ActiveCaloriesBurnedRecord::class)
                if (ac != null) { val n = ac.sumOf { it.energy.inKilocalories }; sb.append("HC calorie attive: ${"%.0f".format(n)} kcal\n"); rep.put("hc_calorie_attive", n) }
            }
            out.put(rep)
        }
        exportAll.put("sessioni_allenamento", out)
        exportAll.put("sessioni_hr_raw", hrRaw.toString())
        log4.text = sb.toString() + "\nReport completo nell'export (pulsante in fondo)."
    }
}
