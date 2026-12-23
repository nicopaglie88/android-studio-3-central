package it.evoluzione.evo4.ui.evoluzione

import it.evoluzione.evo4.data.health.HcDayAggregate
import it.evoluzione.evo4.data.health.HealthConnectOrigin
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Logica pura dell'ALIMENTAZIONE REALE del ponte freschezza
 * (passo 380, fronte 7 — chiude il «non provato» del passo 378:
 * il ponte esisteva ma nessun giro reale lo alimentava).
 *
 * Converte gli esiti REALI dei giri di import in letture per
 * [buildRealFreshnessFeed]:
 * - Health Connect: l'istante di misura piu' recente letto dal
 *   lettore reale nella finestra importata (fine sessione sonno,
 *   ora pesata, ora SpO2/HRV: il lettore lo dichiara in
 *   HcDayAggregate.latestMeasuredAtIso); mai la data del giorno
 *   con un'ora inventata, mai l'istante dell'import;
 * - Zepp: SOLO se il pacchetto di origine della pesata e' un
 *   pacchetto Zepp verificato (HealthConnectOrigin.isZepp) e
 *   l'istante della pesata e' reale; origine non Zepp o istante
 *   assente = nessuna lettura Zepp, mai attribuita a fantasia;
 * - Google Health: latestFetchedAtIso dell'ultimo giro grezzi OK
 *   e' l'istante REALE in cui il fetcher ha archiviato i grezzi;
 *   l'origine lo dichiara per quello che e' («ultima
 *   sincronizzazione archivio grezzi»), non un'ora di misura.
 *
 * Conversione: gli istanti ISO (Z o offset) sono convertiti nel
 * formato freschezza AAAA-MM-GGTHH:MM nel fuso dichiarato
 * Europe/Rome (fuso del dispositivo di Nicola); un istante non
 * parsabile e' una conversione RIFIUTATA e conteggiata, mai
 * corretta ne' sostituita. Nessuna rete, nessun Android API.
 */

val FRESHNESS_FEED_ZONE: ZoneId = ZoneId.of("Europe/Rome")

private val FEED_FORMAT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")

/** Istante ISO (Z/offset) -> istante Java, null se non parsabile. */
fun parseFeedInstant(iso: String?): Instant? {
    val text = iso?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return runCatching { Instant.parse(text) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(text).toInstant() }.getOrNull()
}

/** Istante ISO -> formato freschezza nel fuso dichiarato; null = rifiutato. */
fun feedInstantToFreshnessLocal(iso: String?): String? {
    val instant = parseFeedInstant(iso) ?: return null
    return FEED_FORMAT.format(instant.atZone(FRESHNESS_FEED_ZONE))
}

data class FreshnessAutoFeed(
    /** Letture reali pronte per il ponte freschezza, in ordine HC, Zepp, Google Health. */
    val readings: List<RealSourceReading>,
    /** Conversioni rifiutate: istanti presenti ma non parsabili, conteggiati e dichiarati. */
    val rejectedConversions: Int,
    /** Fonti per cui un giro reale non ha prodotto nessun istante: dichiarate, mai inventate. */
    val sourcesWithoutInstant: List<FreshnessSource>,
)

/**
 * Costruisce le letture reali dai giri completati: [hcDays] sono
 * gli aggregati REALI dell'ultima finestra Health Connect letta
 * (vuoti = nessun giro HC in questa sessione) e
 * [ghLatestFetchedAtIso] l'ultimo fetched_at dell'ultimo giro
 * grezzi OK (null = nessun giro grezzi OK in questa sessione).
 */
fun buildFreshnessAutoFeed(
    hcDays: List<HcDayAggregate>,
    ghLatestFetchedAtIso: String?,
): FreshnessAutoFeed {
    var rejected = 0
    val readings = ArrayList<RealSourceReading>()
    val without = ArrayList<FreshnessSource>()

    // Health Connect: istante di misura piu' recente della finestra.
    val hcLatestIso = hcDays.mapNotNull { it.latestMeasuredAtIso }
        .maxByOrNull { parseFeedInstant(it) ?: Instant.MIN }
    if (hcDays.isEmpty()) {
        without.add(FreshnessSource.HEALTH_CONNECT)
    } else if (hcLatestIso == null) {
        without.add(FreshnessSource.HEALTH_CONNECT)
    } else {
        val local = feedInstantToFreshnessLocal(hcLatestIso)
        if (local == null) { rejected++; without.add(FreshnessSource.HEALTH_CONNECT) }
        else readings.add(RealSourceReading(
            FreshnessSource.HEALTH_CONNECT, local,
            "ultima misura Health Connect letta nell'import (istante reale del record)"))
    }

    // Zepp: solo pesate con pacchetto di origine Zepp verificato.
    val zeppDays = hcDays.filter {
        HealthConnectOrigin.isZepp(it.weightOriginPackage) && it.weightMeasuredAtIso != null
    }
    val zeppLatestIso = zeppDays.mapNotNull { it.weightMeasuredAtIso }
        .maxByOrNull { parseFeedInstant(it) ?: Instant.MIN }
    if (zeppLatestIso == null) {
        without.add(FreshnessSource.ZEPP_BILANCIA)
    } else {
        val local = feedInstantToFreshnessLocal(zeppLatestIso)
        if (local == null) { rejected++; without.add(FreshnessSource.ZEPP_BILANCIA) }
        else readings.add(RealSourceReading(
            FreshnessSource.ZEPP_BILANCIA, local,
            "ultima pesata Zepp via Health Connect (pacchetto di origine verificato)"))
    }

    // Google Health: fetched_at reale dell'archivio grezzi.
    if (ghLatestFetchedAtIso == null) {
        without.add(FreshnessSource.GOOGLE_HEALTH)
    } else {
        val local = feedInstantToFreshnessLocal(ghLatestFetchedAtIso)
        if (local == null) { rejected++; without.add(FreshnessSource.GOOGLE_HEALTH) }
        else readings.add(RealSourceReading(
            FreshnessSource.GOOGLE_HEALTH, local,
            "ultima sincronizzazione archivio grezzi Google Health (fetched_at del fetcher)"))
    }

    return FreshnessAutoFeed(readings, rejected, without)
}

/** Testo onesto dell'alimentazione automatica, per i rapporti e la schermata. */
fun freshnessAutoFeedText(feed: FreshnessAutoFeed): String =
    if (feed.readings.isEmpty()) {
        "Alimentazione reale freschezza: nessuna lettura dai giri di questa sessione " +
            "(fonti senza istante: ${feed.sourcesWithoutInstant.joinToString { it.label }}); " +
            "la freschezza resta sulle misure dichiarate, dichiarato"
    } else {
        "Alimentazione reale freschezza: ${feed.readings.size} letture dai giri reali " +
            "(${feed.readings.joinToString { it.source.label }})" +
            (if (feed.rejectedConversions > 0) ", ${feed.rejectedConversions} conversioni rifiutate e conteggiate" else "") +
            (if (feed.sourcesWithoutInstant.isNotEmpty())
                "; senza istante reale: ${feed.sourcesWithoutInstant.joinToString { it.label }}, dichiarate" else "")
    }
