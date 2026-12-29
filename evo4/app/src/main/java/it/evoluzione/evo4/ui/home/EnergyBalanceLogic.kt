package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DaySnapshot
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * Bilancio energetico della Home (lotto 493, pacchetto Allenamento+Home
 * dettato da Nicola il 2026-12-24 17:36, punto C):
 * - il metabolismo basale (BMR) e' CALCOLATO DALL'APP con la formula di
 *   Mifflin-St Jeor da peso reale (ultima pesata), altezza, eta' e sesso
 *   del profilo — NON il BMR di Zepp e NON quello di Google Health;
 * - se un ingrediente manca (peso, altezza, anno di nascita, sesso) il
 *   calcolo NON viene inventato: ritorna null e la Home mostra «N/D»;
 * - DISPENDIO FINO A ORA = quota di BMR maturata da mezzanotte all'ora
 *   attuale (pro-rata sui minuti del giorno) + calorie attive reali di
 *   oggi (codice active_calories_kcal);
 * - DISPENDIO PRESUNTO FINE GIORNATA = BMR intero (24 ore) + calorie
 *   attive accumulate finora;
 * - senza calorie attive reali il dispendio non e' dichiarato (null):
 *   mai attive inventate a zero spacciate per dato.
 * L'eta' e' approssimata per anno (anno di riferimento - anno di
 * nascita): e' la precisione che il profilo dichiara.
 * Logica pura, verificabile su host.
 */
data class EnergyBalance(
    val bmrKcal: Double,
    val activeKcal: Double,
    /** BMR pro-rata da mezzanotte + attive. */
    val soFarKcal: Double,
    /** BMR intero 24 ore + attive accumulate. */
    val projectedKcal: Double,
    /**
     * Controllo incrociato Katch-McArdle (lotto 546, dettatura Nicola
     * 2026-12-25 09:08): BMR dalla massa magra BIA reale, se esiste;
     * null senza una percentuale di grasso reale. E' un RISCONTRO,
     * non sostituisce Mifflin-St Jeor come BMR del motore.
     */
    val katchBmrKcal: Double? = null,
    /** Katch − Mifflin (kcal); null senza riscontro Katch. */
    val katchDeltaKcal: Double? = null,
    /**
     * Lotto 622 (residuo NOV-848, verifica remota 2026-12-26 13:47):
     * true se le kcal attive NON sono un dato reale ma sono state
     * RICAVATE dalle kcal totali del giorno (totali − BMR pro-rata).
     * Il ripiego va dichiarato in vista, mai spacciato per attive reali.
     */
    val activeFromTotalFallback: Boolean = false,
    /**
     * Lotto 692 (E43): kcal delle sessioni incluse nelle attive
     * (metricsSummary Google via codice exercise_calories_kcal);
     * 0 quando la fonte sessioni non c'e'. Dichiarate, mai nascoste
     * dentro activeKcal senza traccia.
     */
    val exerciseKcal: Double = 0.0,
)

/**
 * Katch-McArdle: BMR = 370 + 21,6 × massa magra (kg), massa magra =
 * peso × (1 − grasso%/100). Null se peso o grasso mancano o sono
 * fuori da range plausibili (grasso 3–60 %): mai un riscontro inventato.
 */
fun katchMcArdleBmr(weightKg: Double?, fatPercent: Double?): Double? {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0) return null
    if (fatPercent == null || !fatPercent.isFinite() || fatPercent !in 3.0..60.0) return null
    val leanKg = weightKg * (1.0 - fatPercent / 100.0)
    return 370.0 + 21.6 * leanKg
}

/** Mifflin-St Jeor: uomo 10p + 6,25a - 5e + 5; donna ... - 161. */
fun mifflinStJeorBmr(weightKg: Double?, heightCm: Int?, ageYears: Int?, sex: String?): Double? {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0) return null
    if (heightCm == null || heightCm !in 100..250) return null
    if (ageYears == null || ageYears !in 5..100) return null
    val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears
    return when (sex) {
        "M" -> base + 5.0
        "F" -> base - 161.0
        else -> null
    }
}

