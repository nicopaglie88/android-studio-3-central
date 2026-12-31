package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.presunteUnicaKcal
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Dashboard Home stile EVO 2.0 (passo 467, richiesta di Nicola del
 * 2026-12-24 05:35 dal collaudo reale; regola freschezza corretta al
 * passo 468, versione FINALE di Nicola 2026-12-24 05:40-05:41):
 * sezioni divise da linee con titolo e fonte, valori grandi + righe.
 * Logica pura, verificabile su host; la schermata rende solo questo.
 *
 * REGOLA FRESCHEZZA A LED (versione finale, vale QUESTA):
 * - accanto a ogni dato SOLO un LED piccolino: verde = aggiornato,
 *   rosso = non aggiornato/fermo;
 * - NESSUNA scritta di freschezza («aggiornato», «fermo da ieri») e
 *   NESSUN testo colorato: descrizioni e valori restano nei colori
 *   normali, decide solo il LED ([DashMetric.fresh]);
 * - un dato mai arrivato: riga breve «N/D» con LED rosso, mai
 *   paragrafi tecnici;
 * - il dettaglio di quando un dato e' fermo vive in Evoluzione.
 *
 * Valori e NAVIGAZIONE PER DATA (passo 468, Nicola 2026-12-24 05:46;
 * REGOLA VINCOLANTE chiarita da Nicola il 2026-12-25 13:30, lotto
 * 560): il ripiego sull'ULTIMO dato reale disponibile vale SOLO per
 * la sezione CORPO/BIA (con la sua banda LED a tre colori). TUTTE le
 * altre sezioni (ATTIVITA', SALUTE, SONNO, DIARIO) mostrano SOLO i
 * dati del GIORNO IN VISTA (oggi o il giorno scelto): nessun valore
 * ereditato da un altro giorno; dato del giorno assente = «N/D»
 * (LED rosso), mai il valore di ieri presentato oggi. Prima del
 * lotto 560 la vista di oggi ereditava l'ultimo valore per ogni
 * sezione: «Ore attive» mostrava i minuti dell'ultima seduta in un
 * giorno senza allenamento e la vista del giorno proprietario li
 * dava invece «N/D» — le due viste si contraddicevano.
 *
 * Altre regole:
 * - nessun paragrafo dell'analisi del mattino o dei trend in Home:
 *   l'analisi tecnica resta calcolata e consultabile in Evoluzione;
 * - temperatura notturna (lotto 989, R24): il grezzo server
 *   `daily-sleep-temperature-derivations` esiste (notturna +
 *   baseline personale), ma al 2026-12-31 nessun codice temperatura
 *   e' ancora elaborato in daily_values: la riga «Temperatura
 *   notturna» e' SEMPRE resa in SONNO leggendo i codici dichiarati
 *   [NIGHT_TEMP_CODE]/[NIGHT_TEMP_BASELINE_CODE] dal giorno in vista
 *   — valore reale quando il server lo elabora, «N/D» dichiarato
 *   finche' manca; mai un valore inventato o di un altro giorno.
 * - passi cardio/quotidiani: compaiono solo se uno split reale viene
 *   passato dal chiamante; mai derivati o inventati.
 */
enum class FreshKind { FRESH, STALE, MISSING }

/** LED acceso verde solo se il dato e' aggiornato; altrimenti rosso. */
fun FreshKind.ledGreen(): Boolean = this == FreshKind.FRESH

/**
 * Banda LED a tre colori (lotto 493): vale SOLO per la sezione CORPO
 * (bilancia Zepp), regola dettata da Nicola il 2026-12-24 16:55 —
 * VERDE = misura di oggi; GIALLO = vecchia da 1 a 7 giorni di
 * calendario; ROSSO = piu' vecchia di 7 giorni o mai arrivata.
 * Le altre sezioni restano verde/rosso via [FreshKind].
 */
enum class LedBand { GREEN, YELLOW, RED }

/**
 * Lotto 806 (E70, D5-01, classe DATI): il Peso CORPO e il set BIA
 * possono venire da pesate di giorni diversi (caso reale chat 5:
 * peso Google 88,8 del 25/12 + set BIA Zepp del 26/12 da 89,7 kg).
 * Il ripiego CORPO resta (regola di Nicola), ma le due date si
 * DICHIARANO in facciata: nota solo se entrambe presenti e diverse.
 */
fun bodyDatesNote(weightDate: String?, biaDate: String?): String? {
    if (weightDate == null || biaDate == null || weightDate == biaDate) return null
    return "Peso del ${dateLabelIT(weightDate)} · composizione del ${dateLabelIT(biaDate)}"
}

fun bodyLedBand(recordDate: String?, referenceIso: String): LedBand {
    if (recordDate == null) return LedBand.RED
    val days = runCatching {
        java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(recordDate), LocalDate.parse(referenceIso))
    }.getOrNull() ?: return LedBand.RED
    return when {
        days <= 0L -> LedBand.GREEN
        days <= 7L -> LedBand.YELLOW
        else -> LedBand.RED
    }
}

