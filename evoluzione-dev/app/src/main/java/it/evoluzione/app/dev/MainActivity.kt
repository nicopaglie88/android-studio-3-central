package it.evoluzione.app.dev

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import it.evoluzione.workout.core.WorkoutLifecycle
import it.evoluzione.workout.core.WorkoutLifecycle.Goal
import it.evoluzione.workout.core.WorkoutLifecycle.Kind

class MainActivity : ComponentActivity() {
    private val base = Color.rgb(15, 17, 15)
    private val panel = Color.rgb(29, 34, 29)
    private val gold = Color.rgb(247, 214, 126)
    private val ink = Color.rgb(244, 246, 241)
    private val dim = Color.rgb(186, 197, 184)
    private val data by lazy { getSharedPreferences("allenamenti_next_dev", MODE_PRIVATE) }
    private var screen = "home"
    private var detailId: String? = null
    private var permissionSessionId: String? = null
    private var energyPermissionId: String? = null
    private var loadingEnergy = false
    private val autoEnergyKey = "weight_energy_after_session_opt_in"
    private val energyAttempts = mutableMapOf<String, Long>()
    private fun autoEnergyEnabled() = data.getBoolean(autoEnergyKey, false)
    private val autoFitbitKey = "fitbit_after_session_opt_in"
    private fun autoFitbitEnabled() = data.getBoolean(autoFitbitKey, false)
    private val pendingFitbitAttempts = mutableMapOf<String, Long>()
    private var loading = false
    private var readingPlan = false
    private val importer by lazy { WorkoutDocumentImporter(applicationContext) }
    private val pdfPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) recognizePlan(uri, true)
    }
    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) recognizePlan(uri, false)
    }

    private fun recognizePlan(uri: android.net.Uri, pdf: Boolean) {
        if (readingPlan || active() != null) return
        readingPlan = true
        render()
        lifecycleScope.launch {
            try {
                val days = importer.planDays(uri, pdf)
                if (!isDestroyed && screen == "plans" && active() == null) confirmDays(days)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                toast("Impossibile leggere la scheda. Prova con una foto nitida o un PDF fino a 10 pagine e 16 MB.")
            } finally {
                readingPlan = false
                if (!isDestroyed && screen == "plans") render()
            }
        }
    }
    private val heart = HealthPermission.getReadPermission(HeartRateRecord::class)
    private val healthRequest = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        val id = permissionSessionId ?: return@registerForActivityResult
        permissionSessionId = null
        if (heart in granted) loadMetrics(id)
        else toast("Nessuna autorizzazione concessa. Lo storico resta disponibile.")
    }
    private val weightPermission = HealthPermission.getReadPermission(WeightRecord::class)
    private val energyRequest = registerForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        val id = energyPermissionId ?: return@registerForActivityResult
        energyPermissionId = null
        if (weightPermission in granted) lifecycleScope.launch {
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            calculateEnergy(id, requestPermission = false)
        } else toast("Permesso peso non concesso. Nessuna stima calcolata.")
    }
    private val textPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) lifecycleScope.launch {
            try {
                val value = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        val chars = CharArray(32_769)
                        val count = it.readBlock(chars)
                        require(count <= 32_768)
                        String(chars, 0, count)
                    } ?: error("Documento non disponibile")
                }
                confirmImport(value)
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { toast("Impossibile leggere il file di testo, oppure supera 32 KB.") }
        }
    }

    private fun java.io.Reader.readBlock(buf: CharArray): Int {
        var offset = 0
        while (offset < buf.size) {
            val n = read(buf, offset, buf.size - offset)
            if (n <= 0) break
            offset += n
        }
        return offset
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen = savedInstanceState?.getString("screen") ?: "home"
        detailId = savedInstanceState?.getString("detail")
        permissionSessionId = savedInstanceState?.getString("health_permission_session")
        energyPermissionId = savedInstanceState?.getString("energy_permission_session")
        render()
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    refreshPendingEnergyFromDetail()
                    refreshPendingFitbit()
                    delay(FitbitRefreshPolicy.INTERVAL_MILLIS)
                }
            }
        }
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen)
        outState.putString("detail", detailId)
        outState.putString("health_permission_session", permissionSessionId)
        outState.putString("energy_permission_session", energyPermissionId)
        super.onSaveInstanceState(outState)
    }
    private fun px(v: Int) = (v * resources.displayMetrics.density + 0.5f).toInt()
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_LONG).show()
    private fun json(key: String) = data.getString(key, null)
    private fun items(key: String): List<JSONObject> = try {
        val a = JSONArray(json(key) ?: "[]")
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    } catch (_: Exception) { emptyList() }
    private fun plans() = items("plans").map { it.getString("day") }
    private fun goalLabel(goal: String) = when (goal) {
        "DIMAGRIMENTO" -> "Dimagrimento"
        "RESISTENZA" -> "Resistenza"
        "MOVIMENTO" -> "Movimento (camminata o corsa)"
        else -> "Non specificato"
    }
    private fun label(row: JSONObject) = if (row.optString("kind") == "CARDIO")
        "Cardio · " + goalLabel(row.optString("goal")) else "Pesi · " +
            row.optString("day").takeUnless { it.isBlank() || it == "null" }.orEmpty().ifEmpty { "Ipertrofia" }
    private fun active(): JSONObject? = json("active")?.let { runCatching { JSONObject(it) }.getOrNull() }
    private fun history() = items("history")
    private fun write(edit: android.content.SharedPreferences.Editor): Boolean {
        if (edit.commit()) return true
        toast("Salvataggio non riuscito. Riprova.")
        return false
    }
    private fun goto(page: String, id: String? = null) { screen = page; detailId = id; render() }
    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { setColor(panel); cornerRadius = px(19).toFloat() }
        setPadding(px(17), px(16), px(17), px(12))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(14) }
    }
    private fun LinearLayout.line(value: String, size: Float = 16f, color: Int = ink, bold: Boolean = false) {
        addView(TextView(this@MainActivity).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, px(10))
        })
    }
    private fun LinearLayout.action(value: String, primary: Boolean = false, enabled: Boolean = true, run: () -> Unit) {
        addView(Button(this@MainActivity).apply {
            text = value; isAllCaps = false; isEnabled = enabled
            if (primary) {
                setTextColor(base); backgroundTintList = android.content.res.ColorStateList.valueOf(gold)
            }
            setOnClickListener { run() }
        }, LinearLayout.LayoutParams(-1, -2))
    }
    private fun render() {
        val root = ScrollView(this).apply { setBackgroundColor(base); isFillViewport = true }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(col)
        root.setOnApplyWindowInsetsListener { _, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            col.setPadding(px(22) + bars.left, px(20) + bars.top, px(22) + bars.right, px(24) + bars.bottom)
            insets
        }
        setContentView(root); root.requestApplyInsets()
        col.line("EVOLUZIONE  ·  5.0.0 DEV", 14f, gold, true)
        when (screen) {
            "history" -> showHistory(col)
            "detail" -> showDetail(col)
            "plans" -> showPlans(col)
            else -> showHome(col)
        }
    }

    private fun showHome(col: LinearLayout) {
        col.line("Allenamenti", 32f, bold = true)
        val current = active()
        val p = card(); col.addView(p)
        val c = card(); col.addView(c)
        p.line("Pesi", 22f, gold, true)
        c.line("Cardio", 22f, gold, true)
        if (current == null) {
            p.line("Obiettivo: ipertrofia", 15f, dim)
            p.action("Inizia Pesi", true) { start(Kind.PESI, null, null) }
            c.action("Inizia Cardio", true) {
                val choices = Goal.entries
                var choice = Goal.DIMAGRIMENTO
                AlertDialog.Builder(this).setTitle("Obiettivo cardio")
                    .setSingleChoiceItems(choices.map { goalLabel(it.name) }.toTypedArray(), 0) { _, i -> choice = choices[i] }
                    .setNegativeButton("Annulla", null).setPositiveButton("Inizia") { _, _ -> start(Kind.CARDIO, null, choice) }.show()
            }
        } else {
            val isCardio = current.optString("kind") == "CARDIO"
            val owner = if (isCardio) c else p
            owner.line(label(current), 16f, gold)
            if (current.has("pendingEnd")) owner.line("Tempo fermato. Conferma la scheda svolta.", 15f, dim)
            else owner.line("In corso dalle " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(current.getLong("start"))))
            owner.action(if (isCardio) "Termina Cardio" else if (current.has("pendingEnd")) "Conferma scheda" else "Termina Pesi", true) { finishWorkout() }
            owner.action("Annulla seduta") {
                val id = current.getString("id")
                AlertDialog.Builder(this).setTitle("Annullare questa seduta?")
                    .setMessage("La seduta non verrà salvata.")
                    .setNegativeButton("Indietro", null)
                    .setPositiveButton("Annulla seduta") { _, _ ->
                        if (active()?.optString("id") == id && write(data.edit().remove("active"))) render()
                    }.show()
            }
        }
        col.action("Le mie schede", enabled = current == null) { goto("plans") }
        col.action("Storico sedute (" + history().size + ")") { goto("history") }
        col.line("Il battito descrive lo sforzo cardiaco, non la qualità dei pesi.", 14f, dim)
    }

    private fun selectWeights() {
        val ps = plans()
        if (ps.isEmpty()) { goto("plans"); return }
        val today = java.time.LocalDate.now().dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ITALIAN)
        val selected = ps.firstOrNull { it.equals(today, true) }
        if (selected != null || ps.size == 1) start(Kind.PESI, selected ?: ps.first(), null)
        else pickWeightDay(ps, "Quale scheda vuoi fare?", ps.first()) { start(Kind.PESI, it, null) }
    }

    private fun pickWeightDay(choices: List<String>, title: String, preferred: String, onPick: (String) -> Unit) {
        if (choices.isEmpty()) return
        var pick = choices.indexOf(preferred).coerceAtLeast(0)
        AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(choices.toTypedArray(), pick) { _, i -> pick = i }
            .setNegativeButton("Annulla", null).setPositiveButton("Conferma") { _, _ -> onPick(choices[pick]) }.show()
    }

    private fun start(kind: Kind, day: String?, goal: Goal?) {
        if (active() != null) return
        val now = System.currentTimeMillis()
        val opened = if (kind == Kind.PESI && day == null) WorkoutLifecycle.startUnplannedWeights(null, now)
            else WorkoutLifecycle.start(null, plans().toSet(), kind, day, goal, now)
        val row = JSONObject().put("id", opened.id().toString()).put("kind", kind.name)
            .put("day", opened.day()).put("goal", opened.goal()?.name).put("start", opened.startMs())
            .put("elapsedStart", android.os.SystemClock.elapsedRealtime())
        if (kind == Kind.PESI) row.put("strengthGoal", "IPERTROFIA")
        if (write(data.edit().putString("active", row.toString()))) goto("home")
    }

    private fun finishWorkout() {
        val current = active() ?: return
        val id = current.getString("id")
        val end = if (current.has("pendingEnd")) current.getLong("pendingEnd") else {
            val elapsed = android.os.SystemClock.elapsedRealtime() - current.getLong("elapsedStart")
            if (elapsed <= 0L) { toast("Durata non verificabile."); return }
            val wallNow = System.currentTimeMillis()
            val expected = current.getLong("start") + elapsed
            if (kotlin.math.abs(wallNow - expected) > 5_000) {
                toast("L’orologio del telefono è cambiato: non posso confermare l’intervallo."); return
            }
            expected
        }
        if (current.optString("kind") == "CARDIO" || !current.has("day") || current.isNull("day")) {
            commitEnd(id, end, null)
            return
        }
        current.put("pendingEnd", end)
        if (!write(data.edit().putString("active", current.toString()))) return
        render()
        val day = current.getString("day")
        AlertDialog.Builder(this).setTitle("Hai fatto la scheda " + day + "?")
            .setPositiveButton("Sì") { _, _ -> commitEnd(id, end, day) }
            .setNegativeButton("Scegli un’altra") { _, _ ->
                pickWeightDay(plans(), "Quale scheda hai fatto?", day) { commitEnd(id, end, it) }
            }.show()
    }

    private fun commitEnd(id: String, end: Long, day: String?) {
        val row = active() ?: return
        if (row.getString("id") != id || end <= row.getLong("start")) return
        if (row.optString("kind") == "PESI" && row.has("day") && !row.isNull("day")) {
            if (day == null || day !in plans() || row.optLong("pendingEnd") != end) return
            row.put("day", day)
        } else if (day != null) return
        row.remove("pendingEnd")
        row.put("end", end)
        val list = listOf(row) + history()
        if (write(data.edit().remove("active").putString("history", JSONArray(list).toString()))) {
            goto("detail", id)
            refreshPendingEnergyFromDetail()
            if (autoFitbitEnabled() && !row.optBoolean("demo")) lifecycleScope.launch { refreshPendingFitbit(id) }
        }
    }

    private fun showPlans(col: LinearLayout) {
        col.line("Le mie schede", 30f, bold = true)
        col.action("Allega foto o screenshot", true, enabled = !readingPlan) { imagePicker.launch(arrayOf("image/*")) }
        col.action("Allega un PDF", enabled = !readingPlan) { pdfPicker.launch(arrayOf("application/pdf")) }
        col.action("Apri file di testo (.txt)", enabled = !readingPlan) { textPicker.launch(arrayOf("text/plain")) }
        col.action("Incolla il testo della scheda", enabled = !readingPlan) {
            val input = EditText(this).apply {
                hint = "Giorno A\nSquat · 3 × 8\n\nGiorno B\nRematore · 3 × 10"
                minLines = 5; gravity = android.view.Gravity.TOP
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                filters = arrayOf(android.text.InputFilter.LengthFilter(32_768))
            }
            AlertDialog.Builder(this).setTitle("Incolla la scheda").setView(input)
                .setNegativeButton("Annulla", null)
                .setPositiveButton("Rivedi") { _, _ -> confirmImport(input.text.toString()) }
                .show()
        }
        col.line(if (readingPlan) "Lettura della scheda…" else "Lettura sul telefono: vengono salvate solo le giornate confermate.", 14f, dim)
        plans().forEach { day -> col.line(day, 19f, gold, true) }
        if (plans().isNotEmpty() && active() == null) {
            col.action("Inizia Pesi da una scheda") { selectWeights() }
        }
        col.action("Torna ad Allenamenti") { goto("home") }
    }

    private fun confirmImport(value: String) = confirmDays(WorkoutPlanDays.parse(value))

    private fun confirmDays(days: List<String>) {
        if (days.isEmpty()) { toast("Non riesco a riconoscere con sicurezza i nomi delle giornate."); return }
        AlertDialog.Builder(this).setTitle("Giornate riconosciute").setMessage(days.joinToString("\n"))
            .setNegativeButton("Annulla", null).setPositiveButton("Salva") { _, _ ->
                if (active() != null) return@setPositiveButton
                val next = days.map { JSONObject().put("day", it) }
                if (write(data.edit().putString("plans", JSONArray(next).toString()))) goto("plans")
            }.show()
    }

    private fun showHistory(col: LinearLayout) {
        col.line("Storico sedute", 30f, bold = true)
        val all = history()
        if (all.isEmpty()) col.line("Non ci sono ancora sedute concluse.", 16f, dim)
        all.forEach { row ->
            col.action(label(row) + " · " + date(row) + " · " + duration(row)) { goto("detail", row.getString("id")) }
        }
        col.action("Torna ad Allenamenti") { goto("home") }
    }

    private fun duration(row: JSONObject): String {
        val seconds = ((row.getLong("end") - row.getLong("start")).coerceAtLeast(0L)) / 1000
        return if (seconds >= 60) (seconds / 60).toString() + " min " + (seconds % 60) + " s" else "$seconds s"
    }
    private fun date(row: JSONObject) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(row.getLong("start")))

    private fun showDetail(col: LinearLayout) {
        val row = history().firstOrNull { it.optString("id") == detailId }
        if (row == null) { col.action("Torna allo storico") { goto("history") }; return }
        val c = card(); col.addView(c)
        c.line(label(row), 24f, bold = true)
        c.line(date(row) + " · " + duration(row), 15f, dim)
        if (row.optString("kind") == "PESI" && row.has("day") && !row.isNull("day")) {
            c.line("Obiettivo: ipertrofia", 15f, dim)
        }
        if (!row.optBoolean("demo")) {
            showEnergy(c, row)
            val m = row.optJSONObject("metrics")
            if (m != null) {
                if (m.has("avg") && m.optString("source") == "fitbit") c.line("Battito medio Fitbit · " + m.getLong("avg") + " bpm", 17f, gold)
                if (m.has("max") && m.optString("source") == "fitbit") c.line("Battito massimo Fitbit · " + m.getLong("max") + " bpm", 17f, gold)
                if (m.optBoolean("conflict")) c.line("Misure Fitbit discordanti: valori non mostrati.", 15f, dim)
                else if (m.optString("source") != "fitbit" || !m.has("avg")) c.line(
                    if (autoFitbitEnabled()) "Misure Fitbit non ancora disponibili. Aggiornamento automatico con l’app aperta."
                    else "Nessuna misura Fitbit verificata nell’intervallo. Riprova dopo la sincronizzazione.", 15f, dim
                )
                else {
                    c.line(m.optInt("count").toString() + " campioni Fitbit nella seduta.", 15f, dim)
                    if (m.has("coveragePct")) c.line("Copertura stimata del battito: " + m.optInt("coveragePct") + "% della seduta.", 15f, dim)
                    if (row.optString("kind") == "PESI") c.line("Il battito descrive la risposta cardiovascolare, non lo stimolo muscolare.", 14f, dim)
                    else c.line("Il battito non misura i grassi consumati.", 14f, dim)
                }
            } else c.line("I dati Health Connect non sono stati letti per questa seduta.", 15f, dim)
            if (row.getLong("end") > row.getLong("start")) {
                c.action(if (loading) "Lettura in corso…" else "Aggiorna da Health Connect", enabled = !loading) { requestOrLoad(row.getString("id")) }
                val automatic = autoFitbitEnabled()
                c.line(if (automatic) "Lettura Fitbit a fine seduta: attiva" else "Lettura Fitbit a fine seduta: disattivata", 14f, dim)
                c.action(if (automatic) "Disattiva lettura automatica" else "Attiva lettura automatica") {
                    if (automatic) {
                        if (write(data.edit().putBoolean(autoFitbitKey, false))) render()
                    } else AlertDialog.Builder(this).setTitle("Leggere Fitbit a fine seduta?")
                        .setMessage("Con il permesso Health Connect, l’app legge il battito tra inizio e fine. Per le sedute recenti senza dati, riprova al rientro e ogni cinque minuti con l’app aperta. I risultati restano sul telefono.")
                        .setNegativeButton("No", null)
                        .setPositiveButton("Attiva") { _, _ ->
                            if (write(data.edit().putBoolean(autoFitbitKey, true))) {
                                render()
                                lifecycleScope.launch { refreshPendingFitbit(row.getString("id")) }
                            }
                        }.show()
                }
            }
        } else c.line("Seduta di esempio: nessuna lettura sanitaria.", 14f, dim)
        col.action("Torna allo storico") { goto("history") }
    }

    private fun showEnergy(c: LinearLayout, row: JSONObject) {
        c.line("Calorie attive stimate", 17f, gold)
        if (row.optString("kind") == "PESI") energyOptIn(c, row.getString("id"))
        val range = row.optJSONObject("active_energy_estimate")
        if (range != null) {
            c.line("${range.getInt("low")}–${range.getInt("high")} kcal · Solo questa seduta")
            c.line("Ultima pesata Zepp verificata: " +
                DateFormat.getDateInstance(DateFormat.SHORT).format(Date(range.getLong("measured_at"))), 14f, dim)
            c.line("Stima basata su durata e attività. Non cambia il bilancio giornaliero.", 14f, dim)
            return
        }
        if (row.getLong("end") - row.getLong("start") < 60_000L) {
            c.line("Stima non disponibile per sedute sotto un minuto.", 14f, dim)
            return
        }
        val id = row.getString("id")
        c.line("Serve una pesata Zepp verificabile e già sincronizzata prima della seduta.", 14f, dim)
        if (row.optString("kind") == "CARDIO") {
            c.action(if (loadingEnergy) "Lettura della pesata…" else "Stima se hai fatto camminata moderata o sostenuta",
                enabled = !loadingEnergy && energyPermissionId == null) {
                AlertDialog.Builder(this).setTitle("Camminata su piano?")
                    .setMessage("Questa stima è solo per una seduta di camminata su piano a passo moderato o sostenuto. Non vale per corsa, bici o attività miste.")
                    .setNegativeButton("No", null)
                    .setPositiveButton("Sì, calcola") { _, _ -> calculateEnergy(id) }.show()
            }
        } else if (row.optString("kind") == "PESI") {
            c.action(if (loadingEnergy) "Lettura della pesata…" else "Stima per questa seduta Pesi",
                enabled = !loadingEnergy && energyPermissionId == null) { calculateEnergy(id) }
        }
    }

    private fun energyOptIn(c: LinearLayout, id: String) {
        val enabled = autoEnergyEnabled()
        c.action(if (enabled) "Disattiva stima automatica Pesi" else "Attiva stima automatica Pesi") {
            if (enabled) {
                if (write(data.edit().putBoolean(autoEnergyKey, false))) {
                    energyAttempts.clear()
                    render()
                }
            } else AlertDialog.Builder(this).setTitle("Calcolare le calorie a fine seduta Pesi?")
                .setMessage("Con il permesso peso, l’app cerca una pesata Zepp verificabile dopo la seduta e con il riepilogo aperto. Non legge in background e non modifica il bilancio giornaliero.")
                .setNegativeButton("No", null)
                .setPositiveButton("Attiva") { _, _ ->
                    if (write(data.edit().putBoolean(autoEnergyKey, true))) {
                        render()
                        calculateEnergy(id)
                    }
                }.show()
        }
    }

    private fun refreshPendingEnergyFromDetail() {
        if (!autoEnergyEnabled() || loadingEnergy || energyPermissionId != null || screen != "detail" ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        val id = detailId ?: return
        val row = history().firstOrNull { it.optString("id") == id } ?: return
        val now = System.currentTimeMillis()
        val monotonic = android.os.SystemClock.elapsedRealtime()
        energyAttempts.keys.retainAll(setOf(id))
        if (WorkoutEnergyAutofillPolicy.eligible(row.optString("kind"), row.optBoolean("demo"),
                row.has("active_energy_estimate"), row.optLong("start"), row.optLong("end"), now,
                monotonic, energyAttempts[id])) {
            energyAttempts[id] = monotonic
            calculateEnergy(id, requestPermission = false, automatic = true)
        }
    }

    private fun calculateEnergy(id: String, requestPermission: Boolean = true, automatic: Boolean = false) {
        if (loadingEnergy || energyPermissionId != null || screen != "detail" || detailId != id) return
        val row = history().firstOrNull { it.optString("id") == id && !it.optBoolean("demo") } ?: return
        if (row.has("active_energy_estimate") || (automatic && (!autoEnergyEnabled() || row.optString("kind") != "PESI"))) return
        val activity = when (row.optString("kind")) {
            "PESI" -> WorkoutEnergyEstimate.Activity.WEIGHTS_GENERAL_TO_VIGOROUS
            "CARDIO" -> WorkoutEnergyEstimate.Activity.LEVEL_MODERATE_TO_BRISK_WALK
            else -> return
        }
        val start = Instant.ofEpochMilli(row.getLong("start"))
        val end = Instant.ofEpochMilli(row.getLong("end"))
        if (end.toEpochMilli() - start.toEpochMilli() !in 60_000L..28_800_000L) return
        loadingEnergy = true
        if (!automatic) render()
        lifecycleScope.launch {
            try {
                if (HealthConnectClient.getSdkStatus(this@MainActivity) != HealthConnectClient.SDK_AVAILABLE) {
                    if (!automatic) toast("Health Connect non disponibile per leggere la pesata.")
                    return@launch
                }
                val client = HealthConnectClient.getOrCreate(this@MainActivity)
                val granted = client.permissionController.getGrantedPermissions()
                if (screen != "detail" || detailId != id || (automatic && !autoEnergyEnabled()) ||
                    !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
                if (weightPermission !in granted) {
                    if (requestPermission) {
                        energyPermissionId = id
                        try { energyRequest.launch(setOf(weightPermission)) }
                        catch (e: Exception) { energyPermissionId = null; throw e }
                    }
                    return@launch
                }
                val weighIns = ZeppScaleWeightReader.weighIns(client, start)
                if (screen != "detail" || detailId != id || (automatic && !autoEnergyEnabled()) ||
                    !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
                val range = WorkoutEnergyEstimate.estimate(activity, start, end, weighIns)
                if (range == null) {
                    if (!automatic) toast("Nessuna pesata Zepp verificabile nei 30 giorni precedenti. Nessuna stima mostrata.")
                    return@launch
                }
                val latest = history()
                val found = latest.firstOrNull { it.optString("id") == id } ?: return@launch
                found.put("active_energy_estimate", JSONObject()
                    .put("low", range.lowerKcal()).put("high", range.upperKcal())
                    .put("measured_at", range.weightMeasuredAt().toEpochMilli()))
                write(data.edit().putString("history", JSONArray(latest).toString()))
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { if (!automatic) toast("Impossibile verificare la pesata Zepp. Nessuna stima calcolata.") }
              finally {
                  loadingEnergy = false
                  if (!isDestroyed && screen == "detail" && detailId == id) render()
              }
        }
    }

    private fun mayReadAutomatically() =
        autoFitbitEnabled() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    private suspend fun refreshPendingFitbit(preferred: String? = null) {
        if (!mayReadAutomatically() || loading || permissionSessionId != null) return
        val now = System.currentTimeMillis()
        val monotonic = android.os.SystemClock.elapsedRealtime()
        val recent = history().map {
            val m = it.optJSONObject("metrics")
            FitbitRefreshPolicy.Session(it.optString("id"), it.optLong("end"), it.optBoolean("demo"),
                m?.optString("source") == "fitbit" && m.has("avg") && !m.optBoolean("conflict"))
        }
        pendingFitbitAttempts.keys.retainAll(recent.filter { FitbitRefreshPolicy.isRecent(it, now) }.map { it.id }.toSet())
        val pending = FitbitRefreshPolicy.pending(recent, preferred, now, monotonic, pendingFitbitAttempts)
        for (id in pending) {
            if (!mayReadAutomatically() || loading || permissionSessionId != null) break
            pendingFitbitAttempts[id] = android.os.SystemClock.elapsedRealtime()
            if (!readMetrics(id, automatic = true)) break
        }
    }

    private fun requestOrLoad(id: String) {
        if (loading || permissionSessionId != null) return
        lifecycleScope.launch {
            try {
                if (HealthConnectClient.getSdkStatus(this@MainActivity) != HealthConnectClient.SDK_AVAILABLE) {
                    toast("Health Connect non disponibile su questo dispositivo.")
                    return@launch
                }
                val allowed = HealthConnectClient.getOrCreate(this@MainActivity).permissionController.getGrantedPermissions()
                if (heart in allowed) readMetrics(id)
                else if (detailId == id && permissionSessionId == null) {
                    permissionSessionId = id
                    try { healthRequest.launch(setOf(heart)) }
                    catch (e: RuntimeException) { permissionSessionId = null; throw e }
                }
            } catch (e: CancellationException) { throw e }
              catch (_: Exception) { toast("Non posso aprire i permessi di Health Connect.") }
        }
    }

    private fun loadMetrics(id: String) { lifecycleScope.launch { readMetrics(id) } }

    private suspend fun readMetrics(id: String, automatic: Boolean = false): Boolean {
        if (loading || (automatic && !mayReadAutomatically())) return false
        val row = history().firstOrNull { it.optString("id") == id && !it.optBoolean("demo") } ?: return false
        val start = row.getLong("start"); val end = row.getLong("end")
        if (end <= start) return false
        loading = true
        if (!automatic) render()
        var changed = false
        try {
            if (HealthConnectClient.getSdkStatus(this@MainActivity) != HealthConnectClient.SDK_AVAILABLE) return false
            val client = HealthConnectClient.getOrCreate(this@MainActivity)
            val allowed = client.permissionController.getGrantedPermissions()
            if (automatic && !mayReadAutomatically()) return false
            if (heart !in allowed) {
                if (!automatic) toast("Permesso battito non concesso.")
                return false
            }
            val result = FitbitWorkoutReader.heartRate(client, Instant.ofEpochMilli(start), Instant.ofEpochMilli(end))
            if (automatic && !mayReadAutomatically()) return false
            val m = JSONObject().put("source", "fitbit").put("count", result.sampleCount())
                .put("conflict", result.conflictingSamples())
                .put("observedMs", result.observedMillis()).put("coveragePct", result.coveragePercent())
            result.meanBpm()?.let { m.put("avg", it) }
            result.maxBpm()?.let { m.put("max", it) }
            val latest = history()
            val found = latest.firstOrNull { it.optString("id") == id } ?: return false
            if (found.optJSONObject("metrics")?.toString() != m.toString()) {
                found.put("metrics", m)
                changed = if (automatic) data.edit().putString("history", JSONArray(latest).toString()).commit()
                else write(data.edit().putString("history", JSONArray(latest).toString()))
            }
            return true
        } catch (e: CancellationException) { throw e }
          catch (_: Exception) {
            if (!automatic) toast("Dati Health Connect non disponibili. Verifica i permessi e riprova.")
            return false
        } finally {
            loading = false
            if (!isDestroyed && (!automatic || changed && screen == "detail" && detailId == id)) render()
        }
    }
}

class HealthPrivacyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "EVOLUZIONE DEV\n\nI permessi sono facoltativi. L’app legge solo il battito Fitbit nella seduta selezionata quando premi Aggiorna da Health Connect, oppure, se hai attivato la lettura automatica e concesso il permesso, a fine seduta, al rientro nell’app e periodicamente mentre è aperta, solo per le sedute recenti senza misure. Non legge in background. Se richiedi una stima delle calorie (o l’hai attivata per Pesi con il riepilogo aperto) e concedi anche il permesso peso, l’app legge la pesata Zepp verificabile più recente entro i 30 giorni prima della seduta. Salva solo il riepilogo stimato e la data della pesata. Il riepilogo resta sul dispositivo. L’app non scrive in Health Connect, non invia dati e non accede alla versione stabile."
            textSize = 18f
            val p = (32 * resources.displayMetrics.density).toInt(); setPadding(p, p, p, p)
        })
    }
}