/** Eta' per anno: anno della data di riferimento - anno di nascita. */
fun ageYearsAt(birthYear: Int?, referenceIso: String): Int? {
    if (birthYear == null) return null
    val year = runCatching { LocalDate.parse(referenceIso).year }.getOrNull() ?: return null
    return (year - birthYear).takeIf { it in 5..100 }
}

/**
 * Bilancio completo; null se il BMR non e' calcolabile o se mancano le
 * calorie attive reali. [nowMinutesOfDay] = minuti da mezzanotte
 * (0..1439); fuori range viene riportato nel range.
 */
fun computeEnergyBalance(
    weightKg: Double?,
    heightCm: Int?,
    birthYear: Int?,
    sex: String?,
    referenceIso: String,
    nowMinutesOfDay: Int,
    activeKcal: Double?,
    /** Grasso % BIA reale per il riscontro Katch (lotto 546); null = nessun riscontro. */
    fatPercent: Double? = null,
): EnergyBalance? {
    val bmr = mifflinStJeorBmr(weightKg, heightCm, ageYearsAt(birthYear, referenceIso), sex) ?: return null
    if (activeKcal == null || !activeKcal.isFinite() || activeKcal < 0) return null
    val minutes = nowMinutesOfDay.coerceIn(0, 1440)
    val proRata = bmr * minutes / 1440.0
    val katch = katchMcArdleBmr(weightKg, fatPercent)
    return EnergyBalance(
        bmrKcal = bmr,
        activeKcal = activeKcal,
        soFarKcal = proRata + activeKcal,
        projectedKcal = bmr + activeKcal,
        katchBmrKcal = katch,
        katchDeltaKcal = katch?.let { it - bmr },
    )
}

/** BMR arrotondato per la vista (kcal intere). */
fun EnergyBalance.bmrRounded(): Long = bmrKcal.roundToLong()

/**
 * Lotto 692 (E43, fuga classe dati del 2026-12-27): kcal attive
 * EFFICACI = aggregato Health Connect + kcal delle sessioni. Le due
 * fonti sono DISGIUNTE per costruzione, provato dall'audit numeri sui
 * dati reali: l'aggregato HC ActiveCaloriesBurnedRecord NON contiene
 * le kcal delle sessioni Fitbit (oggi ≈247 contro 1.226 di sessioni),
 * e le sessioni portano le loro kcal in metricsSummary.caloriesKcal
 * (codice server exercise_calories_kcal). Sommarle non e' un doppio
 * conteggio; NON sommarle perdeva ~1.226 kcal al giorno.
 * Null se entrambe le fonti mancano o un valore e' invalido:
 * mai attive inventate.
 */
fun effectiveActiveKcal(activeKcal: Double?, exerciseKcal: Double?): Double? {
    if (activeKcal != null && (!activeKcal.isFinite() || activeKcal < 0)) return null
    if (exerciseKcal != null && (!exerciseKcal.isFinite() || exerciseKcal < 0)) return null
    if (activeKcal == null && exerciseKcal == null) return null
    return (activeKcal ?: 0.0) + (exerciseKcal ?: 0.0)
}

/**
 * Lotto 692 (E43+E45) — motore completo con le kcal sessioni:
 * - attive HC presenti: percorso primario sulle attive efficaci
 *   (HC + sessioni), flag ripiego false;
 * - HC assente, sessioni presenti e totale presente COERENTE
 *   (totale >= BMR pro-rata + sessioni, guardia E45): ripiego
 *   dichiarato dalle totali — le derivate contengono gia' le sessioni
 *   implicitamente, che NON si risommano;
 * - HC assente, sessioni presenti, totale assente o incoerente:
 *   percorso primario sulle sole sessioni (fonte reale);
 * - nessuna fonte: percorso storico 622 (riplego da totali coerenti
 *   con la sola pro-rata) o null onesto.
 */
