import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Verifica host sezione Impostazioni: default dichiarati, validazione
 * range, serializzazione deterministica e round-trip, parse tollerante
 * per-campo, peso vuoto = non impostato (mai zero finto), salvataggio
 * rifiutato che non sovrascrive nulla (via ViewModel + store in memoria).
 *
 * Riallineato al lotto 573: la serializzazione dal lotto 493 include i
 * campi profilo (heightCm/birthYear/sex) e dal 546 la vita (waistCm);
 * l'altezza e' precompilata a 169 cm (lotto 550, valore confermato da
 * Nicola) e un campo profilo svuotato in modo esplicito persiste null.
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
    check(defaults.heightCm == 169 && defaults.birthYear == null && defaults.sex == null && defaults.waistCm == null) {
        "profilo default: altezza precompilata 169 (lotto 550), resto non impostato: $defaults"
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

    // Campi profilo (lotti 493/546): range dichiarati, vuoto = cancellazione valida.
    check(parseHeightCm("169") == (true to 169) && parseHeightCm("") == (true to null) && !parseHeightCm("99").first && !parseHeightCm("x").first) {
        "altezza 100..250, vuoto = null"
    }
    check(parseBirthYear("1987") == (true to 1987) && parseBirthYear("") == (true to null) && !parseBirthYear("1919").first && !parseBirthYear("2022").first) {
        "anno di nascita 1920..2021, vuoto = null"
    }
    check(parseSex("m") == (true to "M") && parseSex("F") == (true to "F") && parseSex("") == (true to null) && !parseSex("X").first) {
        "sesso M/F, vuoto = null"
    }
    check(parseWaistCm("100") == (true to 100) && parseWaistCm("") == (true to null) && !parseWaistCm("39").first && !parseWaistCm("201").first) {
        "vita 40..200, vuoto = null"
    }

    val custom = EvoSettings(stepGoal = 12_000, weeklyWorkoutsGoal = 4, weightGoalKg = 82.5)
    val raw = serializeSettings(custom)
    check(raw == "stepGoal=12000\nweeklyWorkouts=4\nweightGoalKg=82.5\nheightCm=169\nbirthYear=\nsex=\nwaistCm=\nproteinGoalG=170\ncarbsGoalG=275\nfatGoalG=80") {
        "serializzazione deterministica (10 campi, ordine fisso): $raw"
    }
    check(parseSettings(raw) == custom) { "round-trip: ${parseSettings(raw)}" }
    check(parseSettings(serializeSettings(defaults)) == defaults) { "round-trip default (peso assente, altezza 169)" }

    val full = EvoSettings(stepGoal = 12_000, weeklyWorkoutsGoal = 4, weightGoalKg = 82.5,
        heightCm = 169, birthYear = 1987, sex = "M", waistCm = 100)
    check(parseSettings(serializeSettings(full)) == full) { "round-trip profilo completo: ${parseSettings(serializeSettings(full))}" }

    val corrupt = parseSettings("stepGoal=abc\nweeklyWorkouts=5\nunknown=1\nweightGoalKg=999")
    check(corrupt.stepGoal == 10_000 && corrupt.weeklyWorkoutsGoal == 5 && corrupt.weightGoalKg == null) {
        "parse tollerante per-campo: $corrupt"
    }
    val corruptProfile = parseSettings("heightCm=999\nbirthYear=1987\nsex=X\nwaistCm=100")
    check(corruptProfile.heightCm == 169 && corruptProfile.birthYear == 1987 && corruptProfile.sex == null && corruptProfile.waistCm == 100) {
        "parse tollerante profilo: campo corrotto = suo default, gli altri restano: $corruptProfile"
    }
    // Altezza svuotata in modo esplicito (riga presente, valore vuoto) = null persistito, non 169.
    check(parseSettings("heightCm=").heightCm == null) { "altezza svuotata esplicitamente = null (lotto 550)" }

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

    // saveProfile: salva il profilo senza toccare gli obiettivi; rifiuto = nulla scritto.
    val (okProf, profState) = saveProfile(store, "169", "1987", "M", "100")
    check(okProf && profState.settings == EvoSettings(15_000, 5, 80.0, 169, 1987, "M", 100)) {
        "profilo salvato, obiettivi invariati: $profState"
    }
    check(parseSettings(store.raw) == EvoSettings(15_000, 5, 80.0, 169, 1987, "M", 100)) { "profilo persistito: ${store.raw}" }
    val beforeProf = store.raw
    val (okProfBad, _) = saveProfile(store, "169", "1987", "X")
    check(!okProfBad && store.raw == beforeProf) { "profilo non valido rifiutato senza sovrascritture" }
    // saveSettings dopo il profilo: il profilo si conserva (lo gestisce saveProfile).
    val (okGoals2, goals2State) = saveSettings(store, "16000", "6", "")
    check(okGoals2 && goals2State.settings == EvoSettings(16_000, 6, null, 169, 1987, "M", 100)) {
        "obiettivi aggiornati, profilo conservato: $goals2State"
    }

    println("ImpostazioniCheck OK: default 10.000 passi/3 allenamenti/peso non impostato, altezza precompilata 169, validazioni range (passi 1.000-50.000, settimanali 0-7, peso 30-300 con virgola IT, altezza 100-250, anno 1920-2021, sesso M/F, vita 40-200), serializzazione deterministica a 7 campi e round-trip (anche profilo completo), parse tollerante per-campo, altezza svuotata = null, salvataggi obiettivi/profilo rifiutati senza sovrascritture, rilettura persistita")
}
