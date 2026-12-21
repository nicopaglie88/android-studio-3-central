package it.evoluzione.evo4.ui.evoluzione

import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Logica pura della FRESCHEZZA GLOBALE PER FONTE (checklist P1-22:
 * «Freschezza globale per fonte, ora misura e giorno provvisorio»).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API in questo file: le misure sono fornite
 *   dal chiamante con fonte e istante di MISURA dichiarato
 *   (AAAA-MM-GGTHH:MM, ora reale della misura, distinta dall'istante
 *   di riferimento/sync); nessun istante viene letto dal sistema,
 *   presunto o inventato;
 * - una riga per OGNI fonte dichiarata, sempre, anche senza misure:
 *   fonte senza misure = NESSUN DATO dichiarato, mai un'ora o un
 *   valore inventati e mai nascosta dal riepilogo globale;
 * - per fonte conta solo la misura PIU' RECENTE per istante (a
 *   parita' di istante vince l'ultima occorrenza fornita,
 *   dichiarato); le misure con istante non reale o POSTERIORE
 *   all'istante di riferimento sono rifiuti conteggiati, mai usati
 *   e mai corretti all'indietro;
 * - soglie dichiarate in costanti: FRESCA entro
 *   [FRESHNESS_FRESH_MAX_MINUTES] minuti, RECENTE entro
 *   [FRESHNESS_RECENT_MAX_MINUTES] minuti, oltre = DATATA; l'eta'
 *   e' sempre mostrata come durata dall'ora di misura dichiarata;
 * - GIORNO PROVVISORIO: se la data della misura piu' recente di una
 *   fonte e' la stessa data dell'istante di riferimento, il giorno
 *   e' in corso e i suoi dati sono dichiarati PROVVISORI (il giorno
 *   non e' finito), mai presentati come definitivi; il riepilogo
 *   globale conta le fonti con giorno provvisorio;
 * - istante di riferimento non reale = stato non calcolabile
 *   dichiarato, mai sostituito con un «adesso» presunto.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Fonti dichiarate del riepilogo freschezza, in ordine stabile. */
enum class FreshnessSource(val label: String) {
    HEALTH_CONNECT("Health Connect"),
    ZEPP_BILANCIA("Zepp (bilancia)"),
    GOOGLE_HEALTH("Google Health lato server"),
    MANUALE("Inserimento manuale"),
}

/** Soglia dichiarata «fresca»: misura entro 6 ore dall'istante di riferimento. */
const val FRESHNESS_FRESH_MAX_MINUTES: Long = 360L

/** Soglia dichiarata «recente»: misura entro 24 ore; oltre e' «datata». */
const val FRESHNESS_RECENT_MAX_MINUTES: Long = 1440L

enum class FreshnessLevel(val label: String) {
    FRESH("Fresca"),
    RECENT("Recente"),
    STALE("Datata"),
    NO_DATA("Nessun dato"),
}

data class FreshnessRecord(
    val source: FreshnessSource,
    /** Istante di MISURA dichiarato, formato AAAA-MM-GGTHH:MM. */
    val measuredAt: String,
)

data class SourceFreshness(
    val source: FreshnessSource,
    /** Istante di misura piu' recente normalizzato; null = nessun dato dichiarato. */
    val latestMeasuredAt: String?,
    /** Eta' in minuti dall'ora di misura all'istante di riferimento; null = nessun dato. */
    val ageMinutes: Long?,
    val level: FreshnessLevel,
    /** Giorno della misura piu' recente = giorno di riferimento (in corso): dati provvisori. */
    val provisionalDay: Boolean,
    val statusText: String,
)

data class GlobalFreshnessState(
    /** Istante di riferimento normalizzato; null = non valido dichiarato, stato non calcolabile. */
    val referenceAt: String?,
    /** Una riga per ogni fonte dichiarata, in ordine dichiarato. */
    val sources: List<SourceFreshness>,
    /** Misure rifiutate: istante non reale o posteriore al riferimento, mai usate. */
    val rejectedRecords: Int,
    val freshSources: Int,
    val recentSources: Int,
    val staleSources: Int,
    val noDataSources: Int,
    /** Fonti la cui misura piu' recente cade nel giorno di riferimento (provvisorio). */
    val provisionalSources: Int,
    val statusText: String,
)

private val FRESHNESS_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")
        .withResolverStyle(java.time.format.ResolverStyle.STRICT)

private fun parseInstantOrNull(text: String?): LocalDateTime? {
    if (text.isNullOrBlank()) return null
    return runCatching { LocalDateTime.parse(text.trim(), FRESHNESS_FORMAT) }.getOrNull()
}

