package it.evoluzione.evo4.ui.healthconnect

import java.time.LocalDate

/**
 * Logica pura della GRANULARITA' Health Connect (checklist P1-20:
 * «Health Connect granularita': sonno, FC, HRV, SpO2, peso, kcal,
 * esercizio»).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API: permessi concessi e campioni sono
 *   forniti dal chiamante; nessun permesso viene presunto concesso
 *   e nessun valore viene inventato o letto da un database;
 * - GRANULARITA' PER TIPO: ognuno dei 7 tipi (sonno, FC, HRV, SpO2,
 *   peso, kcal, esercizio) ha il SUO permesso di sola lettura
 *   dichiarato; la concessione di un tipo NON implica gli altri:
 *   un tipo senza permesso e' NON AUTORIZZATO dichiarato e i suoi
 *   campioni forniti sono rifiutati e conteggiati, mai usati;
 *   kcal dichiara due permessi (attive e totali): basta che ne
 *   manchi uno e il tipo resta non autorizzato dichiarato, mai
 *   parzialmente autorizzato in silenzio. NOTA dichiarata:
 *   READ_EXERCISE e READ_TOTAL_CALORIES_BURNED NON sono ancora nel
 *   piano di lettura esistente (HealthConnectPlan.READ_PERMISSIONS,
 *   passi 27-29): questa logica li dichiara come requisiti P1-20,
 *   il loro inserimento nel piano reale e la richiesta al sistema
 *   restano un passo successivo dichiarato, non presunto fatto;
 * - campione valido solo per un tipo autorizzato, con data di
 *   calendario reale AAAA-MM-GG e valore finito dentro l'intervallo
 *   dichiarato del tipo; fuori intervallo/non finito/data non
 *   valida = rifiuto dichiarato e conteggiato, mai corretto;
 * - per tipo: conteggio campioni validi, ultimo valore (data piu'
 *   recente; a parita' di data vince l'ultima occorrenza fornita,
 *   dichiarato) e media sui soli validi; tipo autorizzato senza
 *   campioni = NESSUN DATO dichiarato, mai zero inventato; tipo
 *   non autorizzato = nessun valore mostrato anche se fornito.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class HcDataKind(
    val label: String,
    /** Permessi di sola lettura richiesti per questo tipo, dichiarati. */
    val permissions: Set<String>,
    val unit: String,
    val minValue: Double,
    val maxValue: Double,
) {
    SLEEP("Sonno", setOf("android.permission.health.READ_SLEEP"), "min", 1.0, 1440.0),
    HEART_RATE("Frequenza cardiaca", setOf("android.permission.health.READ_HEART_RATE"), "bpm", 20.0, 250.0),
    HRV("HRV", setOf("android.permission.health.READ_HEART_RATE_VARIABILITY"), "ms", 1.0, 500.0),
    SPO2("SpO2", setOf("android.permission.health.READ_OXYGEN_SATURATION"), "%", 50.0, 100.0),
    WEIGHT("Peso", setOf("android.permission.health.READ_WEIGHT"), "kg", 20.0, 500.0),
    CALORIES(
        "Kcal",
        setOf(
            "android.permission.health.READ_ACTIVE_CALORIES_BURNED",
            "android.permission.health.READ_TOTAL_CALORIES_BURNED",
        ),
        "kcal", 0.0, 20000.0,
    ),
    EXERCISE("Esercizio", setOf("android.permission.health.READ_EXERCISE"), "min", 1.0, 1440.0),
    ;

    /** true se TUTTI i permessi dichiarati del tipo sono tra i concessi forniti. */
    fun isGranted(granted: Set<String>): Boolean = granted.containsAll(permissions)

    /** Permessi dichiarati del tipo non presenti tra i concessi forniti. */
    fun missingPermissions(granted: Set<String>): Set<String> = permissions - granted
}

/** Tutti i permessi dichiarati dai 7 tipi, in ordine stabile. */
val HcGranularityPermissions: List<String> =
    HcDataKind.entries.flatMap { it.permissions }.distinct()

data class HcSample(
    val kind: HcDataKind,
    /** Data ISO AAAA-MM-GG del campione. */
    val date: String,
    val value: Double,
)

data class HcKindState(
    val kind: HcDataKind,
    val granted: Boolean,
    /** Permessi mancanti dichiarati (vuoto se autorizzato). */
    val missingPermissions: Set<String>,
    /** Campioni validi del tipo (0 se non autorizzato: mai usati). */
    val validCount: Int,
    /** Ultimo valore valido per data; null = nessun dato dichiarato. */
    val latestValue: Double?,
    val latestDate: String?,
    /** Media sui soli campioni validi; null = non calcolabile dichiarata. */
    val meanValue: Double?,
    val statusText: String,
)

data class HcGranularityState(
    /** Uno stato per ognuno dei 7 tipi, in ordine dichiarato. */
    val kinds: List<HcKindState>,
    /** Campioni rifiutati (non autorizzati, data non valida, valore non finito/fuori intervallo). */
    val rejectedSamples: Int,
    /** Tipi autorizzati (tutti i loro permessi concessi). */
    val grantedKinds: Int,
    val statusText: String,
)

