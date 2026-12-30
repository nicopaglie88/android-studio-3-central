package it.yoghi.remote

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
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
import android.widget.Switch
import android.widget.TextView

/**
 * Home Remote 3.4 (richiesta di Nicola, 2026-12-29): schermata pulita e
 * VERITIERA. Solo:
 * - tasto grande ACCENDI/SPEGNI guidato dal segnale di vita VERO del
 *   servizio (heartbeat a ogni giro di ascolto): verde «SPEGNI» se il
 *   servizio e' davvero in ascolto, rosso «ACCENDI» se e' fermo per
 *   qualsiasi motivo — mai piu' un tasto che dice SPEGNI col servizio
 *   gia' fermato da solo;
 * - tre LED di stato veri: Servizio, Accessibilita', Telefono;
 * - interruttore NOTTURNO (garanzia anti-sonno: col Notturno attivo il
 *   servizio non si ferma mai da solo e Yoghi puo' svegliare/sbloccare
 *   il telefono di notte per le prove);
 * - interruttore SALVAGUARDIA BATTERIA (stop automatico a batteria dopo
 *   il timeout scelto in Impostazioni; non vale col Notturno attivo);
 * - un solo tasto IMPOSTAZIONI: codice, relay, PIN, segno, timeout,
 *   accessibilita' ed esenzione batteria vivono li' dentro.
 */
class MainActivity : Activity() {

