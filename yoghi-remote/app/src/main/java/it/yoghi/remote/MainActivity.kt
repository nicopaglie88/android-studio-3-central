package it.yoghi.remote

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.app.Activity
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Home Remote 3.0: stato e interruttore grande ACCENDI/SPEGNI.
 * Il codice di collegamento NON compare piu' qui (ne' in chiaro ne'
 * modificabile): la home mostra solo «configurato ••••» e la modifica
 * vive in SettingsActivity. Sotto, righe-tap per Accessibilita',
 * esenzione batteria, politica carica, PIN e Impostazioni.
 */
class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private lateinit var toggleButton: Button
    private lateinit var a11yRow: Button
    private lateinit var batteryRow: Button
    private lateinit var codeRow: Button
    private lateinit var policyRow: Button
    private lateinit var pinRow: Button
    private lateinit var patternRow: Button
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

        statusView = TextView(this).apply { textSize = 15f; setPadding(0, 32, 0, 16) }
        root.addView(statusView)

        toggleButton = Button(this).apply {
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 220
            ).apply { setMargins(0, 16, 0, 32) }
            setOnClickListener { onToggle() }
        }
        root.addView(toggleButton)

        a11yRow = rowButton {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        root.addView(a11yRow)
        batteryRow = rowButton { maybeRequestBatteryExemption() }
        root.addView(batteryRow)
        codeRow = rowButton { openSettings() }
        root.addView(codeRow)
        policyRow = rowButton { cycleBatteryTimeout() }
        root.addView(policyRow)
        pinRow = rowButton { openSettings() }
        root.addView(pinRow)
        patternRow = rowButton { openSettings() }
        root.addView(patternRow)

        root.addView(Button(this).apply {
            text = "Impostazioni (codice, relay, PIN, segno)"
            setOnClickListener { openSettings() }
        })
        root.addView(TextView(this).apply {
            text = "Politica carica: in carica il servizio resta sempre attivo; " +
                "a batteria si ferma da solo dopo il tempo senza comandi scelto qui sopra. " +
                "Lo spegnimento da questo tasto e' definitivo: nemmeno il controllo " +
                "periodico lo riaccende, finche' non tocchi di nuovo ACCENDI."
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
        // Avvio automatico solo se il remoto e' abilitato (Remote 3.0):
        // dopo uno SPEGNI manuale, riaprire l'app non riaccende il servizio.
        if (Prefs.isEnabled(this) && Prefs.secret(this).isNotEmpty()) {
            startPollService()
            WatchdogScheduler.enqueue(this)
        }
    }

    private fun rowButton(onClick: () -> Unit): Button = Button(this).apply {
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        isAllCaps = false
        textSize = 15f
        setOnClickListener { onClick() }
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun onToggle() {
        if (Prefs.isEnabled(this)) {
            Prefs.setEnabled(this, false)
            stopService(Intent(this, PollService::class.java))
            Prefs.setStatus(this, "Servizio fermato da Nicola (remoto disabilitato)")
        } else {
            Prefs.setEnabled(this, true)
            Prefs.setAutoStopped(this, false)
            Prefs.markCommandReceived(this)
            startPollService()
            WatchdogScheduler.enqueue(this)
            // Senza esenzione dall'ottimizzazione batteria, Samsung
            // addormenta il servizio e i comandi restano in coda.
            maybeRequestBatteryExemption()
        }
        refreshStatus()
    }

    /** Politica carica: il tap ruota il timeout a batteria 15 -> 30 -> 60. */
    private fun cycleBatteryTimeout() {
        val next = when (Prefs.batteryTimeoutMin(this)) {
            15 -> 30
            30 -> 60
            else -> 15
        }
        Prefs.setBatteryTimeoutMin(this, next)
        refreshStatus()
    }

    /**
     * Propone l'esenzione dall'ottimizzazione batteria: il sistema mostra
     * la sua schermata di conferma e Nicola decide. Se l'esenzione e' gia'
     * concessa, non propone nulla.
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
        if (!::statusView.isInitialized) return
        val enabled = Prefs.isEnabled(this)
        val a11y = RemoteAccessibilityService.instance != null
        val pm = getSystemService(PowerManager::class.java)
        val exempt = try {
            pm.isIgnoringBatteryOptimizations(packageName)
        } catch (t: Throwable) {
            false
        }
        val charging = DeviceStatus.isCharging(this)
        val pct = DeviceStatus.batteryPercent(this)
        statusView.text = "Stato: ${Prefs.status(this)}\n" +
            "Remoto: ${if (enabled) "ABILITATO" else "DISABILITATO"}" +
            (if (Prefs.isAutoStopped(this)) " (fermo per inattivita' a batteria)" else "") + "\n" +
            "Telefono: ${if (DeviceStatus.isKeyguardLocked(this)) "bloccato" else "sbloccato"}, " +
            (if (charging) "in carica" else "a batteria") + (if (pct >= 0) " $pct%" else "")
        toggleButton.text = if (enabled) "SPEGNI" else "ACCENDI"
        a11yRow.text = "Accessibilita': ${if (a11y) "ATTIVA" else "non attiva"} — tocca per aprire"
        batteryRow.text = "Esenzione batteria: ${if (exempt) "concessa" else "NON concessa"} — tocca per chiedere"
        codeRow.text = "Codice di collegamento: " +
            (if (Prefs.secret(this).isNotEmpty()) "configurato ••••" else "NON configurato") +
            " — tocca per modificare"
        policyRow.text = "Politica carica: in carica sempre attivo · a batteria stop dopo " +
            "${Prefs.batteryTimeoutMin(this)} min senza comandi — tocca per cambiare"
        pinRow.text = "PIN di sblocco (solo sul telefono): " +
            (if (PinStore.hasPin(this)) "configurato ••••" else "non configurato") +
            " — tocca per gestire"
        patternRow.text = "Segno di sblocco (solo sul telefono): " +
            (if (PinStore.hasPattern(this)) "configurato ••••" else "non configurato") +
            " — tocca per gestire"
    }
}
