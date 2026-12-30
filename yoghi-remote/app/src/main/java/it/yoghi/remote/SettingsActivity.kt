package it.yoghi.remote

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Impostazioni Remote 3.0 (schermata separata dalla home):
 * - codice di collegamento: il valore attuale NON viene mai mostrato;
 *   il campo parte vuoto e vuoto = nessuna modifica; sostituire un codice
 *   esistente richiede una conferma esplicita — salvare non puo' azzerare
 *   un codice per sbaglio;
 * - URL relay: precompilato (non e' un segreto), vuoto = nessuna modifica;
 * - PIN di sblocco: campo numerico dedicato, salvato cifrato con Android
 *   Keystore tramite PinStore, mai mostrato; tasto dedicato per cancellarlo;
 * - segno di sblocco (Remote 3.1): griglia 3x3 su cui Nicola disegna il
 *   segno DUE volte (devono coincidere); la sequenza di punti viene salvata
 *   cifrata nello stesso PinStore, mai mostrata; tasto dedicato per
 *   cancellarlo. Il blocco di Nicola e' il segno, non il PIN (rettifica
 *   2026-12-29): in unlock_attempt il segno ha la precedenza.
 */
class SettingsActivity : Activity() {

    companion object {
        private const val REQ_PICK_HANDOVER = 4711
    }

    private lateinit var urlField: EditText
    private lateinit var codeField: EditText
    private lateinit var pinField: EditText
    private lateinit var codeStateView: TextView
    private lateinit var pinStateView: TextView
    private lateinit var patternStateView: TextView
    private lateinit var patternGrid: PatternGridView
    private lateinit var timeoutStateView: TextView
    private lateinit var statsView: TextView

    /** Primo disegno del segno, in attesa del secondo di conferma. */
    private var pendingPattern: IntArray? = null

