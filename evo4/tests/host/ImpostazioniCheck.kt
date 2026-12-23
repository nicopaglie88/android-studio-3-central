import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Verifica host sezione Impostazioni: default dichiarati, validazione
 * range, serializzazione deterministica e round-trip, parse tollerante
 * per-campo, peso vuoto = non impostato (mai zero finto), salvataggio
 * rifiutato che non sovrascrive nulla (via ViewModel + store in memoria).
 */
class MemStore(var raw: String? = null) : SettingsStore {
    override fun readRaw(): String? = raw
    override fun writeRaw(raw: String) { this.raw = raw }
}

fun main() {
    val defaults = EvoSettings()
    check(defaults.stepGoal == 10_000 && defaults.weeklyWorkoutsGoal == 3 && defaults.weightGoalKg == null) {
        "default dichiarati: $defaults"
    }
    check(parseSettings(null) == defaults && parseSettings("") == defaults) { "vuoto = default" }

    check(parseStepGoal("12000") == 12_000 && parseStepGoal(" 8000 ") == 8_000) { "passi validi" }
    check(parseStepGoal("999") == null && parseStepGoal("50001") == null && parseStepGoal("abc") == null && parseStepGoal("") == null) {
        "passi fuori range/non numerici rifiutati"
    }
    check(parseWeeklyWorkouts("0") == 0 && parseWeeklyWorkouts("7") == 7 && parseWeeklyWorkouts("8") == null && parseWeeklyWorkouts("-1") == null) {
        "settimanali 0..7"
    }
    val wEmpty = parseWeightGoal("")
    check(wEmpty.valid && wEmpty.value == null) { "peso vuoto = rimozione valida" }
    val wComma = parseWeightGoal("82,5")
    check(wComma.valid && wComma.value == 82.5) { "peso virgola IT: $wComma" }
    check(!parseWeightGoal("20").valid && !parseWeightGoal("301").valid && !parseWeightGoal("x").valid) {
        "peso fuori range/non numerico rifiutato"
    }

    val custom = EvoSettings(stepGoal = 12_000, weeklyWorkoutsGoal = 4, weightGoalKg = 82.5)
    val raw = serializeSettings(custom)
    check(raw == "stepGoal=12000\nweeklyWorkouts=4\nweightGoalKg=82.5") { "serializzazione deterministica: $raw" }
    check(parseSettings(raw) == custom) { "round-trip: ${parseSettings(raw)}" }
    check(parseSettings(serializeSettings(defaults)) == defaults) { "round-trip default (peso assente)" }

    val corrupt = parseSettings("stepGoal=abc\nweeklyWorkouts=5\nunknown=1\nweightGoalKg=999")
    check(corrupt.stepGoal == 10_000 && corrupt.weeklyWorkoutsGoal == 5 && corrupt.weightGoalKg == null) {
        "parse tollerante per-campo: $corrupt"
    }

    val state = buildImpostazioni(custom)
    check(state.stepGoalText.contains("12.000") && state.weeklyWorkoutsText.contains("4") && state.weightGoalText.contains("82,5 kg")) {
        "testi IT: $state"
    }
    check(buildImpostazioni(defaults).weightGoalText.contains("non impostato")) { "peso assente onesto" }
    check(state.noteText.contains("non cambiano i dati sul server")) { "nota onesta locale: ${state.noteText}" }

    // saveSettings + store in memoria: salvataggio valido persiste, rifiutato non tocca nulla.
    val store = MemStore()
    check(parseSettings(store.readRaw()) == defaults) { "store vuoto = default" }
    val (okSave, savedState) = saveSettings(store, "15000", "5", "80,0")
    check(okSave && savedState.settings == EvoSettings(15_000, 5, 80.0)) { "salvataggio valido: $savedState" }
    check(parseSettings(store.raw) == EvoSettings(15_000, 5, 80.0)) { "persistito: ${store.raw}" }
    val before = store.raw
    val (okBad, badState) = saveSettings(store, "10", "5", "80")
    check(!okBad) { "passi sotto minimo rifiutato" }
    check(store.raw == before) { "rifiutato non sovrascrive: ${store.raw}" }
    check(badState.savedMessage?.contains("non ho salvato") == true && badState.settings == EvoSettings(15_000, 5, 80.0)) {
        "stato rifiuto conserva i valori salvati: $badState"
    }
    check(parseSettings(store.readRaw()) == EvoSettings(15_000, 5, 80.0)) { "rilettura persistita" }

    println("ImpostazioniCheck OK: default 10.000 passi/3 allenamenti/peso non impostato, validazioni range (passi 1.000-50.000, settimanali 0-7, peso 30-300 con virgola IT), serializzazione deterministica e round-trip, parse tollerante per-campo, salvataggio rifiutato senza sovrascritture, rilettura persistita")
}