/** Testo eta' dichiarato dai soli minuti: minuti, ore+minuti o giorni+ore. */
fun formatFreshnessAge(ageMinutes: Long): String {
    val m = ageMinutes.coerceAtLeast(0)
    return when {
        m < 60 -> "$m min fa"
        m < 1440 -> "${m / 60} h e ${m % 60} min fa"
        else -> "${m / 1440} g e ${(m % 1440) / 60} h fa"
    }
}

/**
 * Freschezza globale dai soli record e dall'istante di riferimento
 * forniti dal chiamante.
 */
fun buildGlobalFreshnessState(
    records: List<FreshnessRecord>,
    referenceAt: String,
): GlobalFreshnessState {
    val ref = parseInstantOrNull(referenceAt)
        ?: return GlobalFreshnessState(
            referenceAt = null,
            sources = emptyList(),
            rejectedRecords = 0,
            freshSources = 0,
            recentSources = 0,
            staleSources = 0,
            noDataSources = 0,
            provisionalSources = 0,
            statusText = "Freschezza non calcolabile: istante di riferimento «$referenceAt» non valido " +
                "(serve AAAA-MM-GGTHH:MM, data e ora reali), mai sostituito con un adesso presunto",
        )

    var rejected = 0
    val latestBySource = LinkedHashMap<FreshnessSource, LocalDateTime>()
    for (r in records) {
        val at = parseInstantOrNull(r.measuredAt)
        when {
            at == null -> rejected++
            at.isAfter(ref) -> rejected++
            else -> {
                val prev = latestBySource[r.source]
                if (prev == null || !at.isBefore(prev)) latestBySource[r.source] = at
            }
        }
    }

    val sources = FreshnessSource.entries.map { source ->
        val latest = latestBySource[source]
        if (latest == null) {
            SourceFreshness(
                source = source,
                latestMeasuredAt = null,
                ageMinutes = null,
                level = FreshnessLevel.NO_DATA,
                provisionalDay = false,
                statusText = "${source.label}: nessun dato dichiarato, mai un'ora inventata",
            )
        } else {
            val age = Duration.between(latest, ref).toMinutes()
            val level = when {
                age <= FRESHNESS_FRESH_MAX_MINUTES -> FreshnessLevel.FRESH
                age <= FRESHNESS_RECENT_MAX_MINUTES -> FreshnessLevel.RECENT
                else -> FreshnessLevel.STALE
            }
            val provisional = latest.toLocalDate() == ref.toLocalDate()
            SourceFreshness(
                source = source,
                latestMeasuredAt = latest.format(FRESHNESS_FORMAT),
                ageMinutes = age,
                level = level,
                provisionalDay = provisional,
                statusText = "${source.label}: ultima misura ${latest.format(FRESHNESS_FORMAT)} " +
                    "(${formatFreshnessAge(age)}, ${level.label.lowercase()})" +
                    (if (provisional) "; giorno ${latest.toLocalDate()} provvisorio dichiarato: giorno in corso, dati non definitivi" else ""),
            )
        }
    }
    val fresh = sources.count { it.level == FreshnessLevel.FRESH }
    val recent = sources.count { it.level == FreshnessLevel.RECENT }
    val stale = sources.count { it.level == FreshnessLevel.STALE }
    val noData = sources.count { it.level == FreshnessLevel.NO_DATA }
    val provisional = sources.count { it.provisionalDay }
    return GlobalFreshnessState(
        referenceAt = ref.format(FRESHNESS_FORMAT),
        sources = sources,
        rejectedRecords = rejected,
        freshSources = fresh,
        recentSources = recent,
        staleSources = stale,
        noDataSources = noData,
        provisionalSources = provisional,
        statusText = "Freschezza al ${ref.format(FRESHNESS_FORMAT)}: $fresh fonti fresche, $recent recenti, " +
            "$stale datate, $noData senza dati dichiarate, $provisional con giorno provvisorio" +
            (if (rejected > 0) "; $rejected misure rifiutate e conteggiate, mai usate" else ""),
    )
}

// ---------- Schermata (passo 132): stato, operazioni dichiarate, store ----------

/** Istante dichiarato normalizzato AAAA-MM-GGTHH:MM; null = non reale, mai corretto. */
fun parseFreshnessInstant(raw: String?): String? =
    parseInstantOrNull(raw)?.format(FRESHNESS_FORMAT)

data class FreshnessUiState(
    /** Misure DICHIARATE in questa schermata e salvate in locale, in ordine di inserimento. */
    val records: List<FreshnessRecord>,
    /** Istante di riferimento dichiarato normalizzato; null = non impostato/valido dichiarato. */
    val referenceAt: String?,
    /** Freschezza globale derivata dai soli dati dichiarati. */
    val global: GlobalFreshnessState,
    /** Collegamento alle misure reali delle fonti (HC/Zepp/Fitbit/manuale): mai, per ora (dichiarato). */
    val realSourcesConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = global.statusText
}

