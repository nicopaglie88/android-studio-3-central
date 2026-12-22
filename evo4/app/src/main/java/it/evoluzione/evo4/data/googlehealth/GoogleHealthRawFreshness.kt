package it.evoluzione.evo4.data.googlehealth

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime

/**
 * Freschezza dell'archivio grezzi (passo 252, logica pura): dato
 * l'ultimo fetched_at letto dai grezzi (passo 250) e un istante di
 * riferimento dichiarato dal chiamante, classifica quanto l'archivio
 * e' recente. Nessun orologio interno: il riferimento arriva da
 * fuori, cosi' il risultato e' riproducibile e testabile.
 *
 * Onesta':
 * - fetched_at assente o non parsabile = UNKNOWN, mai «fresco»;
 * - fetched_at nel futuro rispetto al riferimento = FUTURE_DECLARED
 *   (orologi non allineati), mai fresco in silenzio;
 * - soglie dichiarate: fresco entro 24h, stale entro 7 giorni,
 *   molto stale oltre; sono soglie di lettura, non garanzie sul
 *   fetcher (che resta acceso/spento secondo il suo stato reale).
 */
enum class GoogleHealthRawFreshnessStatus { UNKNOWN, FUTURE_DECLARED, FRESH, STALE, VERY_STALE }

data class GoogleHealthRawFreshness(
    val status: GoogleHealthRawFreshnessStatus,
    val age: Duration?,
    val latestFetchedAtIso: String?,
)

object GoogleHealthRawFreshnessLogic {
    val FRESH_LIMIT: Duration = Duration.ofHours(24)
    val STALE_LIMIT: Duration = Duration.ofDays(7)

    /** Parsa un istante ISO con Z o offset; null se non parsabile. */
    fun parseInstant(iso: String?): Instant? {
        val text = iso?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Instant.parse(text) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toInstant() }.getOrNull()
    }

    fun evaluate(latestFetchedAtIso: String?, referenceIso: String?): GoogleHealthRawFreshness {
        val latest = parseInstant(latestFetchedAtIso)
        val reference = parseInstant(referenceIso)
        if (latest == null || reference == null) {
            return GoogleHealthRawFreshness(GoogleHealthRawFreshnessStatus.UNKNOWN, null, latestFetchedAtIso)
        }
        val age = Duration.between(latest, reference)
        val status = when {
            age.isNegative -> GoogleHealthRawFreshnessStatus.FUTURE_DECLARED
            age <= FRESH_LIMIT -> GoogleHealthRawFreshnessStatus.FRESH
            age <= STALE_LIMIT -> GoogleHealthRawFreshnessStatus.STALE
            else -> GoogleHealthRawFreshnessStatus.VERY_STALE
        }
        return GoogleHealthRawFreshness(status, age, latestFetchedAtIso)
    }

    fun evaluate(build: GoogleHealthRawImportBuild, referenceIso: String?): GoogleHealthRawFreshness =
        evaluate(build.latestFetchedAtIso, referenceIso)

    /** Testo compatto per il riepilogo Evoluzione; UNKNOWN dichiarato, mai omesso in silenzio quando richiesto. */
    fun freshnessText(build: GoogleHealthRawImportBuild, referenceIso: String?): String {
        val f = evaluate(build, referenceIso)
        return when (f.status) {
            GoogleHealthRawFreshnessStatus.UNKNOWN ->
                "freschezza archivio grezzi: non determinabile (ultima sincronizzazione assente o non leggibile)"
            GoogleHealthRawFreshnessStatus.FUTURE_DECLARED ->
                "freschezza archivio grezzi: ultima sincronizzazione ${f.latestFetchedAtIso} successiva al riferimento (orologi non allineati, dichiarato)"
            GoogleHealthRawFreshnessStatus.FRESH ->
                "freschezza archivio grezzi: fresco (ultima sincronizzazione ${f.latestFetchedAtIso}, eta' ${f.age})"
            GoogleHealthRawFreshnessStatus.STALE ->
                "freschezza archivio grezzi: non recente (ultima sincronizzazione ${f.latestFetchedAtIso}, eta' ${f.age})"
            GoogleHealthRawFreshnessStatus.VERY_STALE ->
                "freschezza archivio grezzi: molto datato (ultima sincronizzazione ${f.latestFetchedAtIso}, eta' ${f.age})"
        }
    }
}