fun computeEnergyBalanceWithExercise(
    weightKg: Double?,
    heightCm: Int?,
    birthYear: Int?,
    sex: String?,
    referenceIso: String,
    nowMinutesOfDay: Int,
    activeKcal: Double?,
    exerciseKcal: Double?,
    totalKcal: Double?,
    fatPercent: Double? = null,
): EnergyBalance? {
    val ex = exerciseKcal?.takeIf { it.isFinite() && it >= 0 }
    if (activeKcal != null) {
        val eff = effectiveActiveKcal(activeKcal, ex) ?: return null
        val bal = computeEnergyBalance(weightKg, heightCm, birthYear, sex, referenceIso,
            nowMinutesOfDay, eff, fatPercent) ?: return null
        return bal.copy(exerciseKcal = ex ?: 0.0)
    }
    if (ex != null && totalKcal != null) {
        val bmr = mifflinStJeorBmr(weightKg, heightCm, ageYearsAt(birthYear, referenceIso), sex)
        if (bmr != null) {
            val minutes = nowMinutesOfDay.coerceIn(0, 1440)
            val coherent = totalKcal.isFinite() && totalKcal >= bmr * minutes / 1440.0 + ex
            if (coherent) {
                val fb = computeEnergyBalanceWithTotalFallback(weightKg, heightCm, birthYear,
                    sex, referenceIso, nowMinutesOfDay, null, totalKcal, fatPercent)
                if (fb != null) return fb.copy(exerciseKcal = ex)
            }
        }
        val bal = computeEnergyBalance(weightKg, heightCm, birthYear, sex, referenceIso,
            nowMinutesOfDay, ex, fatPercent) ?: return null
        return bal.copy(exerciseKcal = ex)
    }
    if (ex != null) {
        val bal = computeEnergyBalance(weightKg, heightCm, birthYear, sex, referenceIso,
            nowMinutesOfDay, ex, fatPercent) ?: return null
        return bal.copy(exerciseKcal = ex)
    }
    return computeEnergyBalanceWithTotalFallback(weightKg, heightCm, birthYear, sex,
        referenceIso, nowMinutesOfDay, null, totalKcal, fatPercent)
}

/**
 * Lotto 622 — kcal attive RICAVATE dalle kcal totali cumulative del
 * giorno: totali − quota BMR maturata da mezzanotte a ora. Null se le
 * totali mancano/non sono valide o se sono sotto la quota BMR (dato in
 * ritardo o incoerente: ripiego non dichiarato, mai attive negative).
 * Contesto provato sul campo (2026-12-26): l'elaboratore server non ha
 * un tipo «solo attive» e Health Connect sul telefono di Nicola espone
 * le totali ma non le attive aggregate del giorno — senza ripiego il
 * motore restava N/D pur con permesso concesso e totali presenti.
 */
fun derivedActiveKcalFromTotal(bmrKcal: Double, nowMinutesOfDay: Int, totalKcal: Double?): Double? {
    if (!bmrKcal.isFinite() || bmrKcal <= 0) return null
    if (totalKcal == null || !totalKcal.isFinite() || totalKcal < 0) return null
    val minutes = nowMinutesOfDay.coerceIn(0, 1440)
    val derived = totalKcal - bmrKcal * minutes / 1440.0
    return derived.takeIf { it >= 0 }
}

/**
 * Lotto 622 — bilancio con ripiego dichiarato: se le kcal attive reali
 * ci sono, percorso primario invariato (flag false); se mancano ma le
 * kcal totali del giorno ci sono, attive ricavate dalle totali e flag
 * [EnergyBalance.activeFromTotalFallback] = true, cosi' la vista puo'
 * dichiararlo. Con il ripiego: dispendio fino a ora = totali esatte;
 * presunto fine giornata = BMR 24h + attive ricavate. Null se mancano
 * entrambe o se il ripiego non e' coerente (vedi derivedActiveKcalFromTotal).
 */
fun computeEnergyBalanceWithTotalFallback(
    weightKg: Double?,
    heightCm: Int?,
    birthYear: Int?,
    sex: String?,
    referenceIso: String,
    nowMinutesOfDay: Int,
    activeKcal: Double?,
    totalKcal: Double?,
    fatPercent: Double? = null,
): EnergyBalance? {
    computeEnergyBalance(weightKg, heightCm, birthYear, sex, referenceIso,
        nowMinutesOfDay, activeKcal, fatPercent)?.let { return it }
    if (activeKcal != null) return null // attive presenti ma bilancio null: profilo incompleto, niente ripiego
    val bmr = mifflinStJeorBmr(weightKg, heightCm, ageYearsAt(birthYear, referenceIso), sex) ?: return null
    val derived = derivedActiveKcalFromTotal(bmr, nowMinutesOfDay, totalKcal) ?: return null
    val bal = computeEnergyBalance(weightKg, heightCm, birthYear, sex, referenceIso,
        nowMinutesOfDay, derived, fatPercent) ?: return null
    return bal.copy(activeFromTotalFallback = true)
}

