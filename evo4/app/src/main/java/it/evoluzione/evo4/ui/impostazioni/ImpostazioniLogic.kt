package it.evoluzione.evo4.ui.impostazioni

import it.evoluzione.evo4.ui.cardio.CardioRefStore
import it.evoluzione.evo4.ui.cardio.MaxHrReference
import it.evoluzione.evo4.ui.cardio.buildCardioUiState
import it.evoluzione.evo4.ui.cardio.estimatedMaxHrFromAge
import it.evoluzione.evo4.ui.cardio.measuredMaxHr
import it.evoluzione.evo4.ui.cardio.serializeMaxHrReference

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
    /**
     * Profilo per il BMR calcolato dall'app (lotto 493, pacchetto
     * 2026-12-24 17:36): altezza in cm, anno di nascita, sesso («M»/«F»).
     * Altezza PRECOMPILATA a 169 cm (lotto 550): valore CONFERMATO da
     * Nicola il 2026-12-25 («come ho dettato ora», supersede i 179 cm
     * della guida di gennaio 2027); resta modificabile e cancellabile
     * in app (campo svuotato in modo esplicito = null persistito).
     * Anno di nascita e sesso restano null finche' Nicola non li
     * inserisce in app: MAI precompilati.
     */
    val heightCm: Int? = PREFILLED_HEIGHT_CM,
    val birthYear: Int? = null,
    val sex: String? = null,
    /**
     * Circonferenza vita in cm (lotto 546, dettatura Nicola 2026-12-25
     * 09:08): campo OPZIONALE del profilo, mai richiesto per il BMR e
     * mai precompilato dai valori noti fuori dall'app.
     */
    val waistCm: Int? = null,
    /**
     * Obiettivi MACRO del Diario (lotto 582, dettatura Nicola
     * 2026-12-25 15:04): proteine/carboidrati/grassi in grammi,
     * modificabili da Nicola in Impostazioni. Default = protocollo
     * adottato (170/275/80 g). L'obiettivo KCAL resta automatico
     * (= dispendio presunto), mai un campo macro.
     */
    val proteinGoalG: Int = DEFAULT_PROTEIN_GOAL_G,
    val carbsGoalG: Int = DEFAULT_CARBS_GOAL_G,
    val fatGoalG: Int = DEFAULT_FAT_GOAL_G,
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
        /** Altezza precompilata di Nicola, confermata il 2026-12-25 (lotto 550). */
        const val PREFILLED_HEIGHT_CM = 169
        const val MIN_HEIGHT_CM = 100
        const val MAX_HEIGHT_CM = 250
        const val MIN_BIRTH_YEAR = 1920
        const val MAX_BIRTH_YEAR = 2021
        const val DEFAULT_PROTEIN_GOAL_G = 170
        const val DEFAULT_CARBS_GOAL_G = 275
        const val DEFAULT_FAT_GOAL_G = 80
        const val MIN_MACRO_GOAL_G = 0
        const val MAX_MACRO_GOAL_G = 1000
        const val MIN_WAIST_CM = 40
        const val MAX_WAIST_CM = 200
    }
}

/** Vita cm: intero in [40,200]; vuoto = valido con null (campo opzionale cancellato). */
fun parseWaistCm(text: String): Pair<Boolean, Int?> {
    val t = text.trim()
    if (t.isEmpty()) return true to null
    val v = t.toIntOrNull()
    return if (v != null && v in EvoSettings.MIN_WAIST_CM..EvoSettings.MAX_WAIST_CM) true to v
    else false to null
}

/** Altezza cm: intero in [100,250]; vuoto = valido con null (campo cancellato). */
fun parseHeightCm(text: String): Pair<Boolean, Int?> {
    val t = text.trim()
    if (t.isEmpty()) return true to null
    val v = t.toIntOrNull()
    return if (v != null && v in EvoSettings.MIN_HEIGHT_CM..EvoSettings.MAX_HEIGHT_CM) true to v
    else false to null
}

/** Anno di nascita: intero in [1920,2021]; vuoto = valido con null. */
fun parseBirthYear(text: String): Pair<Boolean, Int?> {
    val t = text.trim()
    if (t.isEmpty()) return true to null
    val v = t.toIntOrNull()
    return if (v != null && v in EvoSettings.MIN_BIRTH_YEAR..EvoSettings.MAX_BIRTH_YEAR) true to v
    else false to null
}