private fun parseIsoDay(text: String?): LocalDate? {
    if (text.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(text.trim()) }.getOrNull()
}

/**
 * Stato granulare per tipo dai soli permessi concessi e campioni
 * forniti dal chiamante.
 */
fun buildHcGranularityState(
    grantedPermissions: Set<String>,
    samples: List<HcSample>,
): HcGranularityState {
    var rejected = 0
    val validByKind = HcDataKind.entries.associateWith { ArrayList<HcSample>() }
    for (s in samples) {
        val day = parseIsoDay(s.date)
        when {
            !s.kind.isGranted(grantedPermissions) -> rejected++
            day == null -> rejected++
            !s.value.isFinite() || s.value < s.kind.minValue || s.value > s.kind.maxValue -> rejected++
            else -> validByKind.getValue(s.kind).add(HcSample(s.kind, day.toString(), s.value))
        }
    }

    val kinds = HcDataKind.entries.map { kind ->
        val granted = kind.isGranted(grantedPermissions)
        val missing = kind.missingPermissions(grantedPermissions)
        val valid = validByKind.getValue(kind)
        // Ultimo per data; a parita' di data vince l'ultima occorrenza fornita.
        var latest: HcSample? = null
        for (s in valid) {
            val cur = latest
            if (cur == null || s.date >= cur.date) latest = s
        }
        val mean = if (valid.isEmpty()) null else valid.sumOf { it.value } / valid.size
        val status = when {
            !granted ->
                "${kind.label}: non autorizzato, manca ${missing.joinToString(", ")}; nessun valore letto"
            valid.isEmpty() ->
                "${kind.label}: autorizzato, nessun dato fornito, mai zero inventato"
            else ->
                "${kind.label}: ${valid.size} campioni validi, ultimo ${latest!!.value} ${kind.unit} il ${latest.date}"
        }
        HcKindState(
            kind = kind,
            granted = granted,
            missingPermissions = missing,
            validCount = if (granted) valid.size else 0,
            latestValue = if (granted) latest?.value else null,
            latestDate = if (granted) latest?.date else null,
            meanValue = if (granted) mean else null,
            statusText = status,
        )
    }

    val grantedKinds = kinds.count { it.granted }
    val statusText = when {
        grantedKinds == 0 ->
            "Health Connect: nessun tipo autorizzato su 7 dichiarati (sonno, FC, HRV, SpO2, peso, kcal, esercizio), nessun valore letto"
        grantedKinds == HcDataKind.entries.size ->
            "Health Connect: tutti e 7 i tipi autorizzati, valori solo dai campioni forniti"
        else ->
            "Health Connect: $grantedKinds tipi autorizzati su 7 dichiarati, gli altri restano non autorizzati dichiarati"
    } + (if (rejected > 0) " · $rejected campioni rifiutati e conteggiati" else "")

    return HcGranularityState(
        kinds = kinds,
        rejectedSamples = rejected,
        grantedKinds = grantedKinds,
        statusText = statusText,
    )
}

// ---------- Persistenza tollerante (righe separate da \n, campi da |) ----------

fun serializeHcSamples(samples: List<HcSample>): String =
    samples.joinToString("\n") { s -> "${s.kind.name}|${s.date}|${s.value}" }

fun parseHcSamples(raw: String?): List<HcSample> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("\n").mapNotNull { line ->
        val f = line.split("|")
        if (f.size < 3) return@mapNotNull null
        val kind = runCatching { HcDataKind.valueOf(f[0].trim()) }.getOrNull() ?: return@mapNotNull null
        val day = parseIsoDay(f[1]) ?: return@mapNotNull null
        val v = f[2].trim().toDoubleOrNull() ?: return@mapNotNull null
        if (!v.isFinite() || v < kind.minValue || v > kind.maxValue) return@mapNotNull null
        HcSample(kind, day.toString(), v)
    }
}

// ---------- Schermata (passo 124): stato, operazioni dichiarate, store ----------

/** Formato valore italiano: virgola decimale, zeri finali inutili rimossi. */
fun formatHcValue(v: Double): String {
    val s = String.format(java.util.Locale.ITALIAN, "%,.2f", v)
    return s.trimEnd('0').trimEnd(',')
}

data class HcGranularityUiState(
    /** Permessi DICHIARATI concessi in questa schermata (non verificati dal sistema, dichiarato). */
    val grantedPermissions: Set<String>,
    /** Campioni dichiarati salvati, in ordine di inserimento. */
    val samples: List<HcSample>,
    /** Stato granulare calcolato dalla logica pura sui soli dati dichiarati. */
    val granularity: HcGranularityState,
    /** Verifica reale dei permessi di sistema Health Connect collegata a questa schermata: mai, per ora (dichiarato). */
    val systemPermissionsVerified: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = granularity.statusText
}

