import it.evoluzione.evo4.ui.statosync.DeclaredSyncEvent
import it.evoluzione.evo4.ui.statosync.SyncOutcome
import it.evoluzione.evo4.ui.statosync.SyncSourcesSpec
import it.evoluzione.evo4.ui.statosync.SyncStatusStore
import it.evoluzione.evo4.ui.statosync.addDeclaredSyncEvent
import it.evoluzione.evo4.ui.statosync.buildSyncStatusUiState
import it.evoluzione.evo4.ui.statosync.buildUnifiedSyncState
import it.evoluzione.evo4.ui.statosync.parseReferenceNowMillis
import it.evoluzione.evo4.ui.statosync.parseSyncEvents
import it.evoluzione.evo4.ui.statosync.persistSyncStatusData
import it.evoluzione.evo4.ui.statosync.removeDeclaredSyncEvent
import it.evoluzione.evo4.ui.statosync.serializeSyncEvents

fun main() {
    check(SyncSourcesSpec.size == 5 && SyncSourcesSpec.map { it.id }.distinct().size == 5) { "struttura: 5 fonti sync a id univoci" }
    val now = 1_000_000L
    val fullEvents = listOf(
        DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 900_000L, records = 12),
        DeclaredSyncEvent("health_connect", SyncOutcome.SUCCESS, 800_000L),
        DeclaredSyncEvent("health_connect", SyncOutcome.FAILURE, 700_000L, errorCode = "HC_OFF", errorMessage = "Health Connect non disponibile"),
        DeclaredSyncEvent("zepp_health_connect", SyncOutcome.SUCCESS, 750_000L),
        DeclaredSyncEvent("google_health", SyncOutcome.SUCCESS, 850_000L),
        DeclaredSyncEvent("drive_backup", SyncOutcome.SUCCESS, 600_000L),
    )
    val full = buildUnifiedSyncState(fullEvents, now)
    check(full.complete && !full.syncEngineConnected) { "scenario completo: ${full.statusText}" }
    check(full.lastSuccessAtMillis == 900_000L && full.lastSuccessSourceId == "supabase") { "ultimo successo unico = il piu' recente dichiarato tra tutte le fonti" }
    check(full.totalSuccesses == 5 && full.totalFailures == 1) { "conteggi dichiarati esatti" }
    check(full.latestError != null && full.latestError!!.sourceId == "health_connect" && full.latestError.completeDiagnostic) { "diagnostica dall'errore dichiarato piu' recente, completa solo con codice e messaggio dichiarati" }
    check(full.sources.first { it.spec.id == "health_connect" }.lastSuccessAtMillis == 800_000L) { "errore piu' vecchio del successo non nega la completezza della fonte" }

    val mixed = buildUnifiedSyncState(fullEvents + listOf(
        DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 900_000L, records = 99),
        DeclaredSyncEvent("sconosciuta", SyncOutcome.SUCCESS, 990_000L),
        DeclaredSyncEvent("google_health", SyncOutcome.SUCCESS, 1_100_000L),
        DeclaredSyncEvent("google_health", SyncOutcome.FAILURE, 950_000L, errorMessage = "token scaduto"),
    ), now)
    check(!mixed.complete && mixed.duplicateEvents == 1 && mixed.unknownSourceEvents == 1 && mixed.invalidTimeEvents == 1) { "misto: duplicato/sconosciuto/futuro conteggiati: ${mixed.statusText}" }
    check(mixed.lastSuccessAtMillis == 900_000L && mixed.lastSuccessSourceId == "supabase") { "misto: eventi rifiutati mai contano per l'ultimo successo (futuro 1_100_000 mai accettato)" }
    check(mixed.latestError != null && mixed.latestError!!.atMillis == 950_000L && !mixed.latestError.completeDiagnostic && mixed.latestError.errorCode == null) { "misto: errore senza codice = diagnostica incompleta dichiarata, mai completata" }
    check(mixed.sources.first { it.spec.id == "google_health" }.statusText.contains("errore piu' recente alle")) { "misto: fonte con errore piu' recente del successo dichiarata" }

    val empty = buildUnifiedSyncState(emptyList(), now)
    check(!empty.complete && empty.lastSuccessAtMillis == null && empty.latestError == null && empty.sources.all { it.lastSuccessAtMillis == null }) { "vuoto onesto: ${empty.statusText}" }
    check(empty.statusText.contains("nessun aggiornamento riuscito finora")) { "vuoto: ultimo successo mai presunto" }
    val onlyFailures = buildUnifiedSyncState(listOf(DeclaredSyncEvent("supabase", SyncOutcome.FAILURE, 500_000L, errorCode = "NET", errorMessage = "offline")), now)
    check(onlyFailures.lastSuccessAtMillis == null && onlyFailures.totalSuccesses == 0 && onlyFailures.latestError!!.completeDiagnostic) { "solo errori: nessun successo presunto dai tentativi" }
    val zeroTime = buildUnifiedSyncState(listOf(DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 0L)), now)
    check(zeroTime.invalidTimeEvents == 1 && zeroTime.lastSuccessAtMillis == null) { "istante zero rifiutato, mai corretto" }

    check(parseSyncEvents(serializeSyncEvents(fullEvents)) == fullEvents) { "roundtrip eventi esatto" }
    check(parseSyncEvents("Rotto|x|1\nsupabase|SUCCESS|900000|||12\nsconosciuta|SUCCESS|1|||\nsupabase|BOH|2|||\nsupabase|SUCCESS|-5|||\nsupabase|FAILURE|950000|AUTH||-3") ==
        listOf(
            DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 900_000L, records = 12),
            DeclaredSyncEvent("supabase", SyncOutcome.FAILURE, 950_000L, errorCode = "AUTH"),
        )) { "parse tollerante: corrotti/sconosciuti/esiti ignoti/istanti non positivi saltati, conteggio negativo lasciato non dichiarato, mai corretti" }
    check(parseSyncEvents(null).isEmpty() && parseSyncEvents("").isEmpty()) { "parse vuoto onesto" }
    check(parseSyncEvents("fitbit|SUCCESS|850000|||") == listOf(DeclaredSyncEvent("google_health", SyncOutcome.SUCCESS, 850_000L))) { "alias legacy: eventi salvati come fitbit riletti come google_health, mai persi" }
    check(SyncSourcesSpec.none { it.id == "fitbit" } && SyncSourcesSpec.any { it.id == "google_health" }) { "catalogo fonti: google_health presente, fitbit legacy fuori catalogo" }

    println("SyncStatusCheck OK: struttura 5 fonti sync, ultimo successo unico dai soli eventi dichiarati (900000 supabase) e mai presunto, diagnostica solo dall'errore dichiarato piu' recente con incompletezza dichiarata senza codice/messaggio, duplicati/sconosciuti/istanti futuri o non positivi rifiutati conteggiati mai corretti, vuoto onesto, roundtrip e parse tollerante")

    // --- Passo 174: stato schermata, operazioni dichiarate, store ---
    val uiFull = buildSyncStatusUiState(fullEvents, now)
    check(uiFull.unified.complete && !uiFull.syncEngineConnected && uiFull.unified.lastSuccessAtMillis == 900_000L) { "stato schermata completo dai soli eventi dichiarati: ${uiFull.statusText}" }
    val uiEmpty = buildSyncStatusUiState(emptyList(), 0L)
    check(uiEmpty.unified.lastSuccessAtMillis == null && uiEmpty.referenceNowMillis == 0L && !uiEmpty.syncEngineConnected) { "stato schermata vuoto onesto: riferimento mai presunto dall'orologio, successo mai presunto" }

    val addOk = addDeclaredSyncEvent(emptyList(), DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 900_000L, records = 12))
    check(addOk.reason == null && addOk.declared == listOf(DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 900_000L, records = 12))) { "aggiunta evento accettata" }
    val addDup = addDeclaredSyncEvent(addOk.declared, DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 900_000L, records = 99))
    check(addDup.reason != null && addDup.declared == addOk.declared) { "duplicato rifiutato senza modifiche, vale la prima dichiarazione" }
    val addUnknown = addDeclaredSyncEvent(addOk.declared, DeclaredSyncEvent("sconosciuta", SyncOutcome.SUCCESS, 1L))
    check(addUnknown.reason != null && addUnknown.declared == addOk.declared) { "fonte sconosciuta rifiutata senza modifiche, mai mappata" }
    val addZero = addDeclaredSyncEvent(addOk.declared, DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 0L))
    check(addZero.reason != null && addZero.declared == addOk.declared) { "istante non positivo rifiutato, mai corretto" }
    val addNeg = addDeclaredSyncEvent(addOk.declared, DeclaredSyncEvent("supabase", SyncOutcome.SUCCESS, 5L, records = -1))
    check(addNeg.reason != null && addNeg.declared == addOk.declared) { "conteggio record negativo rifiutato, mai corretto" }
    val addSep = addDeclaredSyncEvent(addOk.declared, DeclaredSyncEvent("google_health", SyncOutcome.FAILURE, 5L, errorMessage = "a|b"))
    check(addSep.reason != null && addSep.declared == addOk.declared) { "messaggio con separatore rifiutato, mai riscritto" }
    val addBlank = addDeclaredSyncEvent(emptyList(), DeclaredSyncEvent("google_health", SyncOutcome.FAILURE, 5L, errorCode = " ", errorMessage = ""))
    check(addBlank.reason == null && addBlank.declared == listOf(DeclaredSyncEvent("google_health", SyncOutcome.FAILURE, 5L))) { "codice/messaggio vuoti normalizzati a non dichiarati" }
    val remAbsent = removeDeclaredSyncEvent(addOk.declared, "google_health", SyncOutcome.SUCCESS, 900_000L)
    check(remAbsent.reason != null && remAbsent.declared == addOk.declared) { "rimozione assente rifiutata" }
    val remOk = removeDeclaredSyncEvent(addOk.declared, "supabase", SyncOutcome.SUCCESS, 900_000L)
    check(remOk.reason == null && remOk.declared.isEmpty()) { "rimozione dichiarata accettata" }

    check(parseReferenceNowMillis("1000000") == 1_000_000L && parseReferenceNowMillis("0") == 0L && parseReferenceNowMillis("-5") == 0L && parseReferenceNowMillis("abc") == 0L && parseReferenceNowMillis(null) == 0L) { "riferimento: non positivo/non numerico = NON dichiarato, mai presunto" }

    val mem = object : SyncStatusStore {
        var e: String? = null; var r: String? = null
        override fun readEventsRaw(): String? = e
        override fun writeEventsRaw(raw: String) { e = raw }
        override fun readReferenceRaw(): String? = r
        override fun writeReferenceRaw(raw: String) { r = raw }
    }
    val persisted = persistSyncStatusData(mem, fullEvents, now, "salvato di prova")
    check(persisted.savedMessage == "salvato di prova" && parseSyncEvents(mem.readEventsRaw()) == fullEvents &&
        parseReferenceNowMillis(mem.readReferenceRaw()) == now) { "salvataggio via store con rilettura esatta" }

    println("SyncStatusCheck OK (passo 174): stato schermata con stato unico derivato dai soli eventi dichiarati e motore di sync reale dichiarato non collegato, aggiunte con sconosciuto/duplicato/istante non positivo/record negativo/separatore rifiutate senza modifiche, rimozione con assente rifiutata, riferimento mai presunto, salvataggio via store con rilettura esatta")
}
