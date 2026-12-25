package it.evoluzione.evo4.data.health

import java.time.LocalDate

/**
 * Piano di lettura Health Connect (passo 27, logica pura): permessi, disponibilità
 * e aggregazione fasi del sonno — tutto ciò che il lettore Android
 * ([HealthConnectReader]) usa e che si può verificare su host senza dispositivo.
 *
 * - I permessi sono le stringhe REALI della libreria connect-client 1.1.0
 *   (`HealthPermission.READ_*` = «android.permission.health.READ_*»), solo
 *   lettura: EVO 4.0 da Health Connect legge, non scrive.
 * - Disponibilità: mappa gli stati SDK della libreria (1=SDK_UNAVAILABLE,
 *   2=SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED, 3=SDK_AVAILABLE, valori
 *   verificati con javap sulla 1.1.0) senza inventarne altri: stato ignoto
 *   = UNAVAILABLE dichiarato.
 * - Sonno: le fasi arrivano come segmenti (tipo HC, minuti). La durata sonno
 *   è la somma delle sole fasi di sonno (DEEP+LIGHT+REM+SLEEPING generico);
 *   AWAKE e AWAKE_IN_BED vanno in veglia; OUT_OF_BED e UNKNOWN non contano
 *   in nessun totale (dichiarato, non nascosto). Segmenti con minuti <= 0
 *   ignorati. Nessun segmento = tutti null, MAI zero.
 */
enum class HcAvailability { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

data class SleepStageSegment(val stageType: Int, val minutes: Long)

data class SleepTotals(
    val durationMin: Long?,
    val deepMin: Long?,
    val lightMin: Long?,
    val remMin: Long?,
    val awakeMin: Long?,
)

object HealthConnectPlan {
    // Tipi fase Health Connect (SleepSessionRecord.STAGE_TYPE_*, verificati sulla 1.1.0).
    const val STAGE_UNKNOWN: Int = 0
    const val STAGE_AWAKE: Int = 1
    const val STAGE_SLEEPING: Int = 2
    const val STAGE_OUT_OF_BED: Int = 3
    const val STAGE_LIGHT: Int = 4
    const val STAGE_DEEP: Int = 5
    const val STAGE_REM: Int = 6
    const val STAGE_AWAKE_IN_BED: Int = 7

    // Stati SDK HealthConnectClient (verificati sulla 1.1.0).
    const val SDK_UNAVAILABLE: Int = 1
    const val SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED: Int = 2
    const val SDK_AVAILABLE: Int = 3

    /** Finestra di lettura predefinita: stessa ampiezza della sync manuale (7 giorni). */
    const val DEFAULT_READ_DAYS: Int = 7
    const val MAX_READ_DAYS: Int = 31

    /** Permessi di sola lettura per i campi mappati in [HealthConnectMapping], in ordine stabile. */
    val READ_PERMISSIONS: Set<String> = linkedSetOf(
        "android.permission.health.READ_STEPS",
        "android.permission.health.READ_DISTANCE",
        "android.permission.health.READ_FLOORS_CLIMBED",
        "android.permission.health.READ_ACTIVE_CALORIES_BURNED",
        "android.permission.health.READ_TOTAL_CALORIES_BURNED",
        "android.permission.health.READ_SLEEP",
        "android.permission.health.READ_HEART_RATE",
        "android.permission.health.READ_RESTING_HEART_RATE",
        "android.permission.health.READ_OXYGEN_SATURATION",
        "android.permission.health.READ_HEART_RATE_VARIABILITY",
        "android.permission.health.READ_WEIGHT",
        "android.permission.health.READ_RESPIRATORY_RATE",
    )

    fun availabilityFromSdkStatus(status: Int): HcAvailability = when (status) {
        SDK_AVAILABLE -> HcAvailability.AVAILABLE
        SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HcAvailability.UPDATE_REQUIRED
        else -> HcAvailability.UNAVAILABLE
    }

    /** Permessi mancanti = richiesti − concessi; concessi ignoti/extra ignorati. */
    fun missingPermissions(granted: Set<String>): Set<String> = READ_PERMISSIONS - granted