data class DashMetric(
    val label: String,
    /** Testo valore gia' formattato IT; «N/D» se il dato non e' mai arrivato. */
    val valueText: String,
    /** Solo stato LED: FRESH = LED verde, STALE/MISSING = LED rosso. */
    val fresh: FreshKind,
    /**
     * Banda LED effettiva da disegnare: per le metriche CORPO e' la
     * banda a tre colori di [bodyLedBand]; per le altre e' derivata
     * da [fresh] (verde/rosso). Default = derivata da fresh.
     */
    val ledBand: LedBand = if (fresh == FreshKind.FRESH) LedBand.GREEN else LedBand.RED,
)

data class DashSection(
    val title: String,
    val sourceLabel: String,
    /** Celle grandi in testa alla sezione (fino a 3). */
    val big: List<DashMetric> = emptyList(),
    /** Righe label/valore sotto le celle grandi. */
    val rows: List<DashMetric> = emptyList(),
    /** Barra di avanzamento [0,1]; null = nessuna barra (solo Diario). */
    val progress: Float? = null,
    /** Nota breve sotto la barra (solo Diario: residuo). */
    val note: String? = null,
)

/**
 * Riepilogo per la PAGINA DASHBOARD (lotto 582, mockup approvato
 * 07-Dashboard-EVO4): valori gia' calcolati dalla dashboard Home
 * (motore tempo reale lotto 493/547), mai ricalcolati altrove.
 * deltaKcal = dispendio presunto - assunte (positivo = deficit;
 * lotto 786/E58: segno unico con la nota Diario in Oggi, I-DAT-05 —
 * prima era l'opposto e le due pagine mostravano segni contrari).
 */
data class DashboardSummary(
    val intakeKcal: Double,
    val soFarKcal: Double?,
    val projectedKcal: Double?,
    val deltaKcal: Double?,
    val proteinG: Double, val carbsG: Double, val fatG: Double,
    val proteinGoalG: Int, val carbsGoalG: Int, val fatGoalG: Int,
    val cardioMin: Double?, val strengthMin: Double?,
    val sleepText: String?,
    /** Sparkline peso 7 giorni (lotto 592): null se storico insufficiente. */
    val weightSpark: WeekSparkline? = null,
    /** Righe compatte Sonno/Salute per il riquadro Dashboard (lotto 592). */
    val sleepEffPct: Double? = null,
    /** Minuti attivi totali del giorno (cardio+pesi) per la riga «Ore attive» della Dashboard armoniosa (lotto 605). */
    val activeTotalMin: Double? = null,
    val restingHrBpm: Double? = null,
    val hrvMs: Double? = null,
    val spo2Pct: Double? = null,
    /** Lotto 869 (K6): passi del giorno in vista e obiettivo passi
     *  dalle Impostazioni, per la riga di contesto uniforme Passi. */
    val stepsToday: Double? = null,
    val stepsGoal: Int = 10_000,
)

data class HomeDashboard(
    val sections: List<DashSection>,
    /** Giorno mostrato dalla dashboard (navigazione per data, passo 468). */
    val selectedIso: String,
    /** Oggi reale, per frecce in avanti e ritorno rapido a oggi. */
    val todayIso: String,
    /** Canale Zepp aggiornato (passo 480): almeno un LED verde nella sezione CORPO. */
    val zeppFresh: Boolean = false,
    /** Canale Google Health/Fitbit aggiornato (passo 480): almeno un LED verde in ATTIVITA'/SALUTE/SONNO. */
    val healthFresh: Boolean = false,
    /** Riepilogo pagina Dashboard (lotto 582); null solo per stati costruiti fuori da buildDashboard. */
    val summary: DashboardSummary? = null,
)

/**
 * Stato LED di un dato giornaliero rispetto al giorno di riferimento:
 * FRESH (verde) se il dato e' di quel giorno, STALE (rosso) se e' di
 * un giorno precedente, MISSING (rosso) se non e' mai arrivato.
 * Nessun testo: la freschezza in Home e' solo il LED.
 */
fun freshnessFor(recordDate: String?, referenceIso: String): FreshKind {
    if (recordDate == null) return FreshKind.MISSING
    val days = runCatching {
        java.time.temporal.ChronoUnit.DAYS.between(LocalDate.parse(recordDate), LocalDate.parse(referenceIso))
    }.getOrNull() ?: return FreshKind.MISSING
    return if (days <= 0L) FreshKind.FRESH else FreshKind.STALE
}

/**
 * Freschezza di una metrica MOSTRATA (lotto 516, rilievi C/D della
 * verifica remota 826): il LED segue il valore in vista, mai la
 * sezione o un'altra metrica — se il valore mostrato e' «N/D»
 * (assente) la freschezza e' MISSING (LED rosso), mai verde; se il
 * valore c'e', vale la data del SUO record (per-metrica: le kcal
 * totali usano la data del record kcal, non quella di passi o
 * distanza, che possono essere di un giorno piu' recente).
 */
fun freshnessForValue(valuePresent: Boolean, recordDate: String?, referenceIso: String): FreshKind =
    if (!valuePresent) FreshKind.MISSING else freshnessFor(recordDate, referenceIso)

/**
 * LED della riga «Assunte / Obiettivo» del Diario (lotto 565, audit
 * A8): semantica UNICA tra vista di oggi e viste passate. La riga
 * mostra due dati del giorno in vista (assunte dal diario,
 * obiettivo): verde se ALMENO UNO dei due e' un dato reale di quel
 * giorno, rosso solo se mancano entrambi. Prima il LED seguiva i
 * soli pasti: oggi con obiettivo presente e 0 assunte era rosso,
 * un giorno passato con pasti ma obiettivo N/D era verde.
 */
