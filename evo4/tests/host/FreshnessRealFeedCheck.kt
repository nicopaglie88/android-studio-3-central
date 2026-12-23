import it.evoluzione.evo4.ui.evoluzione.*

fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    val ref = "2026-12-23T12:00"
    // Feed reale completo: 3 fonti, origini dichiarate
    val feed = buildRealFreshnessFeed(listOf(
        RealSourceReading(FreshnessSource.HEALTH_CONNECT, "2026-12-23T11:30", "ultimo import Health Connect"),
        RealSourceReading(FreshnessSource.ZEPP_BILANCIA, "2026-12-23T07:15", "ultima pesata Zepp via Health Connect"),
        RealSourceReading(FreshnessSource.GOOGLE_HEALTH, "2026-12-22T23:50", "ultimo record Google Health lato server"),
    ), ref)
    check(feed.records.size == 3, "3 record reali attesi, trovati ${feed.records.size}")
    check(feed.rejectedReadings == 0, "nessun rifiuto atteso")
    check(feed.uiState.realSourcesConnected, "fonti reali collegate con letture valide")
    check(feed.uiState.global.freshSources == 2, "HC e Zepp fresche entro 6h, trovate ${feed.uiState.global.freshSources}")
    check(feed.uiState.global.recentSources == 1, "Google Health recente entro 24h")
    check(feed.uiState.global.noDataSources == 1, "Manuale senza dati dichiarato")
    check(feed.origins["HEALTH_CONNECT|2026-12-23T11:30"] == "ultimo import Health Connect", "origine HC conservata")
    check(realFeedConnectionText(feed.uiState).contains("COLLEGATE"), "testo collegamento reale onesto")

    // Rifiuti del ponte: istante non reale, origine vuota, duplicato
    val dirty = buildRealFreshnessFeed(listOf(
        RealSourceReading(FreshnessSource.HEALTH_CONNECT, "23/12/2026 11:30", "import HC"),
        RealSourceReading(FreshnessSource.ZEPP_BILANCIA, "2026-12-23T07:15", "  "),
        RealSourceReading(FreshnessSource.GOOGLE_HEALTH, "2026-12-23T10:00", "record GH"),
        RealSourceReading(FreshnessSource.GOOGLE_HEALTH, "2026-12-23T10:00", "record GH ripetuto"),
    ), ref)
    check(dirty.records.size == 1, "solo 1 record valido atteso, trovati ${dirty.records.size}")
    check(dirty.rejectedReadings == 3, "3 rifiuti ponte attesi, trovati ${dirty.rejectedReadings}")
    check(dirty.uiState.global.rejectedRecords == 3, "rifiuti ponte sommati nel globale")

    // Istante posteriore al riferimento: rifiutato dalla freschezza globale, sommato
    val future = buildRealFreshnessFeed(listOf(
        RealSourceReading(FreshnessSource.HEALTH_CONNECT, "2026-12-23T13:00", "import HC"),
    ), ref)
    check(future.uiState.global.rejectedRecords == 1, "posteriore conteggiato nel globale")
    check(future.uiState.global.noDataSources == 4, "posteriore mai usato: tutte le fonti senza dati")

    // Zero letture valide: collegamento reale NON dichiarato
    val empty = buildRealFreshnessFeed(emptyList(), ref)
    check(!empty.uiState.realSourcesConnected, "zero letture = fonti reali non collegate")
    check(empty.uiState.global.statusText.contains("non collegate"), "stato onesto senza letture")
    check(!realFeedConnectionText(empty.uiState).contains("COLLEGATE a questa"), "testo non collegato onesto")

    // Riferimento non valido: non calcolabile anche col ponte, mai un adesso presunto
    val noRef = buildRealFreshnessFeed(listOf(
        RealSourceReading(FreshnessSource.HEALTH_CONNECT, "2026-12-23T11:30", "import HC"),
    ), "adesso")
    check(noRef.uiState.global.referenceAt == null, "riferimento invalido dichiarato")
    check(noRef.uiState.global.sources.isEmpty(), "senza riferimento valido nessuno stato calcolato")

    println("FreshnessRealFeedCheck OK")
}
