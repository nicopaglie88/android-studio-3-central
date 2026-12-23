import it.evoluzione.evo4.data.health.HcDayAggregate
import it.evoluzione.evo4.ui.evoluzione.*

fun check380(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // Conversione istanti: Z e offset -> Europe/Rome (CET = UTC+1 a dicembre)
    check380(feedInstantToFreshnessLocal("2026-12-23T10:30:00Z") == "2026-12-23T11:30", "Z convertito in ora locale dichiarata")
    check380(feedInstantToFreshnessLocal("2026-12-23T12:05:00+02:00") == "2026-12-23T11:05", "offset convertito in ora locale dichiarata")
    check380(feedInstantToFreshnessLocal("non-un-istante") == null, "istante non parsabile rifiutato")
    check380(feedInstantToFreshnessLocal(null) == null, "istante assente rifiutato")
    check380(feedInstantToFreshnessLocal("  ") == null, "istante vuoto rifiutato")

    // Giro completo: HC con istante reale, pesata Zepp verificata, grezzi GH
    val days = listOf(
        HcDayAggregate(recordDate = "2026-12-22", steps = 9000,
            latestMeasuredAtIso = "2026-12-22T21:00:00Z"),
        HcDayAggregate(recordDate = "2026-12-23", steps = 3000, weightKg = 89.1,
            weightOriginPackage = "com.huami.watch.hmwatchmanager",
            latestMeasuredAtIso = "2026-12-23T06:15:00Z",
            weightMeasuredAtIso = "2026-12-23T06:15:00Z"),
    )
    val feed = buildFreshnessAutoFeed(days, "2026-12-23T10:50:00Z")
    check380(feed.readings.size == 3, "3 letture reali attese, trovate ${feed.readings.size}: ${feed.readings}")
    check380(feed.readings[0].source == FreshnessSource.HEALTH_CONNECT && feed.readings[0].measuredAt == "2026-12-23T07:15",
        "HC = istante reale piu' recente della finestra, trovato ${feed.readings.getOrNull(0)}")
    check380(feed.readings[1].source == FreshnessSource.ZEPP_BILANCIA && feed.readings[1].measuredAt == "2026-12-23T07:15",
        "Zepp dalla pesata con pacchetto verificato")
    check380(feed.readings[2].source == FreshnessSource.GOOGLE_HEALTH && feed.readings[2].measuredAt == "2026-12-23T11:50",
        "GH dal fetched_at reale, trovato ${feed.readings.getOrNull(2)}")
    check380(feed.rejectedConversions == 0, "nessuna conversione rifiutata attesa")
    check380(feed.sourcesWithoutInstant.isEmpty(), "nessuna fonte senza istante attesa")
    check380(freshnessAutoFeedText(feed).contains("3 letture dai giri reali"), "testo alimentazione onesto")

    // Il feed entra nel ponte 378 e collega le fonti reali
    val bridged = buildRealFreshnessFeed(feed.readings, "2026-12-23T12:00")
    check380(bridged.uiState.realSourcesConnected, "ponte collegato dalle letture automatiche")
    check380(bridged.uiState.global.freshSources == 3, "tre fonti fresche entro 6h, trovate ${bridged.uiState.global.freshSources}")

    // Pesata NON Zepp (Mi Fitness): nessuna lettura Zepp, mai attribuita
    val notZepp = buildFreshnessAutoFeed(listOf(
        HcDayAggregate(recordDate = "2026-12-23", weightKg = 89.0,
            weightOriginPackage = "com.xiaomi.wearable",
            latestMeasuredAtIso = "2026-12-23T06:00:00Z",
            weightMeasuredAtIso = "2026-12-23T06:00:00Z"),
    ), null)
    check380(notZepp.readings.size == 1 && notZepp.readings[0].source == FreshnessSource.HEALTH_CONNECT,
        "solo HC con origine peso non Zepp")
    check380(notZepp.sourcesWithoutInstant.contains(FreshnessSource.ZEPP_BILANCIA), "Zepp senza istante dichiarata")
    check380(notZepp.sourcesWithoutInstant.contains(FreshnessSource.GOOGLE_HEALTH), "GH senza giro dichiarata")

    // Nessun giro reale: zero letture, tutto dichiarato
    val empty = buildFreshnessAutoFeed(emptyList(), null)
    check380(empty.readings.isEmpty(), "nessun giro = nessuna lettura inventata")
    check380(empty.sourcesWithoutInstant.size == 3, "tre fonti senza istante dichiarate")
    check380(freshnessAutoFeedText(empty).contains("nessuna lettura"), "testo vuoto onesto")

    // Istanti presenti ma non parsabili: conversioni rifiutate e conteggiate
    val dirty = buildFreshnessAutoFeed(listOf(
        HcDayAggregate(recordDate = "2026-12-23", latestMeasuredAtIso = "ieri sera"),
    ), "boh")
    check380(dirty.readings.isEmpty(), "istanti non parsabili mai usati")
    check380(dirty.rejectedConversions == 2, "2 conversioni rifiutate attese, trovate ${dirty.rejectedConversions}")

    // Giorno HC senza istante reale (solo data): nessuna lettura HC
    val dateOnly = buildFreshnessAutoFeed(listOf(
        HcDayAggregate(recordDate = "2026-12-23", steps = 100),
    ), null)
    check380(dateOnly.readings.isEmpty(), "data senza ora reale = nessuna lettura, mai un'ora inventata")

    println("FreshnessAutoFeedCheck OK")
}