/**
 * Stato schermata onesto: permessi e campioni sono quelli DICHIARATI
 * in questa schermata e salvati in locale; la verifica reale dei
 * permessi di sistema Health Connect e la lettura reale dei dati
 * NON sono ancora collegate a questa schermata, quindi nessun
 * valore viene letto dal sistema o presunto concesso da Android.
 */
fun buildHcGranularityUiState(
    grantedPermissions: Set<String>,
    samples: List<HcSample>,
): HcGranularityUiState = HcGranularityUiState(
    grantedPermissions = grantedPermissions,
    samples = samples,
    granularity = buildHcGranularityState(grantedPermissions, samples),
    systemPermissionsVerified = false,
)

data class HcSampleResult(
    val samples: List<HcSample>,
    /** true se un campione dello stesso tipo nella stessa data e' stato sostituito. */
    val replacedSameKindDay: Boolean,
    val reason: String?,
)

/**
 * Aggiunge un campione dichiarato: tipo autorizzato dai permessi
 * dichiarati, data reale e valore finito nell'intervallo del tipo,
 * altrimenti rifiuto dichiarato. Stesso tipo + stessa data =
 * sostituzione dichiarata (un solo campione per tipo e data in
 * questa schermata).
 */
fun addHcSample(
    grantedPermissions: Set<String>,
    samples: List<HcSample>,
    sample: HcSample,
): HcSampleResult {
    if (!sample.kind.isGranted(grantedPermissions)) {
        val missing = sample.kind.missingPermissions(grantedPermissions)
        return HcSampleResult(samples, false,
            "Tipo «${sample.kind.label}» non autorizzato dichiarato (manca ${missing.joinToString(", ")}): campione rifiutato, mai usato")
    }
    val day = parseIsoDay(sample.date)
        ?: return HcSampleResult(samples, false, "Data «${sample.date}» non valida (serve AAAA-MM-GG, data di calendario reale): campione rifiutato")
    if (!sample.value.isFinite() || sample.value < sample.kind.minValue || sample.value > sample.kind.maxValue) {
        return HcSampleResult(samples, false,
            "Valore ${sample.value} fuori dall'intervallo dichiarato per ${sample.kind.label} (${sample.kind.minValue}–${sample.kind.maxValue} ${sample.kind.unit}): campione rifiutato, mai corretto")
    }
    val replaced = samples.any { it.kind == sample.kind && parseIsoDay(it.date) == day }
    val rest = samples.filterNot { it.kind == sample.kind && parseIsoDay(it.date) == day }
    return HcSampleResult(rest + HcSample(sample.kind, day.toString(), sample.value), replaced, null)
}

/** Rimuove il campione di un tipo in una data: assente = rifiuto dichiarato. */
fun removeHcSample(samples: List<HcSample>, kind: HcDataKind, date: String): HcSampleResult {
    val day = parseIsoDay(date)
        ?: return HcSampleResult(samples, false, "Data «$date» non valida: rimozione rifiutata")
    if (samples.none { it.kind == kind && parseIsoDay(it.date) == day }) {
        return HcSampleResult(samples, false, "Nessun campione di ${kind.label} il $day: rimozione rifiutata")
    }
    return HcSampleResult(samples.filterNot { it.kind == kind && parseIsoDay(it.date) == day }, false, null)
}

/**
 * Imposta la concessione DICHIARATA di un tipo: aggiunge o rimuove
 * TUTTI i permessi dichiarati del tipo, mai una parte (kcal resta
 * o tutta autorizzata o tutta non autorizzata dichiarata).
 */
fun setHcKindGranted(grantedPermissions: Set<String>, kind: HcDataKind, granted: Boolean): Set<String> =
    if (granted) grantedPermissions + kind.permissions else grantedPermissions - kind.permissions

// ---------- Persistenza permessi dichiarati tollerante (un permesso per riga) ----------

fun serializeHcGrantedPermissions(granted: Set<String>): String =
    HcGranularityPermissions.filter { it in granted }.joinToString("\n")

fun parseHcGrantedPermissions(raw: String?): Set<String> {
    if (raw.isNullOrBlank()) return emptySet()
    val known = HcGranularityPermissions.toSet()
    return raw.split("\n").map { it.trim() }.filter { it in known }.toSet()
}

interface HcGranularityStore {
    fun readSamplesRaw(): String?
    fun writeSamplesRaw(raw: String)
    fun readPermissionsRaw(): String?
    fun writePermissionsRaw(raw: String)
}

/** Salvataggio: persiste campioni e permessi dichiarati, ritorna lo stato col messaggio. */
fun persistHcGranularityData(
    store: HcGranularityStore,
    grantedPermissions: Set<String>,
    samples: List<HcSample>,
    message: String = "Dati granularita' Health Connect salvati su questo dispositivo",
): HcGranularityUiState {
    store.writeSamplesRaw(serializeHcSamples(samples))
    store.writePermissionsRaw(serializeHcGrantedPermissions(grantedPermissions))
    return buildHcGranularityUiState(grantedPermissions, samples).copy(savedMessage = message)
}