fun diaryGoalRowKind(hasMeals: Boolean, goalKcal: Double?): FreshKind =
    if (hasMeals || goalKcal != null) FreshKind.FRESH else FreshKind.MISSING

/**
 * Codici parametro dichiarati della temperatura notturna (lotto
 * 989, Serie 2 Coppia A A2, R24): il grezzo del canale li porta
 * come nightlyTemperatureCelsius / baselineTemperatureCelsius
 * (tipo `daily-sleep-temperature-derivations`); l'elaborazione
 * server li scrivera' in daily_values con questi codici.
 */
const val NIGHT_TEMP_CODE: String = "sleep_temperature_c"
const val NIGHT_TEMP_BASELINE_CODE: String = "sleep_temperature_baseline_c"

/**
 * Testo della riga «Temperatura notturna» (lotto 989, scheda A2):
 * dato presente -> valore in °C e, se la baseline personale c'e',
 * deviazione firmata da essa (presentazione raccomandata da
 * chat 3: la temperatura notturna si legge come scostamento dalla
 * propria baseline, non come valore assoluto); dato assente ->
 * null, e la riga dichiara «N/D» (nessun valore di ripiego, mai
 * la sola baseline presentata come misura della notte).
 */
fun nightTemperatureText(nightlyC: Double?, baselineC: Double?): String? {
    if (nightlyC == null) return null
    val base = "${fmtDecIT(nightlyC)} °C"
    if (baselineC == null) return base
    val delta = String.format(Locale.ITALIAN, "%+.1f", nightlyC - baselineC)
    return "$base · Δ $delta °C dalla baseline"
}

/** Giorno spostato di [days] (frecce ‹ › del selettore di data). */
fun shiftDateIso(iso: String, days: Long): String =
    runCatching { LocalDate.parse(iso).plusDays(days).toString() }.getOrDefault(iso)

/** La freccia in avanti e' attiva solo se il giorno scelto precede oggi. */
fun canGoForward(selectedIso: String, todayIso: String): Boolean =
    runCatching { LocalDate.parse(selectedIso).isBefore(LocalDate.parse(todayIso)) }.getOrDefault(false)

/**
 * Lotto 562 (nota dal campo 2026-12-25 13:35): l'azione di ritorno
 * a oggi NON deve poter essere letta come etichetta del giorno in
 * vista (la vecchia scritta «Oggi» accanto a «gio 24 dic 2026» si
 * leggeva come nome di quel giorno). L'etichetta e' un'azione
 * inequivocabile e in schermata ha forma da pulsante.
 */
const val BACK_TO_TODAY_LABEL: String = "Torna a oggi"

/** Il ritorno a oggi compare SOLO guardando un giorno diverso da oggi (date valide). */
fun showBackToToday(selectedIso: String, todayIso: String): Boolean {
    if (selectedIso == todayIso) return false
    return runCatching {
        LocalDate.parse(selectedIso); LocalDate.parse(todayIso); true
    }.getOrDefault(false)
}

/** Giorno scelto dal selettore: mai oltre oggi; un giorno futuro si ferma a oggi. */
fun clampPickedToToday(pickedIso: String, todayIso: String): String =
    if (canGoForward(pickedIso, todayIso) || pickedIso == todayIso) pickedIso else todayIso

/** Etichetta breve italiana del giorno scelto, es. «gio 24 dic 2026». */
fun dateLabelIT(iso: String): String = runCatching {
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM uuuu", Locale.ITALIAN))
}.getOrDefault(iso)

private data class LatestValue(val value: Double, val date: String, val source: String)

/**
 * Codici di composizione corporea (BIA) della bilancia (lotto 506,
 * correzione misure corpo da collaudo 2026-12-24 19:59).
 */
val BODY_BIA_CODES: List<String> = listOf(
    "fat_percent", "muscle_mass_kg", "muscle_mass_calc_kg", "skeletal_muscle_kg",
    "muscle_percent", "water_percent", "bone_mass_kg", "visceral_fat",
)

/**
 * GUARDIA COMPOSIZIONE ZERO (lotto 506): una pesata con misura
 * d'impedenza FALLITA (display X sul campo il 2026-12-24) produce
 * TUTTI i campi BIA a 0,0: non e' una misura. Il giorno e' «a
 * composizione zero» se ha almeno 2 valori BIA presenti e sono
 * TUTTI 0,0. Quei valori non contano come rilevazione: la Home
 * resta sull'ultimo valore reale precedente. Il peso NON e' BIA
 * e resta valido anche in quei giorni.
 */
fun isZeroCompositionDay(snapshot: DaySnapshot): Boolean {
    val bia = BODY_BIA_CODES.mapNotNull { snapshot.values[it]?.valueNumeric }
    return bia.size >= 2 && bia.all { it == 0.0 }
}

