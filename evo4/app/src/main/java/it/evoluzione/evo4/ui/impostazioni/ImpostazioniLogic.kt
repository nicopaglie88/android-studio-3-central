package it.evoluzione.evo4.ui.impostazioni

/**
 * Logica pura della sezione «Impostazioni» (SPEC-HOME §2.8, voce Altro).
 * Preferenze LOCALI reali, persistite sul dispositivo (SharedPreferences
 * via ImpostazioniViewModel/SettingsStore): obiettivi personali che
 * l'utente imposta e ritrova. Onesta' dichiarata in UI: sono obiettivi
 * locali — NON modificano il fabbisogno (total_calories_kcal dal backend)
 * ne' alcun dato sul server; servono come riferimento personale.
 * Serializzazione deterministica chiave=valore (una riga per campo):
 * parse tollerante — campo mancante/corrotto = default di quel solo campo,
 * mai un crash e mai un valore inventato diverso dal default dichiarato.
 */
data class EvoSettings(
    val stepGoal: Int = DEFAULT_STEP_GOAL,
    val weeklyWorkoutsGoal: Int = DEFAULT_WEEKLY_WORKOUTS,
    /** Obiettivo peso in kg; null = non impostato (mai uno zero finto). */
    val weightGoalKg: Double? = null,
) {
    companion object {
        const val DEFAULT_STEP_GOAL = 10_000
        const val DEFAULT_WEEKLY_WORKOUTS = 3
        const val MIN_STEP_GOAL = 1_000
        const val MAX_STEP_GOAL = 50_000
        const val MIN_WEEKLY_WORKOUTS = 0
        const val MAX_WEEKLY_WORKOUTS = 7
        const val MIN_WEIGHT_GOAL_KG = 30.0
        const val MAX_WEIGHT_GOAL_KG = 300.0
    }
}

/** Esito parse peso: valido con valore (null = obiettivo cancellato) oppure non valido. */
data class WeightGoalParse(val valid: Boolean, val value: Double?)

/** Passi: solo intero in [MIN,MAX]; testo vuoto/non numerico/fuori range = null (rifiutato). */
fun parseStepGoal(text: String): Int? =
    text.trim().toIntOrNull()?.takeIf { it in EvoSettings.MIN_STEP_GOAL..EvoSettings.MAX_STEP_GOAL }

/** Allenamenti/settimana: intero in [0,7]; altro = null (rifiutato). */
fun parseWeeklyWorkouts(text: String): Int? =
    text.trim().toIntOrNull()?.takeIf { it in EvoSettings.MIN_WEEKLY_WORKOUTS..EvoSettings.MAX_WEEKLY_WORKOUTS }

/**
 * Peso obiettivo: vuoto = valido con null (obiettivo rimosso, dichiarato);
 * numero con virgola o punto in [30,300] = valido; altro = non valido.
 */
fun parseWeightGoal(text: String): WeightGoalParse {
    val t = text.trim()
    if (t.isEmpty()) return WeightGoalParse(valid = true, value = null)
    val v = t.replace(',', '.').toDoubleOrNull()
    return if (v != null && v.isFinite() && v in EvoSettings.MIN_WEIGHT_GOAL_KG..EvoSettings.MAX_WEIGHT_GOAL_KG) {
        WeightGoalParse(valid = true, value = v)
    } else {
        WeightGoalParse(valid = false, value = null)
    }
}

/** Serializzazione deterministica (ordine campi fisso). */
fun serializeSettings(s: EvoSettings): String = buildString {
    append("stepGoal=").append(s.stepGoal).append('\n')
    append("weeklyWorkouts=").append(s.weeklyWorkoutsGoal).append('\n')
    append("weightGoalKg=").append(s.weightGoalKg?.toString().orEmpty())
}

/** Parse tollerante: ogni campo corrotto/mancante ricade sul SUO default. */
fun parseSettings(raw: String?): EvoSettings {
    if (raw.isNullOrBlank()) return EvoSettings()
    var out = EvoSettings()
    for (line in raw.lineSequence()) {
        val idx = line.indexOf('=')
        if (idx <= 0) continue
        val key = line.substring(0, idx).trim()
        val value = line.substring(idx + 1).trim()
        out = when (key) {
            "stepGoal" -> parseStepGoal(value)?.let { out.copy(stepGoal = it) } ?: out
            "weeklyWorkouts" -> parseWeeklyWorkouts(value)?.let { out.copy(weeklyWorkoutsGoal = it) } ?: out
            "weightGoalKg" -> {
                val p = parseWeightGoal(value)
                if (p.valid) out.copy(weightGoalKg = p.value) else out
            }
            else -> out
        }
    }
    return out
}

/** Archivio grezzo delle preferenze (in app: SharedPreferences; host: in memoria). */
interface SettingsStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * Salvataggio validato: se un campo e' rifiutato NON scrive nulla e
 * restituisce lo stato corrente con messaggio; altrimenti persiste la
 * serializzazione e restituisce il nuovo stato.
 * @return (salvato, stato da mostrare)
 */
fun saveSettings(
    store: SettingsStore,
    stepGoalText: String,
    weeklyWorkoutsText: String,
    weightGoalText: String,
): Pair<Boolean, ImpostazioniUiState> {
    val steps = parseStepGoal(stepGoalText)
    val weekly = parseWeeklyWorkouts(weeklyWorkoutsText)
    val weight = parseWeightGoal(weightGoalText)
    val current = parseSettings(store.readRaw())
    if (steps == null || weekly == null || !weight.valid) {
        return false to buildImpostazioni(current, savedMessage = "Valori non validi: non ho salvato nulla")
    }
    val updated = EvoSettings(stepGoal = steps, weeklyWorkoutsGoal = weekly, weightGoalKg = weight.value)
    store.writeRaw(serializeSettings(updated))
    return true to buildImpostazioni(updated, savedMessage = "Obiettivi salvati su questo dispositivo")
}

fun formatIntIt(value: Int): String =
    value.toString().reversed().chunked(3).joinToString(".").reversed()

fun formatKgIt(value: Double): String {
    val rounded = Math.round(value * 10) / 10.0
    return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
    else rounded.toString().replace('.', ',')
}

data class ImpostazioniUiState(
    val settings: EvoSettings,
    val stepGoalText: String,
    val weeklyWorkoutsText: String,
    val weightGoalText: String,
    val summaryText: String,
    val noteText: String,
    val savedMessage: String?,
)

fun buildImpostazioni(settings: EvoSettings, savedMessage: String? = null): ImpostazioniUiState {
    val weightText = settings.weightGoalKg?.let { formatKgIt(it) } ?: "non impostato"
    return ImpostazioniUiState(
        settings = settings,
        stepGoalText = "Obiettivo passi giornalieri: ${formatIntIt(settings.stepGoal)}",
        weeklyWorkoutsText = "Obiettivo allenamenti a settimana: ${settings.weeklyWorkoutsGoal}",
        weightGoalText = "Obiettivo peso: $weightText" + if (settings.weightGoalKg != null) " kg" else "",
        summaryText = "Obiettivi personali salvati su questo dispositivo",
        noteText = "Questi obiettivi sono locali: non modificano il fabbisogno " +
            "calcolato dai tuoi dati reali né alcun dato sul server.",
        savedMessage = savedMessage,
    )
}