/**
 * Stato schermata onesto: misure e riferimento sono quelli
 * DICHIARATI in questa schermata e salvati in locale; le misure
 * reali delle fonti NON sono ancora collegate a questa
 * schermata, quindi nessuna ora viene letta dal sistema e il
 * riferimento non viene mai sostituito con un «adesso» presunto.
 */
fun buildFreshnessUiState(
    records: List<FreshnessRecord>,
    referenceAtRaw: String?,
): FreshnessUiState {
    val referenceAt = parseFreshnessInstant(referenceAtRaw)
    return FreshnessUiState(
        records = records,
        referenceAt = referenceAt,
        global = buildGlobalFreshnessState(records, referenceAt ?: ""),
        realSourcesConnected = false,
    )
}

data class FreshnessRecordResult(
    val records: List<FreshnessRecord>,
    val reason: String?,
)

/**
 * Aggiunge una misura DICHIARATA: istante di misura reale
 * AAAA-MM-GGTHH:MM richiesto, altrimenti rifiuto dichiarato
 * (cosi' le misure persistite si rileggono sempre esatte).
 * Stessa fonte+istante gia' presente = rifiuto dichiarato, mai
 * un duplicato. La posteriorita' rispetto al riferimento NON e'
 * giudicata qui: la conta la freschezza globale come rifiuto.
 */
fun addFreshnessRecord(records: List<FreshnessRecord>, record: FreshnessRecord): FreshnessRecordResult {
    val at = parseFreshnessInstant(record.measuredAt)
        ?: return FreshnessRecordResult(records, "Istante di misura «${record.measuredAt}» non valido (serve AAAA-MM-GGTHH:MM, data e ora reali): misura rifiutata, mai corretta")
    val normalized = FreshnessRecord(record.source, at)
    if (records.any { it.source == normalized.source && it.measuredAt == normalized.measuredAt }) {
        return FreshnessRecordResult(records, "Misura di ${normalized.source.label} alle $at gia' presente nelle misure dichiarate: duplicato rifiutato")
    }
    return FreshnessRecordResult(records + normalized, null)
}

/** Rimuove una misura dichiarata per fonte+istante: assente = rifiuto dichiarato. */
fun removeFreshnessRecord(records: List<FreshnessRecord>, record: FreshnessRecord): FreshnessRecordResult {
    val at = parseFreshnessInstant(record.measuredAt) ?: record.measuredAt
    if (records.none { it.source == record.source && it.measuredAt == at }) {
        return FreshnessRecordResult(records, "Nessuna misura di ${record.source.label} alle $at nelle misure dichiarate: rimozione rifiutata")
    }
    return FreshnessRecordResult(records.filterNot { it.source == record.source && it.measuredAt == at }, null)
}

interface FreshnessStore {
    fun readRecordsRaw(): String?
    fun writeRecordsRaw(raw: String)
    fun readReferenceRaw(): String?
    fun writeReferenceRaw(raw: String)
}

/** Salvataggio: persiste misure dichiarate e istante di riferimento dichiarato. */
fun persistFreshnessData(
    store: FreshnessStore,
    records: List<FreshnessRecord>,
    referenceAt: String?,
    message: String = "Dati freschezza salvati su questo dispositivo",
): FreshnessUiState {
    store.writeRecordsRaw(serializeFreshnessRecords(records))
    store.writeReferenceRaw(referenceAt ?: "")
    return buildFreshnessUiState(records, referenceAt).copy(savedMessage = message)
}

// ---------- Persistenza tollerante (una riga per misura: FONTE|istante) ----------

fun serializeFreshnessRecords(records: List<FreshnessRecord>): String =
    records.joinToString("\n") { "${it.source.name}|${it.measuredAt}" }

fun parseFreshnessRecords(raw: String?): List<FreshnessRecord> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = ArrayList<FreshnessRecord>()
    for (line in raw.split("\n")) {
        val f = line.trim().split("|")
        if (f.size < 2) continue
        // Alias legacy: le misure dichiarate salvate col vecchio nome
        // FITBIT_SERVER (API Fitbit spenta il 2026-11-02) si rileggono
        // come Google Health, mai perse ne' duplicate (passo 239).
        val rawName = f[0].trim()
        val source = FreshnessSource.entries.firstOrNull { it.name == rawName }
            ?: if (rawName == "FITBIT_SERVER") FreshnessSource.GOOGLE_HEALTH else continue
        val at = parseInstantOrNull(f[1]) ?: continue
        out.add(FreshnessRecord(source, at.format(FRESHNESS_FORMAT)))
    }
    return out
}
