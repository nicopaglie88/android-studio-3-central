import it.evoluzione.evo4.ui.evoluzione.FRESHNESS_FRESH_MAX_MINUTES
import it.evoluzione.evo4.ui.evoluzione.FRESHNESS_RECENT_MAX_MINUTES
import it.evoluzione.evo4.ui.evoluzione.FreshnessLevel
import it.evoluzione.evo4.ui.evoluzione.FreshnessRecord
import it.evoluzione.evo4.ui.evoluzione.FreshnessSource
import it.evoluzione.evo4.ui.evoluzione.FreshnessStore
import it.evoluzione.evo4.ui.evoluzione.addFreshnessRecord
import it.evoluzione.evo4.ui.evoluzione.buildFreshnessUiState
import it.evoluzione.evo4.ui.evoluzione.buildGlobalFreshnessState
import it.evoluzione.evo4.ui.evoluzione.formatFreshnessAge
import it.evoluzione.evo4.ui.evoluzione.parseFreshnessInstant
import it.evoluzione.evo4.ui.evoluzione.parseFreshnessRecords
import it.evoluzione.evo4.ui.evoluzione.persistFreshnessData
import it.evoluzione.evo4.ui.evoluzione.removeFreshnessRecord
import it.evoluzione.evo4.ui.evoluzione.serializeFreshnessRecords

/**
 * Verifica host Freschezza globale per fonte (P1-22 da mappa
 * checklist R230): una riga per ogni fonte dichiarata anche senza
 * dati, ora di misura dichiarata distinta dal riferimento, soglie
 * dichiarate fresca/recente/datata, giorno provvisorio dichiarato
 * mai definitivo, misure non reali o future rifiutate e conteggiate.
 */
