package it.yoghi.remote

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Schermata unica: stato, campo per il codice di collegamento, pulsanti per
 * salvare e per aprire le impostazioni di accessibilita'.
 */
class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private lateinit var urlField: EditText
    private lateinit var secretField: EditText
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 2000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        // Edge-to-edge (targetSdk 35+): applica gli insets di sistema al contenitore.
        root.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
            v.setPadding(48 + bars.left, 48 + bars.top, 48 + bars.right, 48 + bars.bottom)
            insets
        }

        root.addView(TextView(this).apply {
            text = "Yoghi Remote"
            textSize = 24f
        })
        root.addView(TextView(this).apply {
            text = "Controllo remoto del telefono da parte di Yoghi, solo quando lo attivi tu."
            textSize = 14f
        })

        statusView = TextView(this).apply { textSize = 15f; setPadding(0, 32, 0, 32) }
        root.addView(statusView)

        root.addView(TextView(this).apply { text = "Indirizzo del relay" })
        urlField = EditText(this).apply {
            setText(Prefs.relayUrl(this@MainActivity))
            setSingleLine(true)
        }
        root.addView(urlField)

        root.addView(TextView(this).apply { text = "Codice di collegamento (te lo da' Yoghi)" })
        secretField = EditText(this).apply {
            setText(Prefs.secret(this@MainActivity))
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        root.addView(secretField)

        root.addView(Button(this).apply {
            text = "Salva e avvia"
            setOnClickListener {
                Prefs.save(this@MainActivity, urlField.text.toString(), secretField.text.toString())
                startPollService()
                WatchdogScheduler.enqueue(this@MainActivity)
                // Remote 2.0: senza esenzione dall'ottimizzazione batteria,
                // Samsung addormenta il servizio e i comandi restano in coda.
                maybeRequestBatteryExemption()
                refreshStatus()
            }
        })
        root.addView(Button(this).apply {
            text = "Apri impostazioni Accessibilita'"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })
        root.addView(Button(this).apply {
            text = "Ferma il servizio"
            setOnClickListener {
                stopService(Intent(this@MainActivity, PollService::class.java))
                Prefs.setStatus(this@MainActivity, "Servizio fermato da Nicola")
                refreshStatus()
            }
        })
        root.addView(TextView(this).apply {
            text = "Attivazione (una volta sola): 1) inserisci il codice e tocca «Salva e avvia»; " +
                "2) in Accessibilita' attiva «Yoghi Remote»; 3) lascia l'app installata: " +
                "da li' Yoghi puo' vedere e toccare lo schermo finche' il servizio resta attivo."
            textSize = 13f
            setPadding(0, 32, 0, 0)
        })

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        if (Prefs.secret(this).isNotEmpty()) {
            startPollService()
            WatchdogScheduler.enqueue(this)
        }
    }

    /**
     * Propone l'esenzione dall'ottimizzazione batteria (una volta, al gesto di
     * attivazione): il sistema mostra la sua schermata di conferma e Nicola
     * decide. Se l'esenzione e' gia' concessa, non propone nulla.
     */
    private fun maybeRequestBatteryExemption() {
        try {
            val pm = getSystemService(PowerManager::class.java)
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
                startActivity(intent)
            }
        } catch (t: Throwable) {
            // schermata non disponibile su questo dispositivo: si prosegue comunque
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    private fun startPollService() {
        val intent = Intent(this, PollService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }

    private fun refreshStatus() {
        val a11y = RemoteAccessibilityService.instance != null
        statusView.text = "Stato: ${Prefs.status(this)}\n" +
            "Accessibilita': ${if (a11y) "ATTIVA" else "non attiva"}"
    }
}