    /** Selettore del pacchetto di passaggio (rotazione chiave). */
    @Deprecated("API classica: questa Activity non e' una ComponentActivity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_HANDOVER && resultCode == RESULT_OK) {
            data?.data?.let { askHandoverCode(it) }
        }
    }

    private fun confirmExportHandover() {
        AlertDialog.Builder(this)
            .setTitle("Preparare il cambio chiave?")
            .setMessage(
                "Viene scritto in Download un pacchetto cifrato con codice di " +
                    "collegamento e impostazioni, protetto da un codice a 6 cifre " +
                    "mostrato qui a video. Serve solo nella sessione di rotazione: " +
                    "la nuova app lo importa con lo stesso codice. PIN e segno NON " +
                    "sono nel pacchetto: si reimpostano dopo."
            )
            .setPositiveButton("Esporta") { _, _ ->
                try {
                    val code = HandoverKit.exportPackage(this)
                    AlertDialog.Builder(this)
                        .setTitle("Codice di passaggio")
                        .setMessage(
                            "Codice: $code\n\nTienilo a video: va digitato nella nuova " +
                                "app all'importazione. Non chiudere questa schermata " +
                                "finche' non hai completato il passaggio."
                        )
                        .setPositiveButton("Ho il codice", null)
                        .show()
                } catch (t: Throwable) {
                    Toast.makeText(this, "Esportazione non riuscita: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun askHandoverCode(uri: android.net.Uri) {
        val input = EditText(this).apply {
            setSingleLine(true)
            hint = "codice a 6 cifre"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        AlertDialog.Builder(this)
            .setTitle("Importa pacchetto di passaggio")
            .setView(input)
            .setPositiveButton("Importa") { _, _ ->
                val ok = HandoverKit.importPackage(this, uri, input.text.toString())
                if (ok) {
                    refreshStates()
                    Toast.makeText(this, "Pacchetto importato: codice e impostazioni ripristinati", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(this, "Importazione non riuscita: codice errato o pacchetto non valido", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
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
            text = "Impostazioni"
            textSize = 22f
        })

        statsView = TextView(this).apply { textSize = 14f; setPadding(0, 24, 0, 8) }
        root.addView(statsView)

        codeStateView = TextView(this).apply { textSize = 14f; setPadding(0, 24, 0, 8) }
        root.addView(codeStateView)
        root.addView(TextView(this).apply { text = "Nuovo codice di collegamento (vuoto = non modificare)" })
        codeField = EditText(this).apply {
            setSingleLine(true)
            hint = "lascia vuoto per mantenere il codice attuale"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        root.addView(codeField)

        root.addView(TextView(this).apply {
            text = "Indirizzo del relay"
            setPadding(0, 24, 0, 0)
        })
        urlField = EditText(this).apply {
            setText(Prefs.relayUrl(this@SettingsActivity))
            setSingleLine(true)
        }
        root.addView(urlField)

        pinStateView = TextView(this).apply { textSize = 14f; setPadding(0, 32, 0, 8) }
        root.addView(pinStateView)
        root.addView(TextView(this).apply {
            text = "PIN di sblocco del telefono (resta solo su questo telefono, cifrato; vuoto = non modificare)"
        })
        pinField = EditText(this).apply {
            setSingleLine(true)
            hint = "solo cifre, da 4 a 10"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        root.addView(pinField)

        patternStateView = TextView(this).apply { textSize = 14f; setPadding(0, 32, 0, 8) }
        root.addView(patternStateView)
        root.addView(TextView(this).apply {
            text = "Segno di sblocco del telefono: disegnalo qui sotto col dito, " +
                "poi disegnalo una seconda volta uguale per confermare. " +
                "Resta solo su questo telefono, cifrato."
        })
        patternGrid = PatternGridView(this).apply {
            onPatternComplete = { seq -> onPatternDrawn(seq) }
        }
        root.addView(patternGrid)

        timeoutStateView = TextView(this).apply { textSize = 14f; setPadding(0, 32, 0, 8) }
        root.addView(timeoutStateView)
        root.addView(Button(this).apply {
            text = "Cambia tempo di stop a batteria"
            setOnClickListener { cycleBatteryTimeout() }
        })
        root.addView(Button(this).apply {
            text = "Accessibilita': apri le impostazioni di sistema"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "Esenzione batteria: chiedi o verifica"
            setOnClickListener { requestBatteryExemption() }
        })

        // Rotazione chiave di firma (Remote 3.26): passaggio di consegne
        // cifrato verso la nuova installazione (HandoverKit). Il codice a
        // 6 cifre resta solo a video su questo telefono.
        root.addView(TextView(this).apply {
            text = "Cambio chiave (solo nella sessione di rotazione)"
            textSize = 14f
            setPadding(0, 32, 0, 8)
        })
        root.addView(Button(this).apply {
            text = "Prepara cambio chiave (esporta)"
            setOnClickListener { confirmExportHandover() }
        })
        root.addView(Button(this).apply {
            text = "Importa pacchetto di passaggio"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                }
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQ_PICK_HANDOVER)
            }
        })

        root.addView(Button(this).apply {
            text = "Salva impostazioni"
            setOnClickListener { onSave() }
        })
        root.addView(Button(this).apply {
            text = "Cancella PIN"
            setOnClickListener { confirmClearPin() }
        })
        root.addView(Button(this).apply {
            text = "Cancella segno"
            setOnClickListener { confirmClearPattern() }
        })
        root.addView(Button(this).apply {
            text = "Indietro"
            setOnClickListener { finish() }
        })
        root.addView(TextView(this).apply {
            text = "PIN e segno servono alla sonda di sblocco remoto (unlock_attempt): " +
                "non lasciano mai il telefono e non vengono mostrati da nessuna parte. " +
                "Se il segno e' configurato, unlock_attempt usa il segno (il PIN resta " +
                "di riserva). «Cancella PIN» e «Cancella segno» li rimuovono in modo definitivo."
            textSize = 13f
            setPadding(0, 32, 0, 0)
        })

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
        refreshStates()
    }

    /** Tempo di stop a batteria: il tap ruota 15 -> 30 -> 60 minuti. */
    private fun cycleBatteryTimeout() {
        val next = when (Prefs.batteryTimeoutMin(this)) {
            15 -> 30
            30 -> 60
            else -> 15
        }
        Prefs.setBatteryTimeoutMin(this, next)
        refreshStates()
    }

    /** Esenzione dall'ottimizzazione batteria (spostata qui dalla home 3.4). */
    private fun requestBatteryExemption() {
        try {
            val pm = getSystemService(PowerManager::class.java)
            if (pm.isIgnoringBatteryOptimizations(packageName)) {
                Toast.makeText(this, "Esenzione gia' concessa", Toast.LENGTH_SHORT).show()
            } else {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:$packageName"))
                startActivity(intent)
            }
        } catch (t: Throwable) {
            Toast.makeText(this, "Schermata non disponibile su questo dispositivo", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::statsView.isInitialized) refreshStates()
    }

    private fun refreshStates() {
        // Dashboard ultime 24 ore (Remote 3.5, richiesta di Nicola):
        // attivazioni automatiche di Yoghi, attivazioni di Nicola,
        // minuti di attivita' remota. I conteggi partono dall'installazione
        // della 3.5: prima l'app non registrava nulla.
        val s = StatsStore.summary(this)
        statsView.text = "Dashboard — ultime 24 ore\n" +
            "Attivazioni di Yoghi (sveglia/sblocco da remoto): ${s.yoghiActivations}\n" +
            "Attivazioni di Nicola (tasto ACCENDI): ${s.nicolaActivations}\n" +
            "Attivita' remota di Yoghi: ${s.remoteMinutes} min"
        timeoutStateView.text = "Tempo di stop a batteria: ${Prefs.batteryTimeoutMin(this)} min " +
            "senza comandi (vale solo con Salvaguardia attiva e Continua spento)"
        codeStateView.text = "Codice attuale: " +
            if (Prefs.secret(this).isNotEmpty()) "configurato •••• (non mostrato)" else "non configurato"
        pinStateView.text = "PIN attuale: " +
            if (PinStore.hasPin(this)) "configurato •••• (non mostrato)" else "non configurato"
        patternStateView.text = "Segno attuale: " +
            if (PinStore.hasPattern(this)) "configurato •••• (non mostrato)" else "non configurato"
    }

    /**
     * Disegno del segno sulla griglia: il primo passaggio viene tenuto in
     * memoria (solo in questa schermata) e il secondo deve coincidere,
     * come nell'impostazione del segno di sistema. Almeno 4 punti, come
     * richiede Android per il segno di blocco.
     */
    private fun onPatternDrawn(seq: IntArray) {
        val pending = pendingPattern
        if (pending == null) {
            if (seq.size < 4) {
                Toast.makeText(this, "Segno troppo corto: servono almeno 4 punti", Toast.LENGTH_LONG).show()
                patternGrid.clearPattern()
                return
            }
            pendingPattern = seq.copyOf()
            patternGrid.clearPattern()
            Toast.makeText(this, "Ora disegna di nuovo lo stesso segno per confermare", Toast.LENGTH_LONG).show()
            return
        }
        pendingPattern = null
        patternGrid.clearPattern()
        if (seq.contentEquals(pending)) {
            PinStore.setPattern(this, seq)
            refreshStates()
            Toast.makeText(this, "Segno salvato (cifrato, solo su questo telefono)", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "I due segni non coincidono: ricomincia", Toast.LENGTH_LONG).show()
        }
        pending.fill(-1)
        seq.fill(-1)
    }

    private fun confirmClearPattern() {
        if (!PinStore.hasPattern(this)) {
            Toast.makeText(this, "Nessun segno configurato", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Cancellare il segno?")
            .setMessage("Il segno di sblocco verra' rimosso dal telefono in modo definitivo. La sonda di sblocco remoto non potra' piu' usarlo.")
            .setPositiveButton("Cancella") { _, _ ->
                PinStore.clearPattern(this)
                refreshStates()
                Toast.makeText(this, "Segno cancellato", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun onSave() {
        val newCode = codeField.text.toString().trim()
        val existingCode = Prefs.secret(this)
        if (newCode.isNotEmpty() && existingCode.isNotEmpty() && newCode != existingCode) {
            // Sostituzione di un codice esistente: mai senza conferma.
            AlertDialog.Builder(this)
                .setTitle("Sostituire il codice?")
                .setMessage(
                    "Un codice di collegamento e' gia' configurato. " +
                        "Sostituirlo interrompe il collegamento finche' il nuovo codice non e' attivo sul relay."
                )
                .setPositiveButton("Sostituisci") { _, _ -> doSave(newCode) }
                .setNegativeButton("Annulla", null)
                .show()
            return
        }
        doSave(newCode)
    }

    private fun doSave(newCode: String) {
        // URL: vuoto = nessuna modifica, mai azzerare.
        val newUrl = urlField.text.toString().trim().trimEnd('/')
        val url = if (newUrl.isEmpty()) Prefs.relayUrl(this) else newUrl
        // Codice: vuoto = nessuna modifica (Prefs.save riceve sempre il valore vigente o il nuovo).
        val code = if (newCode.isEmpty()) Prefs.secret(this) else newCode
        Prefs.save(this, url, code)

        // PIN: vuoto = nessuna modifica; se presente deve essere solo cifre 4-10.
        val pinText = pinField.text.toString().trim()
        if (pinText.isNotEmpty()) {
            if (!pinText.all { it.isDigit() } || pinText.length !in 4..10) {
                Toast.makeText(this, "PIN non salvato: servono solo cifre, da 4 a 10", Toast.LENGTH_LONG).show()
                return
            }
            val chars = pinText.toCharArray()
            try {
                PinStore.setPin(this, chars)
            } finally {
                chars.fill('0')
            }
            pinField.text.clear()
        }
        refreshStates()
        Toast.makeText(this, "Impostazioni salvate", Toast.LENGTH_SHORT).show()
    }

    private fun confirmClearPin() {
        if (!PinStore.hasPin(this)) {
            Toast.makeText(this, "Nessun PIN configurato", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Cancellare il PIN?")
            .setMessage("Il PIN di sblocco verra' rimosso dal telefono in modo definitivo. La sonda di sblocco remoto non potra' piu' usarlo.")
            .setPositiveButton("Cancella") { _, _ ->
                PinStore.clear(this)
                refreshStates()
                Toast.makeText(this, "PIN cancellato", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Annulla", null)
            .show()
    }
}