/** Sesso per la formula BMR: «M» o «F»; vuoto = valido con null. */
fun parseSex(text: String): Pair<Boolean, String?> {
    val t = text.trim().uppercase()
    if (t.isEmpty()) return true to null
    return if (t == "M" || t == "F") true to t else false to null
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

/** Macro in grammi: intero in [0,1000]; altro = null (rifiutato). */
fun parseMacroGoal(text: String): Int? =
    text.trim().toIntOrNull()?.takeIf { it in EvoSettings.MIN_MACRO_GOAL_G..EvoSettings.MAX_MACRO_GOAL_G }

fun serializeSettings(s: EvoSettings): String = buildString {
    append("stepGoal=").append(s.stepGoal).append('\n')
    append("weeklyWorkouts=").append(s.weeklyWorkoutsGoal).append('\n')
    append("weightGoalKg=").append(s.weightGoalKg?.toString().orEmpty()).append('\n')
    append("heightCm=").append(s.heightCm?.toString().orEmpty()).append('\n')
    append("birthYear=").append(s.birthYear?.toString().orEmpty()).append('\n')
    append("sex=").append(s.sex.orEmpty()).append('\n')
    append("waistCm=").append(s.waistCm?.toString().orEmpty()).append('\n')
    append("proteinGoalG=").append(s.proteinGoalG).append('\n')
    append("carbsGoalG=").append(s.carbsGoalG).append('\n')
    append("fatGoalG=").append(s.fatGoalG)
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
            "heightCm" -> {
                val (ok, v) = parseHeightCm(value)
                if (ok) out.copy(heightCm = v) else out
            }
            "birthYear" -> {
                val (ok, v) = parseBirthYear(value)
                if (ok) out.copy(birthYear = v) else out
            }
            "sex" -> {
                val (ok, v) = parseSex(value)
                if (ok) out.copy(sex = v) else out
            }
            "proteinGoalG" -> parseMacroGoal(value)?.let { out.copy(proteinGoalG = it) } ?: out
            "carbsGoalG" -> parseMacroGoal(value)?.let { out.copy(carbsGoalG = it) } ?: out
            "fatGoalG" -> parseMacroGoal(value)?.let { out.copy(fatGoalG = it) } ?: out
            "waistCm" -> {
                val (ok, v) = parseWaistCm(value)
                if (ok) out.copy(waistCm = v) else out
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
    // Il profilo (altezza/anno/sesso) si conserva: lo gestisce saveProfile.
    val updated = current.copy(stepGoal = steps, weeklyWorkoutsGoal = weekly, weightGoalKg = weight.value)
    store.writeRaw(serializeSettings(updated))
    return true to buildImpostazioni(updated, savedMessage = "Obiettivi salvati su questo dispositivo")
}

/**
 * Salvataggio del PROFILO BMR (lotto 493): altezza, anno di nascita,
 * sesso. Campo vuoto = campo cancellato (valido); valore fuori range =
 * salvataggio rifiutato, nulla scritto. Gli obiettivi restano invariati.
 */
fun saveProfile(
    store: SettingsStore,
    heightText: String,
    birthYearText: String,
    sexText: String,
    /** Vita opzionale (lotto 546): null = campo non toccato, si conserva il valore salvato. */
    waistText: String? = null,
): Pair<Boolean, ImpostazioniUiState> {
    val (hOk, h) = parseHeightCm(heightText)
    val (yOk, y) = parseBirthYear(birthYearText)
    val (sOk, s) = parseSex(sexText)
    val current = parseSettings(store.readRaw())
    val (wOk, wParsed) = if (waistText == null) true to current.waistCm else parseWaistCm(waistText)
    if (!hOk || !yOk || !sOk || !wOk) {
        return false to buildImpostazioni(current, savedMessage = "Profilo non valido: non ho salvato nulla")
    }
    val updated = current.copy(heightCm = h, birthYear = y, sex = s, waistCm = wParsed)
    store.writeRaw(serializeSettings(updated))
    return true to buildImpostazioni(updated, savedMessage = "Profilo salvato su questo dispositivo")
}

/**
 * Bozza LOCALE dei campi testo di Impostazioni (lotto 554, guasto provato
 * sul campo il 2026-12-25 12:27-12:35 sulla build 852): il testo digitato
 * in un campo SPARIVA quando il focus passava a un altro campo, perche'
 * i campi rileggevano il valore SALVATO a ogni ripubblicazione dello
 * stato. Regola: la bozza nasce UNA volta dai valori salvati, vive in
 * locale mentre Nicola scrive, e viene applicata SOLO a «Salva»;
 * una ripubblicazione dello stato salvato non la sovrascrive MAI.
 */
data class ImpostazioniFieldDrafts(
    val stepGoal: String,
    val weeklyWorkouts: String,
    val weightGoal: String,
    val height: String,
    val birthYear: String,
    val sex: String,
    val waist: String,
    /** Obiettivi macro Diario (lotto 583): modificabili da Nicola. */
    val proteinGoal: String = "",
    val carbsGoal: String = "",
    val fatGoal: String = "",
)

/** Bozza iniziale dai soli valori salvati (stessa formattazione della schermata). */
fun draftsFromSettings(s: EvoSettings): ImpostazioniFieldDrafts = ImpostazioniFieldDrafts(
    stepGoal = s.stepGoal.toString(),
    weeklyWorkouts = s.weeklyWorkoutsGoal.toString(),
    weightGoal = s.weightGoalKg?.let { formatKgIt(it) } ?: "",
    height = s.heightCm?.toString() ?: "",
    birthYear = s.birthYear?.toString() ?: "",
    sex = s.sex ?: "",
    waist = s.waistCm?.toString() ?: "",
    proteinGoal = s.proteinGoalG.toString(),
    carbsGoal = s.carbsGoalG.toString(),
    fatGoal = s.fatGoalG.toString(),
)

/**
 * Stato salvato ripubblicato mentre l'utente scrive (cambio di focus,
 * ricomposizione, ricarica): la bozza in corso VINCE sempre, invariata.
 * Solo un salvataggio esplicito applica la bozza allo store.
 */
fun draftsAfterSavedState(draft: ImpostazioniFieldDrafts, saved: EvoSettings): ImpostazioniFieldDrafts = draft

/** Salva gli obiettivi DALLA BOZZA (un solo gesto «Salva obiettivi»). */
fun saveGoalsFromDrafts(store: SettingsStore, draft: ImpostazioniFieldDrafts): Pair<Boolean, ImpostazioniUiState> =
    saveSettings(store, draft.stepGoal, draft.weeklyWorkouts, draft.weightGoal)

/**
 * Salvataggio OBIETTIVI MACRO del Diario (lotto 583, decisione di Nicola
 * 2026-12-25 15:04): proteine/carboidrati/grassi in grammi, modificabili;
 * l'obiettivo kcal resta automatico (= dispendio presunto). Un valore
 * fuori range rifiuta l'intero salvataggio, nulla scritto.
 */
fun saveMacroGoals(
    store: SettingsStore,
    proteinText: String,
    carbsText: String,
    fatText: String,
): Pair<Boolean, ImpostazioniUiState> {
    val p = parseMacroGoal(proteinText)
    val c = parseMacroGoal(carbsText)
    val f = parseMacroGoal(fatText)
    val current = parseSettings(store.readRaw())
    if (p == null || c == null || f == null) {
        return false to buildImpostazioni(current, savedMessage = "Obiettivi macro non validi: non ho salvato nulla")
    }
    val updated = current.copy(proteinGoalG = p, carbsGoalG = c, fatGoalG = f)
    store.writeRaw(serializeSettings(updated))
    return true to buildImpostazioni(updated, savedMessage = "Obiettivi macro salvati su questo dispositivo")
}

/** Salva gli obiettivi macro DALLA BOZZA. */
fun saveMacroGoalsFromDrafts(store: SettingsStore, draft: ImpostazioniFieldDrafts): Pair<Boolean, ImpostazioniUiState> =
    saveMacroGoals(store, draft.proteinGoal, draft.carbsGoal, draft.fatGoal)

/** Salva il profilo DALLA BOZZA (un solo gesto «Salva profilo» per tutti i campi). */
fun saveProfileFromDrafts(store: SettingsStore, draft: ImpostazioniFieldDrafts): Pair<Boolean, ImpostazioniUiState> =
    saveProfile(store, draft.height, draft.birthYear, draft.sex, draft.waist)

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
    /** Riga profilo BMR (lotto 493): altezza/anno/sesso o «non impostato». */
    val profileText: String = "",
    /** Riga obiettivi macro Diario (lotto 583). */
    val macroGoalsText: String = "",
    /** Testo del riferimento FCmax (lotto 929: campo spostato qui da Cardio). */
    val fcMaxText: String = "",
)

/**
 * Eta' dagli anni (lotto 571, audit A12): anno corrente − anno di
 * nascita; null se fuori da un intervallo plausibile (10–100) — mai
 * un'eta' inventata. E' l'eta' «a fine anno corrente»: il compleanno
 * esatto non e' noto all'app (solo l'anno di nascita e' salvato).
 */
fun profileAgeYears(birthYear: Int?, currentYear: Int): Int? {
    val age = birthYear?.let { currentYear - it } ?: return null
    return age.takeIf { it in 10..100 }
}

/**
 * Rapporto vita/altezza (lotto 571, audit A12: il campo Vita era
 * salvato ma non usato da nessun calcolo): vita/altezza con due
 * decimali in formato italiano; null se manca uno dei due valori o
 * se fuori intervallo plausibile (0,30–1,20).
 */
fun waistHeightRatioText(waistCm: Int?, heightCm: Int?): String? {
    if (waistCm == null || heightCm == null || heightCm <= 0) return null
    val ratio = waistCm.toDouble() / heightCm.toDouble()
    if (ratio !in 0.30..1.20) return null
    return String.format(java.util.Locale.ITALY, "%.2f", ratio)
}

fun buildImpostazioni(
    settings: EvoSettings,
    savedMessage: String? = null,
    currentYear: Int = java.time.LocalDate.now().year,
): ImpostazioniUiState {
    val weightText = settings.weightGoalKg?.let { formatKgIt(it) } ?: "non impostato"
    val age = profileAgeYears(settings.birthYear, currentYear)
    val profileParts = listOfNotNull(
        settings.heightCm?.let { "altezza $it cm" },
        settings.birthYear?.let { y -> "nato nel $y" + (age?.let { " · $it anni" } ?: "") },
        settings.sex?.let { if (it == "M") "uomo" else "donna" },
        settings.waistCm?.let { "vita $it cm" },
        waistHeightRatioText(settings.waistCm, settings.heightCm)?.let { "vita/altezza $it" },
    )
    return ImpostazioniUiState(
        settings = settings,
        stepGoalText = "Obiettivo passi giornalieri: ${formatIntIt(settings.stepGoal)}",
        weeklyWorkoutsText = "Obiettivo allenamenti a settimana: ${settings.weeklyWorkoutsGoal}",
        weightGoalText = "Obiettivo peso: $weightText" + if (settings.weightGoalKg != null) " kg" else "",
        summaryText = "Obiettivi personali salvati su questo dispositivo",
        noteText = "Obiettivi locali: non cambiano i dati sul server.",
        savedMessage = savedMessage,
        profileText = if (profileParts.isEmpty()) "Profilo BMR: non impostato (altezza, anno di nascita, sesso)"
            else "Profilo BMR: " + profileParts.joinToString(" · "),
        macroGoalsText = "Obiettivi macro Diario: proteine ${settings.proteinGoalG} g · carboidrati ${settings.carbsGoalG} g · grassi ${settings.fatGoalG} g (kcal: automatico)",
    )
}

/**
 * Riferimento FCmax in Impostazioni (lotto 929, sezione B — precondizione
 * alle rimozioni: campo+store spostati qui dalla schermata Cardio PRIMA
 * che quella venga rimossa). Lo store e' lo stesso di sempre (prefs
 * evo4_cardio, chiave maxhr, serializzazione di CardioLogic): nessuna
 * migrazione, il valore gia' salvato resta valido; CardioLogic resta la
 * sede dei tipi e delle formule (Tanaka dichiarata stima).
 */
fun fcMaxSettingsText(ref: MaxHrReference?): String = buildCardioUiState(emptyList(), ref).maxHrText

/** FCmax misurata dichiarata: fuori 120-230 = rifiuto dichiarato, store invariato. */
fun saveMeasuredFcMax(refStore: CardioRefStore, bpm: Int): String {
    val ref = measuredMaxHr(bpm)
        ?: return "FCmax misurata fuori intervallo (120-230 bpm): riferimento non salvato"
    refStore.writeRefRaw(serializeMaxHrReference(ref))
    return "FCmax misurata ${ref.bpm} bpm salvata su questo dispositivo"
}

/** FCmax stimata da Tanaka: la stima e' dichiarata come tale, mai spacciata per misura. */
fun saveEstimatedFcMax(refStore: CardioRefStore, ageYears: Int): String {
    val ref = estimatedMaxHrFromAge(ageYears)
        ?: return "Eta' fuori intervallo (10-100): FCmax stimata non salvata"
    refStore.writeRefRaw(serializeMaxHrReference(ref))
    return "FCmax stimata dall'eta' (Tanaka, $ageYears anni): ${ref.bpm} bpm, salvata come stima dichiarata"
}

/** Rimozione del riferimento: da qui nessuna zona viene calcolata. */
fun clearFcMax(refStore: CardioRefStore): String {
    refStore.writeRefRaw(serializeMaxHrReference(null))
    return "Riferimento FCmax rimosso: nessuna zona calcolata finche' non lo dichiari di nuovo"
}