fun main() {
    check(FRESHNESS_FRESH_MAX_MINUTES == 360L && FRESHNESS_RECENT_MAX_MINUTES == 1440L) { "soglie dichiarate 6h/24h" }
    check(formatFreshnessAge(45) == "45 min fa" && formatFreshnessAge(125) == "2 h e 5 min fa" && formatFreshnessAge(1560) == "1 g e 2 h fa") { "testo eta' dichiarato: ${formatFreshnessAge(1560)}" }

    val ref = "2026-12-20T12:00"
    val records = listOf(
        FreshnessRecord(FreshnessSource.HEALTH_CONNECT, "2026-12-20T09:00"), // 3h: fresca, giorno provvisorio
        FreshnessRecord(FreshnessSource.HEALTH_CONNECT, "2026-12-20T08:00"), // piu' vecchia: non vince
        FreshnessRecord(FreshnessSource.ZEPP_BILANCIA, "2026-12-19T08:00"), // 28h: datata, non provvisoria
        FreshnessRecord(FreshnessSource.FITBIT_SERVER, "2026-12-19T20:00"), // 16h: recente
        FreshnessRecord(FreshnessSource.MANUALE, "2026-12-20T13:00"), // futura vs riferimento: rifiutata
        FreshnessRecord(FreshnessSource.MANUALE, "2026-02-30T10:00"), // istante irreale: rifiutato
    )
    val s = buildGlobalFreshnessState(records, ref)
    check(s.referenceAt == ref && s.sources.size == 4 && s.sources.map { it.source } == FreshnessSource.entries) { "una riga per ogni fonte dichiarata in ordine: ${s.sources}" }
    check(s.rejectedRecords == 2) { "future e irreali rifiutate e conteggiate: $s" }
    val hc = s.sources.first { it.source == FreshnessSource.HEALTH_CONNECT }
    check(hc.latestMeasuredAt == "2026-12-20T09:00" && hc.ageMinutes == 180L && hc.level == FreshnessLevel.FRESH && hc.provisionalDay) { "HC: vince la misura piu' recente, fresca e giorno provvisorio dichiarato: $hc" }
    check(hc.statusText.contains("provvisorio dichiarato") && hc.statusText.contains("3 h e 0 min fa")) { "HC testo con ora misura ed eta': ${hc.statusText}" }
    val zepp = s.sources.first { it.source == FreshnessSource.ZEPP_BILANCIA }
    check(zepp.level == FreshnessLevel.STALE && !zepp.provisionalDay && zepp.ageMinutes == 1680L) { "Zepp datata oltre 24h, giorno non provvisorio: $zepp" }
    val fitbit = s.sources.first { it.source == FreshnessSource.FITBIT_SERVER }
    check(fitbit.level == FreshnessLevel.RECENT && !fitbit.provisionalDay) { "Fitbit recente entro 24h: $fitbit" }
    val manual = s.sources.first { it.source == FreshnessSource.MANUALE }
    check(manual.level == FreshnessLevel.NO_DATA && manual.latestMeasuredAt == null && manual.statusText.contains("mai un'ora inventata")) { "Manuale: solo rifiuti = nessun dato dichiarato, mai inventato: $manual" }
    check(s.freshSources == 1 && s.recentSources == 1 && s.staleSources == 1 && s.noDataSources == 1 && s.provisionalSources == 1) { "conteggi globali onesti: $s" }
    check(s.statusText.contains("1 con giorno provvisorio") && s.statusText.contains("2 misure rifiutate")) { "riepilogo globale dichiarato: ${s.statusText}" }

    val empty = buildGlobalFreshnessState(emptyList(), ref)
    check(empty.noDataSources == 4 && empty.sources.all { it.level == FreshnessLevel.NO_DATA }) { "vuoto onesto: 4 fonti senza dati dichiarate, mai nascoste" }
    val badRef = buildGlobalFreshnessState(records, "2026-02-30T12:00")
    check(badRef.referenceAt == null && badRef.sources.isEmpty() && badRef.statusText.contains("mai sostituito")) { "riferimento irreale rifiutato, mai corretto: ${badRef.statusText}" }
    val tie = buildGlobalFreshnessState(
        listOf(
            FreshnessRecord(FreshnessSource.HEALTH_CONNECT, "2026-12-20T09:00"),
            FreshnessRecord(FreshnessSource.HEALTH_CONNECT, "2026-12-20T09:00"),
        ), ref)
    check(tie.sources.first().latestMeasuredAt == "2026-12-20T09:00" && tie.rejectedRecords == 0) { "parita' di istante: ultima occorrenza, nessun rifiuto" }

    // Persistenza roundtrip/tollerante
    val valid = listOf(records[0], records[2])
    check(parseFreshnessRecords(serializeFreshnessRecords(valid)) == valid) { "roundtrip esatto" }
    check(parseFreshnessRecords(null).isEmpty() && parseFreshnessRecords("").isEmpty()) { "parse vuoto onesto" }
    check(parseFreshnessRecords("FONTE_IGNOTA|2026-12-20T09:00\nHEALTH_CONNECT|2026-02-30T09:00\nriga-corrotta\nZEPP_BILANCIA|2026-12-19T08:00") ==
        listOf(FreshnessRecord(FreshnessSource.ZEPP_BILANCIA, "2026-12-19T08:00"))) { "parse tollerante: sconosciute/irreali/corrotte saltate" }

    println("FreshnessCheck OK: una riga per fonte dichiarata anche senza dati e mai un'ora inventata, ora di misura distinta dal riferimento con soglie dichiarate fresca/recente/datata, giorno provvisorio dichiarato e mai definitivo, misure future o irreali rifiutate e conteggiate, persistenza roundtrip/tollerante")

    // ---------- Schermata (passo 132): stato, operazioni dichiarate, store ----------
    check(parseFreshnessInstant("2026-12-20T09:00") == "2026-12-20T09:00" && parseFreshnessInstant("2026-02-30T09:00") == null && parseFreshnessInstant("") == null && parseFreshnessInstant(null) == null) { "parse istante: solo reali normalizzati, mai corretti" }

    val ui = buildFreshnessUiState(records, ref)
    check(ui.referenceAt == ref && !ui.realSourcesConnected && ui.global.sources.size == 4 && ui.records == records) { "stato schermata dai soli dati dichiarati, fonti reali dichiarate non collegate: $ui" }
    val uiBad = buildFreshnessUiState(records, "2026-02-30T12:00")
    check(uiBad.referenceAt == null && uiBad.global.sources.isEmpty() && uiBad.statusText.contains("mai sostituito")) { "riferimento irreale in schermata: non calcolabile dichiarato: ${uiBad.statusText}" }
    val uiNone = buildFreshnessUiState(emptyList(), null)
    check(uiNone.referenceAt == null && uiNone.global.noDataSources == 0 && uiNone.records.isEmpty()) { "stato vuoto onesto senza riferimento dichiarato" }

    val addOk = addFreshnessRecord(emptyList(), FreshnessRecord(FreshnessSource.HEALTH_CONNECT, "2026-12-20T09:00"))
    check(addOk.reason == null && addOk.records.size == 1) { "aggiunta misura dichiarata valida: $addOk" }
    val addBad = addFreshnessRecord(addOk.records, FreshnessRecord(FreshnessSource.ZEPP_BILANCIA, "2026-02-30T09:00"))
    check(addBad.reason != null && addBad.records == addOk.records) { "istante irreale rifiutato senza modifiche: ${addBad.reason}" }
    val addDup = addFreshnessRecord(addOk.records, FreshnessRecord(FreshnessSource.HEALTH_CONNECT, "2026-12-20T09:00"))
    check(addDup.reason != null && addDup.records == addOk.records) { "duplicato fonte+istante rifiutato: ${addDup.reason}" }
    val remOk = removeFreshnessRecord(addOk.records, FreshnessRecord(FreshnessSource.HEALTH_CONNECT, "2026-12-20T09:00"))
    check(remOk.reason == null && remOk.records.isEmpty()) { "rimozione misura dichiarata presente: $remOk" }
    val remBad = removeFreshnessRecord(addOk.records, FreshnessRecord(FreshnessSource.FITBIT_SERVER, "2026-12-20T09:00"))
    check(remBad.reason != null && remBad.records == addOk.records) { "rimozione assente rifiutata: ${remBad.reason}" }

    var storedRecords: String? = null
    var storedReference: String? = null
    val store = object : FreshnessStore {
        override fun readRecordsRaw(): String? = storedRecords
        override fun writeRecordsRaw(raw: String) { storedRecords = raw }
        override fun readReferenceRaw(): String? = storedReference
        override fun writeReferenceRaw(raw: String) { storedReference = raw }
    }
    val persisted = persistFreshnessData(store, valid, ref, "salvato")
    check(persisted.savedMessage == "salvato" && parseFreshnessRecords(storedRecords) == valid && parseFreshnessInstant(storedReference) == ref) { "store: rilettura esatta di misure e riferimento dichiarati" }
    val reloaded = buildFreshnessUiState(parseFreshnessRecords(storedRecords), parseFreshnessInstant(storedReference))
    check(reloaded.global.freshSources == 1 && reloaded.global.staleSources == 1) { "stato ricostruito dallo store coerente: ${reloaded.statusText}" }

    println("FreshnessCheck OK (schermata): stato con freschezza derivata dai soli dati dichiarati e fonti reali dichiarate non collegate, riferimento solo reale e mai un adesso presunto, aggiunta con duplicato rifiutato e rimozione con assente rifiutato, salvataggio via store con rilettura esatta di misure e riferimento")
}