    private lateinit var statusView: TextView
    private lateinit var ledService: TextView
    private lateinit var ledA11y: TextView
    private lateinit var ledPhone: TextView
    private lateinit var toggleButton: Button
    private lateinit var nightSwitch: Switch
    private lateinit var saverSwitch: Switch
    private lateinit var saverDesc: TextView
    private lateinit var tapBlockSwitch: Switch
    private lateinit var tapBlockDesc: TextView
    private lateinit var darkSwitch: Switch
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 2000)
        }
    }

    companion object {
        private val GREEN = Color.rgb(46, 125, 50)
        private val RED = Color.rgb(198, 40, 40)
        private val LED_ON = Color.rgb(67, 160, 71)
        private val LED_OFF = Color.rgb(198, 40, 40)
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
            textSize = 20f
        })
        root.addView(TextView(this).apply {
            text = "Controllo remoto del telefono da parte di Yoghi, solo quando lo attivi tu."
            textSize = 12f
        })

        statusView = TextView(this).apply { textSize = 13f; setPadding(0, 24, 0, 4) }
        root.addView(statusView)

        val ledRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8, 0, 24)
        }
        ledService = ledView()
        ledA11y = ledView()
        ledPhone = ledView()
        ledRow.addView(ledService)
        ledRow.addView(ledA11y)
        ledRow.addView(ledPhone)
        root.addView(ledRow)

        toggleButton = Button(this).apply {
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 240
            ).apply { setMargins(0, 8, 0, 40) }
            setOnClickListener { onToggle() }
        }
        root.addView(toggleButton)

        nightSwitch = Switch(this).apply {
            text = "CONTINUA"
            textSize = 15f
            setPadding(0, 16, 0, 0)
            setOnCheckedChangeListener { _, on -> Prefs.setNightMode(this@MainActivity, on); refreshStatus() }
        }
        root.addView(nightSwitch)
        root.addView(TextView(this).apply {
            text = "Attivo: il servizio non si addormenta mai (nemmeno a batteria) " +
                "e Yoghi puo' svegliare e sbloccare il telefono di notte per le prove, mentre dormi."
            textSize = 13f
            setPadding(0, 4, 0, 24)
        })

        saverSwitch = Switch(this).apply {
            text = "SALVAGUARDIA BATTERIA"
            textSize = 15f
            setOnCheckedChangeListener { _, on -> Prefs.setBatterySaver(this@MainActivity, on); refreshStatus() }
        }
        root.addView(saverSwitch)
        saverDesc = TextView(this).apply {
            textSize = 13f
            setPadding(0, 4, 0, 32)
        }
        root.addView(saverDesc)

        tapBlockSwitch = Switch(this).apply {
            text = "BLOCCO TAP (ANTI-TAP)"
            textSize = 15f
            setOnCheckedChangeListener { _, on ->
                // Remote 3.12 (semantica di Nicola, 2026-12-29 14:25):
                // l'interruttore ABILITA la funzione, non comanda il
                // blocco. Acceso: quando Yoghi si collega il blocco parte
                // da solo. Spento: la funzione e' disabilitata e un
                // blocco attivo si toglie subito.
                if (!on) RemoteAccessibilityService.instance?.hideTapBlock()
                Prefs.setTapBlockEnabled(this@MainActivity, on)
                refreshStatus()
            }
        }
        root.addView(tapBlockSwitch)
        tapBlockDesc = TextView(this).apply {
            textSize = 13f
            setPadding(0, 4, 0, 32)
        }
        root.addView(tapBlockDesc)

        // Remote 3.21 (Nicola 2026-12-30 10:02): impostazione sua,
        // default acceso — «di default sempre attivo».
        darkSwitch = Switch(this).apply {
            text = "DISPLAY SPENTO"
            textSize = 15f
            setOnCheckedChangeListener { _, on -> Prefs.setDarkScreenEnabled(this@MainActivity, on); refreshStatus() }
        }
        root.addView(darkSwitch)
        root.addView(TextView(this).apply {
            text = "Acceso: durante una sessione, pochi secondi dopo " +
                "lo sblocco e dopo ogni comando di Yoghi, lo schermo " +
                "diventa nero e resta accesa solo la pillola «Yoghi " +
                "attivo» in alto: il telefono sembra spento, ma sai che " +
                "sta lavorando. Dalla pillola esci come sempre " +
                "(pressione di 3 secondi o scorrimento). Spento: " +
                "durante le sessioni lo schermo resta acceso com'e' ora."
            textSize = 13f
            setPadding(0, 4, 0, 32)
        })

        root.addView(Button(this).apply {
            text = "IMPOSTAZIONI"
            textSize = 16f
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        })
        root.addView(TextView(this).apply {
            text = "In Impostazioni: dashboard delle ultime 24 ore, codice di collegamento, relay, PIN, segno, " +
                "tempo di stop a batteria, accessibilita', esenzione batteria. " +
                "Lo spegnimento col tasto grande e' definitivo: nemmeno il controllo " +
                "periodico riaccende il servizio, finche' non tocchi di nuovo ACCENDI."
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

    private fun ledView(): TextView = TextView(this).apply {
        textSize = 12.5f
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun setLed(view: TextView, label: String, on: Boolean) {
        view.text = "● $label"
        view.setTextColor(if (on) LED_ON else LED_OFF)
    }

    /**
     * Il tasto segue lo stato VERO: se il servizio e' in ascolto (segnale
     * di vita fresco) il tap lo spegne; in ogni altro caso il tap lo
     * accende — anche se era «abilitato» ma fermo da solo.
     */
    private fun onToggle() {
        if (Prefs.isServiceAlive(this)) {
            Prefs.setEnabled(this, false)
            stopService(Intent(this, PollService::class.java))
            Prefs.setStatus(this, "Servizio fermato da Nicola (remoto disabilitato)")
        } else {
            Prefs.setEnabled(this, true)
            Prefs.setAutoStopped(this, false)
            Prefs.markCommandReceived(this)
            // Dashboard 24 ore (Remote 3.5): attivazione di Nicola.
            StatsStore.logNicolaActivation(this)
            startPollService()
            WatchdogScheduler.enqueue(this)
            // Senza esenzione dall'ottimizzazione batteria, Samsung
            // addormenta il servizio e i comandi restano in coda.
            maybeRequestBatteryExemption()
        }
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
        val alive = Prefs.isServiceAlive(this)
        val a11y = RemoteAccessibilityService.instance != null
        val locked = DeviceStatus.isKeyguardLocked(this)
        val charging = DeviceStatus.isCharging(this)
        val pct = DeviceStatus.batteryPercent(this)
        statusView.text = "Stato: ${Prefs.status(this)}\n" +
            "Telefono: ${if (locked) "bloccato" else "sbloccato"}, " +
            (if (charging) "in carica" else "a batteria") + (if (pct >= 0) " $pct%" else "")
        setLed(ledService, "Servizio", alive)
        setLed(ledA11y, "Accessibilita'", a11y)
        setLed(ledPhone, if (locked) "Bloccato" else "Sbloccato", !locked)
        toggleButton.text = if (alive) "SPEGNI" else "ACCENDI"
        toggleButton.setBackgroundColor(if (alive) GREEN else RED)
        setSwitch(nightSwitch, Prefs.isNightMode(this))
        setSwitch(saverSwitch, Prefs.isBatterySaver(this))
        // Remote 3.12: l'interruttore mostra l'ABILITAZIONE della
        // funzione (la scelta di Nicola); se il blocco e' attivo in
        // questo momento si legge nella riga sotto, non dall'interruttore.
        setSwitch(tapBlockSwitch, Prefs.isTapBlockEnabled(this))
        setSwitch(darkSwitch, Prefs.isDarkScreenEnabled(this))
        val blockNow = RemoteAccessibilityService.instance?.isTapBlockActive() == true
        tapBlockDesc.text = "Acceso: quando Yoghi si collega (inizio sessione), " +
            "lo schermo si blocca da solo e i tuoi tocchi non passano, cosi' " +
            "il collaudo non viene disturbato. Il blocco resta pieno per " +
            "TUTTA la sessione, fino a che Yoghi non ha finito. Per " +
            "riprendere il controllo tieni premuta 3 secondi la pillola " +
            "«Yoghi attivo» in alto, oppure scorrila da sinistra a destra. " +
            "A fine sessione il telefono si blocca da " +
            "solo, se non hai preso tu il controllo. Spento: lo schermo " +
            "resta sempre utilizzabile.\n" +
            "Blocco attivo adesso: ${if (blockNow) "SI'" else "no"}"
        saverDesc.text = "Attiva: a batteria il servizio si ferma dopo " +
            "${Prefs.batteryTimeoutMin(this)} min senza comandi (tempo in Impostazioni). " +
            "Con CONTINUA attivo non si ferma mai. In carica non si ferma mai."
    }

    /** Aggiorna un interruttore senza far scattare il suo listener. */
    private fun setSwitch(sw: Switch, on: Boolean) {
        if (sw.isChecked == on) return
        sw.setOnCheckedChangeListener(null)
        sw.isChecked = on
        sw.setOnCheckedChangeListener { _, checked ->
            when (sw) {
                nightSwitch -> Prefs.setNightMode(this, checked)
                darkSwitch -> Prefs.setDarkScreenEnabled(this, checked)
                tapBlockSwitch -> {
                    // Remote 3.12: abilitazione soltanto; spegnendo si
                    // toglie anche un blocco attivo.
                    if (!checked) RemoteAccessibilityService.instance?.hideTapBlock()
                    Prefs.setTapBlockEnabled(this, checked)
                }
                else -> Prefs.setBatterySaver(this, checked)
            }
            refreshStatus()
        }
    }
}