/**
 * Lotto 847 (E78 residuo — PRESENZA sedute in Dashboard).
 * DECISIONE ANTI-DOPPIO-CONTEGGIO (classe DATI, manifesto 847-848):
 * le sedute concluse del giorno in vista compaiono in ATTIVITA' come
 * righe di DETTAGLIO separate. Le kcal presunte salvate per seduta
 * (lotto 845) NON entrano in Bilancio, obiettivo o motore energia:
 * i minuti/kcal Google delle stesse sedute sono gia' nel motore
 * (E43) — sommarle sarebbe doppio conteggio. Per questo la riga
 * presunte e' etichettata «solo dettaglio» e questa funzione NON
 * restituisce totali da riusare altrove.
 * - solo sedute COMPLETED con sessionDate == giorno in vista
 *   (regola lotto 560: mai dati di un altro giorno);
 * - durata da startedAt/endedAt reali; istanti illeggibili = durata
 *   non conteggiata, mai inventata;
 * - riga presunte SOLO se almeno una seduta del giorno ha un
 *   risultato salvato (lotto 845): somma dei soli salvati;
 * - nessuna seduta conclusa quel giorno: nessuna riga.
 */
fun dashboardDaySessionRows(
    sessions: List<WorkoutSessionRecord>,
    referenceIso: String,
): List<DashMetric> {
    val done = sessions.filter {
        it.status == SessionStatus.COMPLETED && it.sessionDate == referenceIso
    }
    if (done.isEmpty()) return emptyList()
    val totalMin = done.sumOf { s ->
        val start = s.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val end = s.endedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (start != null && end != null && end.isAfter(start))
            Duration.between(start, end).toMinutes().toDouble()
        else 0.0
    }
    val rows = mutableListOf(
        DashMetric(
            "Sedute concluse",
            if (totalMin > 0.0) "${done.size} · ${fmtDurationMin(totalMin)}" else "${done.size}",
            FreshKind.FRESH,
        ),
    )
    // Lotto 925 (A6/T6-37): fornitore unico delle presunte di seduta —
    // stesso numero di hub e dettaglio (istantanea di chiusura).
    val saved = done.mapNotNull { session -> presunteUnicaKcal(session) }
    if (saved.isNotEmpty()) {
        rows += DashMetric(
            "Calorie presunte sedute",
            "${fmtIntIT(saved.sum())} kcal presunte ±30% · solo dettaglio",
            FreshKind.FRESH,
        )
    }
    return rows
}

