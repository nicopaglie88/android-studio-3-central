package it.yoghi.remote

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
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
 *   Keystore tramite PinStore, mai mostrato; tasto dedicato per cancellarlo.
 */
class SettingsActivity : Activity() {

    private lateinit var urlField: EditText
    private lateinit var codeField: EditText
    private lateinit var pinField: EditText
    private lateinit var codeStateView: TextView
    private lateinit var pinStateView: TextView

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

        root.addView(Button(this).apply {
            text = "Salva impostazioni"
            setOnClickListener { onSave() }
        })
        root.addView(Button(this).apply {
            text = "Cancella PIN"
            setOnClickListener { confirmClearPin() }
        })
        root.addView(Button(this).apply {
            text = "Indietro"
            setOnClickListener { finish() }
        })
        root.addView(TextView(this).apply {
            text = "Il PIN serve alla sonda di sblocco remoto (unlock_attempt): " +
                "non lascia mai il telefono e non viene mostrato da nessuna parte. " +
                "«Cancella PIN» lo rimuove in modo definitivo."
            textSize = 13f
            setPadding(0, 32, 0, 0)
        })

        val scroll = ScrollView(this)
        scroll.addView(root)
        setContentView(scroll)
        refreshStates()
    }

    private fun refreshStates() {
        codeStateView.text = "Codice attuale: " +
            if (Prefs.secret(this).isNotEmpty()) "configurato •••• (non mostrato)" else "non configurato"
        pinStateView.text = "PIN attuale: " +
            if (PinStore.hasPin(this)) "configurato •••• (non mostrato)" else "non configurato"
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