    /**
     * Date della finestra di lettura che termina a [endIso] inclusa, ordine crescente.
     * Data non ISO o finestra fuori 1..[MAX_READ_DAYS] = lista vuota, mai date inventate.
     */
    fun windowDates(endIso: String, days: Int = DEFAULT_READ_DAYS): List<String> {
        if (days !in 1..MAX_READ_DAYS) return emptyList()
        val end = runCatching { LocalDate.parse(endIso) }.getOrNull() ?: return emptyList()
        return (days - 1 downTo 0).map { end.minusDays(it.toLong()).toString() }
    }

    fun aggregateSleep(segments: List<SleepStageSegment>): SleepTotals {
        var deep = 0L; var light = 0L; var rem = 0L; var generic = 0L; var awake = 0L
        var seenSleep = false; var seenAwake = false
        for (s in segments) {
            if (s.minutes <= 0) continue
            when (s.stageType) {
                STAGE_DEEP -> { deep += s.minutes; seenSleep = true }
                STAGE_LIGHT -> { light += s.minutes; seenSleep = true }
                STAGE_REM -> { rem += s.minutes; seenSleep = true }
                STAGE_SLEEPING -> { generic += s.minutes; seenSleep = true }
                STAGE_AWAKE, STAGE_AWAKE_IN_BED -> { awake += s.minutes; seenAwake = true }
                else -> Unit // UNKNOWN / OUT_OF_BED: in nessun totale, dichiarato in doc.
            }
        }
        if (!seenSleep && !seenAwake) return SleepTotals(null, null, null, null, null)
        return SleepTotals(
            durationMin = if (seenSleep) deep + light + rem + generic else null,
            deepMin = if (deep > 0) deep else null,
            lightMin = if (light > 0) light else null,
            remMin = if (rem > 0) rem else null,
            awakeMin = if (seenAwake) awake else null,
        )
    }

    /** Media arrotondata di campioni interi; lista vuota = null, mai zero. */
    fun meanRounded(values: List<Long>): Long? =
        if (values.isEmpty()) null else Math.round(values.average())

    /** Media di campioni decimali; lista vuota = null, mai zero. */
    fun mean(values: List<Double>): Double? =
        if (values.isEmpty()) null else values.average()

    // --- Respiro da Health Connect (passo 410) ---

    /** Campione di frequenza respiratoria reale: istante (epoch secondi) e atti/min. */
    data class HcBreathSample(val atEpochSec: Long, val ratePerMin: Double)

    /** Un respiro piu' vecchio di cosi' non e' «live»: nei tick va nullo = n.d. */
    const val BREATH_MAX_AGE_SEC: Long = 300L

    /** Finestra di ricerca a ritroso del lettore: piu' ampia della freschezza, la selezione applica il limite vero. */
    const val BREATH_LOOKBACK_SEC: Long = 900L

    /** Intervallo del poll del servizio di monitoraggio. */
    const val BREATH_POLL_INTERVAL_SEC: Long = 60L

    /** Banda plausibile degli atti/min a riposo/sforzo moderato: fuori banda = campione scartato, mai corretto. */
    const val BREATH_MIN_RATE: Double = 4.0
    const val BREATH_MAX_RATE: Double = 60.0

    /**
     * Ultimo respiro REALE utilizzabile: il campione piu' recente con
     * istante <= [nowSec], eta' <= [BREATH_MAX_AGE_SEC] e valore in banda
     * plausibile. Nessun campione valido = null («respiro n.d.»), mai un
     * valore vecchio, futuro o fuori banda presentato come attuale.
     */
    fun latestBreathRate(samples: List<HcBreathSample>, nowSec: Long): Double? =
        samples
            .filter { it.atEpochSec <= nowSec && nowSec - it.atEpochSec <= BREATH_MAX_AGE_SEC }
            .filter { it.ratePerMin.isFinite() && it.ratePerMin in BREATH_MIN_RATE..BREATH_MAX_RATE }
            .maxByOrNull { it.atEpochSec }
            ?.ratePerMin
}