/**
 * Lotto 957 (D1, dossier unico) — FORNITORE UNICO DELLE PRESUNTE.
 * Prima di questo lotto gli ingredienti del motore (peso = ultima
 * pesata <= data, profilo, minuti del giorno, kcal attive HC, kcal
 * sessioni, kcal totali di ripiego, grasso BIA) erano assemblati in
 * 8 punti sparsi in 5 file (HomeAssembler x4, HomeDashboardLogic,
 * MorningAnalysisLogic, DetailLogic, DiarioViewModel): radice
 * strutturale delle divergenze temporali tra viste (collegato A6).
 * Ora l'assemblaggio vive SOLO qui: ogni consumatore chiede
 * «presunte del giorno X, ora Y» a uno dei due ingressi e riceve
 * l'[EnergyBalance] del motore (o null onesto). NESSUN cambio di
 * formula o di valori: il fornitore delega a
 * [computeEnergyBalanceWithExercise], di cui e' l'unico chiamante
 * diretto in produzione.
 *
 * Ingresso da istantanea di giornata: peso = ultima pesata <= data
 * dello snapshot in [weightHistory] (crescente per data, come la
 * costruiscono tutti i chiamanti); ingredienti kcal dai codici
 * dello snapshot; data di riferimento = data dello snapshot.
 * Snapshot null = null (nessun giorno, nessun presunto inventato).
 */
/**
 * Lotto 959 — profilo per il calcolo delle presunte (altezza, anno di
 * nascita, sesso, grasso % BIA opzionale): oggetto unico invece di
 * quattro parametri sciolti, cosi' la firma del fornitore resta sotto
 * la soglia detekt LongParameterList senza voci di baseline nuove.
 * Valori invariati: sono gli stessi che i chiamanti passavano sciolti.
 */
data class ProfiloPresunte(
    val heightCm: Int?,
    val birthYear: Int?,
    val sex: String?,
    val fatPercent: Double? = null,
)

fun presunteDelGiorno(
    snapshot: DaySnapshot?,
    weightHistory: List<Pair<String, Double>>,
    profilo: ProfiloPresunte,
    nowMinutesOfDay: Int,
): EnergyBalance? {
    val snap = snapshot ?: return null
    return presunteDaIngredienti(
        weightKg = weightHistory.lastOrNull { it.first <= snap.recordDate }?.second,
        heightCm = profilo.heightCm, birthYear = profilo.birthYear, sex = profilo.sex,
        referenceIso = snap.recordDate,
        nowMinutesOfDay = nowMinutesOfDay,
        activeKcal = snap.value("active_calories_kcal"),
        exerciseKcal = snap.value("exercise_calories_kcal"),
        totalKcal = snap.value("total_calories_kcal"),
        fatPercent = profilo.fatPercent,
    )
}

/**
 * Lotto 957 (D1) — ingresso del fornitore per i consumatori che
 * estraggono gli ingredienti da viste non-DaySnapshot (Dashboard:
 * LatestValue per-codice del giorno in vista, con peso ultimo <=
 * giorno e grasso BIA ultimo valido). Stesso motore, stessi valori:
 * e' l'UNICO punto di produzione che chiama
 * [computeEnergyBalanceWithExercise].
 */
fun presunteDaIngredienti(
    weightKg: Double?,
    heightCm: Int?,
    birthYear: Int?,
    sex: String?,
    referenceIso: String,
    nowMinutesOfDay: Int,
    activeKcal: Double?,
    exerciseKcal: Double?,
    totalKcal: Double?,
    fatPercent: Double? = null,
): EnergyBalance? = computeEnergyBalanceWithExercise(
    weightKg, heightCm, birthYear, sex, referenceIso, nowMinutesOfDay,
    activeKcal, exerciseKcal, totalKcal, fatPercent,
)