fun buildDashboard(
    history: List<DaySnapshot>,
    todayIso: String,
    diary: DayDiary,
    requirementKcal: Double?,
    stepsSplit: Pair<Double, Double>? = null,
    selectedIso: String = todayIso,
    /** Profilo BMR calcolato (lotto 493): altezza/anno/sesso da Impostazioni. */
    heightCm: Int? = null,
    birthYear: Int? = null,
    sex: String? = null,
    /** Obiettivi macro del Diario (lotto 582): da EvoSettings, default protocollo. */
    proteinGoalG: Int = 170,
    carbsGoalG: Int = 275,
    fatGoalG: Int = 80,
    /** Minuti da mezzanotte per il BMR pro-rata; null = mezzanotte (0). */
    nowMinutesOfDay: Int? = null,
    /** Lotto 847 (E78): sedute locali per le righe di dettaglio in
     *  ATTIVITA' (vedi [dashboardDaySessionRows]); default vuoto =
     *  nessuna riga, comportamento precedente invariato. */
    daySessions: List<WorkoutSessionRecord> = emptyList(),
    /** Lotto 869 (K6): obiettivo passi dalle Impostazioni di Nicola
     *  (EvoSettings.stepGoal); il default e' il default dichiarato
     *  delle Impostazioni, mai un valore inventato in facciata. */
    stepGoal: Int = 10_000,
): HomeDashboard {
    // Vista di un altro giorno: solo i valori di quel giorno esatto.
    val exactDate: String? = if (selectedIso != todayIso) selectedIso else null
    val referenceIso = selectedIso

    fun latestOf(vararg codes: String): LatestValue? {
        // Lotto 563 (audit A7): CORPO/BIA usa l'ultimo set reale
        // fino al giorno in vista (<= giorno), anche nelle viste
        // passate — mai solo il giorno esatto (vista 24/12 tutta
        // N/D pur con il set del 15/12) e mai un set futuro.
        val snaps = history.filter { it.recordDate <= referenceIso }
            .sortedByDescending { it.recordDate }
        for (snap in snaps) {
            for (code in codes) {
                val rec = snap.values[code]
                if (rec?.valueNumeric != null) return LatestValue(rec.valueNumeric, snap.recordDate, rec.source)
            }
        }
        return null
    }
    /**
     * Valore del SOLO giorno in vista (lotto 560): riservato a tutte
     * le sezioni NON-CORPO. Mai un ripiego su altri giorni.
     */
    fun dayOf(vararg codes: String): LatestValue? {
        // Piu' snapshot possono condividere la stessa data (fonti
        // diverse fuse dal chiamante in momenti diversi): il codice
        // si cerca in tutti gli snapshot di quel giorno, mai fuori.
        for (snap in history.filter { it.recordDate == referenceIso }) {
            for (code in codes) {
                val rec = snap.values[code]
                if (rec?.valueNumeric != null) return LatestValue(rec.valueNumeric, snap.recordDate, rec.source)
            }
        }
        return null
    }
    fun metric(label: String, latest: LatestValue?, format: (Double) -> String): DashMetric =
        DashMetric(label, latest?.let { format(it.value) } ?: "N/D", freshnessFor(latest?.date, referenceIso))
    fun intFmt(unit: String = ""): (Double) -> String = { v -> fmtIntIT(v) + unit }
    fun decFmt(unit: String = ""): (Double) -> String = { v -> fmtDecIT(v) + unit }

    // ---- CORPO (fonte = origine reale del record peso) ----
    // Regola LED CORPO (Nicola 2026-12-24 16:55, lotto 493): ogni
    // metrica usa la SUA ultima rilevazione (latestOf per-metrica, gia'
    // indipendente) e il LED a tre bande per eta' del dato.
    fun bodyMetric(label: String, latest: LatestValue?, format: (Double) -> String): DashMetric {
        val base = metric(label, latest, format)
        return base.copy(ledBand = bodyLedBand(latest?.date, referenceIso))
    }
    val weight = latestOf("weight_kg")
    val bodySource = weight?.let {
        if (it.source == "zepp") "Bilancia Zepp" else sourceLabelFor(it.source)
    } ?: "Bilancia Zepp"
    // BMR CALCOLATO dall'app (Mifflin-St Jeor, lotto 493): se il
    // profilo e' completo sostituisce in CORPO il BMR della bilancia;
    // il bilancio energetico del Diario usa SOLO quello calcolato.
    // Lotto 560: le kcal attive del motore sono quelle del giorno in
    // vista (oggi, unica vista col motore attivo), mai di ieri.
    val activeKcalLatest = dayOf("active_calories_kcal")
    // Grasso BIA reale (mai dai giorni a composizione zero, guardia
    // 506) per il riscontro Katch-McArdle del motore (lotto 546).
    fun biaLatestOf(vararg codes: String): LatestValue? {
        // Lotto 563 (audit A7): come latestOf — ultimo set reale
        // <= giorno in vista, saltando i giorni a composizione zero.
        val snaps = history.filter { it.recordDate <= referenceIso }
            .filter { !isZeroCompositionDay(it) }
            .sortedByDescending { it.recordDate }
        for (snap in snaps) {
            for (code in codes) {
                val rec = snap.values[code]
                if (rec?.valueNumeric != null) return LatestValue(rec.valueNumeric, snap.recordDate, rec.source)
            }
        }
        return null
    }
    val fatLatest = biaLatestOf("fat_percent")
    // Lotto 623: kcal totali del giorno in vista, per il ripiego
    // dichiarato del motore (lotto 622) quando le attive reali mancano.
    val totalKcalLatest = dayOf("total_calories_kcal")
    // Lotto 692 (E43): kcal delle sessioni del giorno in vista
    // (exercise_calories_kcal, somma server dei metricsSummary Google):
    // entrano nelle attive efficaci del motore, disgiunte dall'aggregato
    // Health Connect — senza, le Presunte perdevano le sessioni intere.
    val exerciseKcalLatest = dayOf("exercise_calories_kcal")
    // Data del dato che alimenta davvero il motore: attive se reali,
    // totali se il motore e' sul ripiego dichiarato.
    val energyDate = activeKcalLatest?.date ?: exerciseKcalLatest?.date ?: totalKcalLatest?.date
    val energyBalance: EnergyBalance? = if (exactDate == null) {
        presunteDaIngredienti(
            weightKg = weight?.value,
            heightCm = heightCm, birthYear = birthYear, sex = sex,
            referenceIso = referenceIso,
            nowMinutesOfDay = nowMinutesOfDay ?: 0,
            activeKcal = activeKcalLatest?.value,
            exerciseKcal = exerciseKcalLatest?.value,
            totalKcal = totalKcalLatest?.value,
            fatPercent = fatLatest?.value,
        )
    } else null
    val computedBmrMetric: DashMetric? = energyBalance?.let { eb ->
        DashMetric(
            "Metabolismo basale (calcolato)", "${fmtIntIT(eb.bmrKcal)} kcal",
            freshnessFor(weight?.date, referenceIso),
            ledBand = bodyLedBand(weight?.date, referenceIso),
        )
    }
    // Lotto 506: le metriche BIA saltano i giorni a composizione
    // zero (pesata con impedenza fallita) e il Muscolo accetta anche
    // il codice con cui il server lo registra davvero,
    // muscle_mass_calc_kg (prima l'app cercava solo muscle_mass_kg /
    // skeletal_muscle_kg: Muscolo sarebbe restato N/D anche con la
    // sync completa).
    fun bodyLatestOf(vararg codes: String): LatestValue? = biaLatestOf(*codes)
    val corpo = DashSection(
        title = "CORPO", sourceLabel = bodySource,
        big = listOf(
            bodyMetric("Peso", weight, decFmt(" kg")),
            bodyMetric("Grasso", bodyLatestOf("fat_percent"), decFmt(" %")),
            bodyMetric("Muscolo", bodyLatestOf("muscle_mass_kg", "muscle_mass_calc_kg", "skeletal_muscle_kg"), decFmt(" kg")),
        ),
        rows = listOfNotNull(
            bodyMetric("Acqua", bodyLatestOf("water_percent"), decFmt(" %")),
            bodyMetric("Massa ossea", bodyLatestOf("bone_mass_kg"), decFmt(" kg")),
            bodyMetric("Grasso viscerale", bodyLatestOf("visceral_fat"), intFmt()),
            // Lotto 806 (E70, D5-02): muscolo scheletrico distinto
            // dalla massa muscolare totale — alla fonte esiste
            // (34,0 kg il 26/12) e in app non compariva mai.
            bodyMetric("Muscolo scheletrico", bodyLatestOf("skeletal_muscle_kg"), decFmt(" kg")),
            computedBmrMetric ?: bodyMetric("Metabolismo basale", latestOf("bmr_kcal"), intFmt(" kcal")),
            // Riscontro Katch-McArdle (lotto 546): solo con BIA reale.
            energyBalance?.katchBmrKcal?.let { katch ->
                DashMetric("BMR Katch (riscontro)", "${fmtIntIT(katch)} kcal",
                    freshnessFor(fatLatest?.date, referenceIso),
                    ledBand = bodyLedBand(fatLatest?.date, referenceIso))
            },
        ),
        // Lotto 806 (E70, D5-01): date dichiarate se peso e set BIA
        // vengono da pesate diverse (data del grasso = data del set).
        note = bodyDatesNote(weight?.date, fatLatest?.date),
    )

    // ---- ATTIVITA' (Fitbit Air) — SOLO giorno in vista (lotto 560) ----
    val steps = dayOf("steps")
    val actSource = steps?.let { sourceLabelFor(it.source) } ?: "Fitbit Air"
    val trainingMin = dayOf("cardio_training_min", "strength_training_min")
    val activeMin: LatestValue? = run {
        // Minuti attivi = somma dei minuti di allenamento DEL GIORNO
        // IN VISTA; giorno senza allenamento = nessun valore (N/D),
        // mai i minuti dell'ultima seduta di un altro giorno.
        val snap = history.filter { it.recordDate == referenceIso }.firstOrNull {
            it.value("cardio_training_min") != null || it.value("strength_training_min") != null
        } ?: return@run null
        val total = (snap.value("cardio_training_min") ?: 0.0) + (snap.value("strength_training_min") ?: 0.0)
        LatestValue(total, snap.recordDate, trainingMin?.source ?: "health_connect")
    }
    val actRows = mutableListOf<DashMetric>()
    if (stepsSplit != null) {
        val kind = freshnessFor(steps?.date, referenceIso)
        actRows += DashMetric("Passi cardio (sedute)", fmtIntIT(stepsSplit.first), kind)
        actRows += DashMetric("Passi quotidiani", fmtIntIT(stepsSplit.second), kind)
    }
    // Ore attive (lotto 493, punto C5): le ORE dai minuti attivi reali.
    actRows += metric("Ore attive", activeMin) { fmtDurationMin(it) }
    // Kcal presunte fine giornata dal motore (lotto 547): stessa riga
    // logica del Diario, mai il totale server (che resta riscontro in
    // Evoluzione, dettatura Nicola 2026-12-25 09:08).
    if (energyBalance != null) {
        actRows += DashMetric("Kcal presunte fine giornata", fmtIntIT(energyBalance.projectedKcal),
            freshnessForValue(true, energyDate, referenceIso))
    }
    // Lotto 847 (E78): sedute concluse del giorno in vista, righe di
    // dettaglio separate — mai sommate al Bilancio/motore (decisione
    // anti-doppio-conteggio in dashboardDaySessionRows).
    actRows += dashboardDaySessionRows(daySessions, referenceIso)
    val attivita = DashSection(
        title = "ATTIVITÀ", sourceLabel = actSource,
        big = listOf(
            metric("Passi", steps, intFmt()),
            metric("Distanza", dayOf("distance_km"), decFmt(" km")),
            // Lotto 547: col motore attivo le kcal in vista sono le
            // CONSUMATE finora (BMR pro-rata + attive reali), LED dalla
            // data del record attive. Senza motore resta il totale
            // server «Kcal totali» (lotto 516: LED dalla data del suo
            // record, mai da passi/distanza).
            if (energyBalance != null) DashMetric("Kcal consumate", fmtIntIT(energyBalance.soFarKcal),
                freshnessForValue(true, energyDate, referenceIso))
            else metric("Kcal totali", dayOf("total_calories_kcal"), intFmt()),
        ),
        rows = actRows,
    )

    // ---- SALUTE (Fitbit Air) — SOLO giorno in vista (lotto 560) ----
    val healthSource = dayOf("resting_hr_bpm")?.let { sourceLabelFor(it.source) } ?: "Fitbit Air"
    val salute = DashSection(
        title = "SALUTE", sourceLabel = healthSource,
        rows = listOf(
            metric("FC a riposo", dayOf("resting_hr_bpm"), intFmt(" bpm")),
            metric("HRV (RMSSD)", dayOf("hrv_ms"), intFmt(" ms")),
            metric("SpO2 media notte", dayOf("spo2_percent"), decFmt(" %")),
            metric("Respiro", dayOf("respiratory_rate"), decFmt(" /min")),
        ),
    )

    // ---- SONNO (Fitbit Air): SOLO la notte del giorno in vista
    // (lotto 560); fasi dalla stessa notte della durata ----
    val sleepSnap = history.filter { it.recordDate == referenceIso }
        .firstOrNull { it.value("sleep_duration_min") != null }
    val sleepKind = freshnessFor(sleepSnap?.recordDate, referenceIso)
    fun sleepMetric(label: String, value: Double?, format: (Double) -> String) =
        DashMetric(label, value?.let(format) ?: "N/D",
            freshnessForValue(value != null, sleepSnap?.recordDate, referenceIso))
    val phasesText = sleepSnap?.let { s ->
        val deep = s.value("sleep_deep_min"); val rem = s.value("sleep_rem_min"); val light = s.value("sleep_light_min")
        if (deep == null && rem == null && light == null) null
        else listOf(deep, rem, light).joinToString(" · ") { v -> v?.let { fmtDurationMin(it) } ?: "N/D" }
    }
    // Lotto 574 (audit A4/A6): l'elaboratore server su Neon registra
    // l'efficienza col codice sleep_efficiency_pct (popolato dal
    // 2026-12-25), mentre l'app cercava solo sleep_efficiency: la riga
    // restava N/D anche coi dati del giorno presenti. Stesso schema
    // del lotto 506 (Muscolo): codice server prima, codice storico
    // come ripiego; la ricerca resta nel giorno in vista (lotto 560).
    val sleepEfficiency = sleepSnap?.value("sleep_efficiency_pct")
        ?: sleepSnap?.value("sleep_efficiency")
        ?: history.filter { it.recordDate == referenceIso }
            .firstNotNullOfOrNull { it.value("sleep_efficiency_pct") ?: it.value("sleep_efficiency") }
    // Lotto 989 (R24): temperatura notturna del SOLO giorno in vista
    // (snapshot del giorno, mai ripiego su altri giorni — lotto 560);
    // assente -> testo null e la riga dichiara «N/D» (I-DAS-02).
    val nightTempSnap989 = history.filter { it.recordDate == referenceIso }
        .firstOrNull { it.value(NIGHT_TEMP_CODE) != null }
    val nightTempText989 = nightTemperatureText(
        nightTempSnap989?.value(NIGHT_TEMP_CODE),
        history.filter { it.recordDate == referenceIso }
            .firstNotNullOfOrNull { it.value(NIGHT_TEMP_BASELINE_CODE) },
    )
    val sonno = DashSection(
        title = "SONNO", sourceLabel = sleepSnap?.values?.get("sleep_duration_min")?.let { sourceLabelFor(it.source) } ?: "Fitbit Air",
        big = listOf(
            sleepMetric("Durata", sleepSnap?.value("sleep_duration_min")) { fmtDurationMin(it) },
            sleepMetric("Efficienza", sleepEfficiency) { "${it.roundToLong()} %" },
        ),
        rows = listOfNotNull(
            phasesText?.let { DashMetric("Profondo / REM / Leggero", it, sleepKind) },
            // Lotto 989 (R24): riga SEMPRE resa — col valore reale
            // quando il server lo elabora, «N/D» dichiarato finche'
            // manca (assenza dichiarata della scheda A2).
            DashMetric("Temperatura notturna", nightTempText989 ?: "N/D",
                freshnessForValue(nightTempText989 != null, nightTempSnap989?.recordDate, referenceIso)),
        ),
    )

    // ---- DIARIO (del giorno mostrato) — PRIMA sezione (lotto 493) ----
    // Bilancio energetico stile EVO 2.0: ASSUNTE e DISPENDIO. Il
    // dispendio usa il BMR CALCOLATO dall'app (mai Zepp/Google):
    // «fino a ora» = BMR pro-rata da mezzanotte + attive reali;
    // «presunto fine giornata» = BMR 24 ore + attive accumulate.
    // Senza profilo completo o senza attive reali: riga breve «N/D».
    val intake = diary.totalCaloriesKcal
    val diaryKind = if (diary.meals.isNotEmpty()) FreshKind.FRESH else FreshKind.MISSING
    // Valore PRESUNTO fine giornata (lotto 547, dettatura 2026-12-25
    // 09:08): col motore attivo e' il dispendio PRESUNTO; senza motore
    // resta il fabbisogno passato dal chiamante, mai un valore
    // inventato. Lotto 960 (D2): in facciata si chiama «Consumo
    // presunto» — l'obiettivo del Diario e' quello macro (scheda 13).
    // Lotto 892 (E81): la sezione Diario legge dal riepilogo unico
    // DayNutritionSummary (lotto 885) come il Diario — niente formule
    // in linea. Il ripiego requirementKcal entra SOLO qui come
    // projectedKcal: dai lotti 699/885 i chiamanti lo passano gia'
    // come presunto del motore, mai come totale server.
    val daySummary892 = buildDaySummary(
        intakeKcal = intake,
        projectedKcal = energyBalance?.projectedKcal ?: requirementKcal,
        macros = MacroValues(diary.totalProteinG, diary.totalCarbohydrateG, diary.totalFatG),
        goals = MacroGoals(proteinGoalG, carbsGoalG, fatGoalG))
    val presunteKcal = daySummary892.projectedKcal
    val diarioRows = mutableListOf<DashMetric>()
    diarioRows += DashMetric("Assunte / Consumo presunto",
        if (presunteKcal != null) "${fmtIntIT(intake)} / ${fmtIntIT(presunteKcal)} kcal"
        else "${fmtIntIT(intake)} kcal · consumo presunto N/D",
        diaryGoalRowKind(diary.meals.isNotEmpty(), presunteKcal))
    if (exactDate == null) {
        diarioRows += DashMetric("Dispendio fino a ora",
            energyBalance?.let { "${fmtIntIT(it.soFarKcal)} kcal" } ?: "N/D",
            freshnessForValue(energyBalance != null, energyDate, referenceIso))
        diarioRows += DashMetric("Dispendio presunto fine giornata",
            energyBalance?.let { "${fmtIntIT(it.projectedKcal)} kcal" } ?: "N/D",
            freshnessForValue(energyBalance != null, energyDate, referenceIso))
    }
    diarioRows += DashMetric("Proteine · Carbo · Grassi",
        "${fmtIntIT(diary.totalProteinG)} · ${fmtIntIT(diary.totalCarbohydrateG)} · ${fmtIntIT(diary.totalFatG)} g",
        diaryKind)
    val diario = DashSection(
        title = if (exactDate == null) "DIARIO DI OGGI" else "DIARIO", sourceLabel = "Bilancio",
        rows = diarioRows,
        // Lotto 892 (E81): progress e Delta dal riepilogo unico
        // (barFraction satura la % reale; deltaKcal = presunte −
        // assunte, segno unico). L'etichetta storica «Residuo» del
        // ramo senza energyBalance diventa «Delta»: stesso valore,
        // allineamento di coerenza dichiarato nel manifesto 892.
        progress = daySummary892.kcalPct?.let { barFraction(it) },
        note = daySummary892.deltaKcal?.let { delta ->
            if (energyBalance != null && energyBalance.activeFromTotalFallback)
                "Delta: ${fmtSignedKcal(delta)} · attive stimate dalle kcal totali"
            else "Delta: ${fmtSignedKcal(delta)}"
        },
    )

    // Ordine sezioni (lotto 493, punto C): DIARIO DI OGGI, ATTIVITA',
    // CORPO, SALUTE, SONNO. La riga «Aggiorna» resta in cima in Home.
    val sections = listOf(diario, attivita, corpo, salute, sonno)
    // Stati canale per la riga «Aggiorna» (passo 480): Zepp = sezione
    // CORPO (bilancia), Health = ATTIVITA'/SALUTE/SONNO (Fitbit Air).
    // Minuti del giorno in vista per tipo (lotto 582): cardio e pesi
    // separati, mai sommati in un unico numero senza fonte.
    val daySnap582 = history.filter { it.recordDate == referenceIso }
    val cardioMin582 = daySnap582.firstNotNullOfOrNull { it.value("cardio_training_min") }
    val strengthMin582 = daySnap582.firstNotNullOfOrNull { it.value("strength_training_min") }
    val sleepText582 = sleepSnap?.value("sleep_duration_min")?.let { dur ->
        buildString {
            append(fmtDurationMin(dur))
            dayOf("resting_hr_bpm")?.let { append(" · FC riposo ${fmtIntIT(it.value)}") }
            dayOf("hrv_ms")?.let { append(" · HRV ${fmtIntIT(it.value)} ms") }
        }
    }
    // Lotto 592: serie peso degli ultimi 7 giorni fino al giorno in
    // vista (una pesata per giorno, l'ultima vince) per sparkline e
    // chip delta del riquadro PESO; storico scarso = nessuna sparkline.
    val weightHistory592 = history.filter { it.recordDate <= referenceIso }
        .sortedBy { it.recordDate }
        .mapNotNull { snap -> snap.value("weight_kg")?.let { snap.recordDate to it } }
    val weightSpark592 = runCatching { LocalDate.parse(referenceIso) }.getOrNull()
        ?.let { buildWeekSparkline(it, weightHistory592) }
    // Lotto 885 (scheda n. 2, condizione b): riepilogo unico del
    // giorno dal builder condiviso col Diario (DaySummaryLogic) —
    // stessa formula (Delta = presunte − assunte); guardia (e): a
    // parita' di giorno/istantanea i numeri Dashboard non cambiano.
    // Lotto 892 (E81): riusato l'oggetto daySummary892 costruito
    // prima della sezione Diario (projected = presunte del motore
    // in buildDashboard, con ripiego requirementKcal gia' presunto
    // del motore dai chiamanti): summary e sezione leggono lo
    // stesso oggetto, per costruzione.
    val daySummary885 = daySummary892
    return HomeDashboard(
        sections, selectedIso, todayIso,
        zeppFresh = HomeRefreshBarLogic.channelFresh(listOf(corpo)),
        healthFresh = HomeRefreshBarLogic.channelFresh(listOf(attivita, salute, sonno)),
        summary = DashboardSummary(
            intakeKcal = daySummary885.intakeKcal,
            soFarKcal = energyBalance?.soFarKcal,
            projectedKcal = daySummary885.projectedKcal,
            deltaKcal = daySummary885.deltaKcal,
            proteinG = diary.totalProteinG, carbsG = diary.totalCarbohydrateG, fatG = diary.totalFatG,
            proteinGoalG = proteinGoalG, carbsGoalG = carbsGoalG, fatGoalG = fatGoalG,
            cardioMin = cardioMin582, strengthMin = strengthMin582,
            sleepText = sleepText582,
            weightSpark = weightSpark592,
            sleepEffPct = sleepEfficiency,
            activeTotalMin = activeMin?.value,
            restingHrBpm = dayOf("resting_hr_bpm")?.value,
            hrvMs = dayOf("hrv_ms")?.value,
            spo2Pct = dayOf("spo2_percent")?.value,
            stepsToday = steps?.value,
            stepsGoal = stepGoal,
        ),
    )
}
