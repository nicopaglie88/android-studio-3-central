import it.evoluzione.evo4.ui.aggiornamenti.OTA_DEFER_DAYS
import it.evoluzione.evo4.ui.aggiornamenti.OtaAvailableUpdate
import it.evoluzione.evo4.ui.aggiornamenti.OtaDeferral
import it.evoluzione.evo4.ui.aggiornamenti.OtaVersion
import it.evoluzione.evo4.ui.aggiornamenti.buildOtaState
import it.evoluzione.evo4.ui.aggiornamenti.buildOtaUiState
import it.evoluzione.evo4.ui.aggiornamenti.buildRollbackSteps
import it.evoluzione.evo4.ui.aggiornamenti.parseOtaDeclared
import it.evoluzione.evo4.ui.aggiornamenti.persistOtaData
import it.evoluzione.evo4.ui.aggiornamenti.serializeOtaDeclared
import it.evoluzione.evo4.ui.aggiornamenti.setOtaDeclaredAvailable
import it.evoluzione.evo4.ui.aggiornamenti.setOtaDeclaredPrevious
import it.evoluzione.evo4.ui.aggiornamenti.clearOtaDeferral
import it.evoluzione.evo4.ui.aggiornamenti.deferOtaUpdate
import it.evoluzione.evo4.ui.aggiornamenti.parseOtaDeferral
import it.evoluzione.evo4.ui.aggiornamenti.parseOtaInstant
import it.evoluzione.evo4.ui.aggiornamenti.serializeOtaDeferral

/**
 * Verifica host OTA differibile, note, versione/build e rollback
 * (P1-23 da mappa checklist R230): canale mai collegato dichiarato,
 * aggiornamento solo con codice strettamente maggiore, note solo
 * dichiarate, rinvio solo per durate dichiarate da istante reale,
 * rollback solo da versione precedente dichiarata valida con
 * perdita dati solo locali dichiarata.
 */
fun main() {
    check(OTA_DEFER_DAYS == listOf(1L, 3L, 7L)) { "durate rinvio dichiarate 1/3/7: $OTA_DEFER_DAYS" }
    check(parseOtaInstant("2026-02-30T10:00") == null && parseOtaInstant("2026-12-20T10:00") == "2026-12-20T10:00") { "istante reale strict, irreale mai corretto" }

    val prev = OtaVersion("0.9.0", 90)
    val update = OtaAvailableUpdate(OtaVersion("1.0.0", 100), listOf(" Nuova Home ", "", "Correzioni sync"), "2026-12-19T09:00")
    val s = buildOtaState("0.9.5", 95, update, null, prev, "2026-12-20T12:00")
    check(!s.channelConnected && s.statusText.contains("file APK")) { "canale OTA dichiarato non collegato: ${s.statusText}" }
    check(s.installedLabel == "Versione installata: 0.9.5 (build 95)") { "versione/build installata reale: ${s.installedLabel}" }
    check(s.updateAvailable && s.available?.version?.versionCode == 100L && !s.availableRejected) { "codice 100 > 95 = aggiornamento dichiarato: $s" }
    check(s.notes == listOf("Nuova Home", "Correzioni sync") && s.notesText.contains("Nuova Home")) { "note solo dichiarate, vuote scartate: ${s.notes}" }
    check(s.rollbackAvailable && s.rollbackSteps.size == 6 && s.rollbackSteps[2].contains("dati SOLO locali") && s.rollbackSteps[1].contains("0.9.0 (build 90)")) { "rollback da precedente dichiarata con perdita locale dichiarata: ${s.rollbackSteps}" }

    val noNotes = buildOtaState("0.9.5", 95, OtaAvailableUpdate(OtaVersion("1.0.0", 100)), null, null, "2026-12-20T12:00")
    check(noNotes.notes.isEmpty() && noNotes.notesText.contains("non dichiarate") && !noNotes.rollbackAvailable && !noNotes.statusText.contains("Rollback possibile")) { "senza note/precedente dichiarati: dichiarati assenti, mai inventati: ${noNotes.statusText}" }

    val notNewer = buildOtaState("0.9.5", 95, OtaAvailableUpdate(OtaVersion("0.9.5", 95)), null, OtaVersion("1.0.0", 100), "2026-12-20T12:00")
    check(!notNewer.updateAvailable && notNewer.availableRejected && notNewer.statusText.contains("non e' piu' nuova") && !notNewer.rollbackAvailable) { "codice non superiore rifiutato e precedente non minore non valida per rollback: ${notNewer.statusText}" }

    val unreadable = buildOtaState(null, 0, update, null, prev, "2026-12-20T12:00")
    check(!unreadable.updateAvailable && !unreadable.availableRejected && unreadable.statusText.contains("non leggibile")) { "installato illeggibile: confronto non calcolabile dichiarato, mai presunto: ${unreadable.statusText}" }

    val noneDeclared = buildOtaState("0.9.5", 95, null, null, null, "2026-12-20T12:00")
    check(!noneDeclared.updateAvailable && noneDeclared.statusText.contains("Nessuna versione piu' nuova") && !noneDeclared.statusText.contains("sei aggiornato")) { "nessuna disponibile dichiarata: mai 'sei aggiornato' presunto: ${noneDeclared.statusText}" }

    val d1 = deferOtaUpdate(null, 3, "2026-12-20T12:00")
    check(d1.reason == null && d1.deferral == OtaDeferral("2026-12-23T12:00", 1)) { "rinvio 3 giorni da istante reale: ${d1.deferral}" }
    val d2 = deferOtaUpdate(d1.deferral, 7, "2026-12-23T12:00")
    check(d2.deferral == OtaDeferral("2026-12-30T12:00", 2)) { "secondo rinvio conteggiato dichiarato: ${d2.deferral}" }
    val badDays = deferOtaUpdate(null, 2, "2026-12-20T12:00")
    check(badDays.deferral == null && badDays.reason!!.contains("non tra quelle dichiarate")) { "durata fuori elenco rifiutata: ${badDays.reason}" }
    val badInstant = deferOtaUpdate(null, 1, "2026-02-30T12:00")
    check(badInstant.deferral == null && badInstant.reason!!.contains("non valido")) { "istante irreale rifiutato, mai corretto: ${badInstant.reason}" }

    val active = buildOtaState("0.9.5", 95, update, d1.deferral, prev, "2026-12-21T12:00")
    check(active.deferralActive == true && active.statusText.contains("rinviato fino al 2026-12-23T12:00")) { "rinvio attivo vs riferimento dichiarato: ${active.statusText}" }
    val expired = buildOtaState("0.9.5", 95, update, d1.deferral, prev, "2026-12-24T12:00")
    check(expired.deferralActive == false && expired.statusText.contains("Rinvio scaduto")) { "rinvio scaduto dichiarato: ${expired.statusText}" }
    val noRef = buildOtaState("0.9.5", 95, update, d1.deferral, prev, "non-una-data")
    check(noRef.deferralActive == null && noRef.statusText.contains("data di riferimento non valida")) { "riferimento non valido: stato rinvio non calcolabile, mai presunto: ${noRef.statusText}" }
    val cleared = clearOtaDeferral(d1.deferral)
    check(cleared.deferral == null && cleared.reason == null && clearOtaDeferral(null).reason != null) { "annulla rinvio dichiarato; assente = rifiuto dichiarato" }

    check(buildRollbackSteps(OtaVersion("0.9.5", 95), null).isEmpty() && buildRollbackSteps(OtaVersion("0.9.5", 95), OtaVersion(" ", 90)).isEmpty()) { "rollback senza precedente valida dichiarata = non disponibile" }

    val round = parseOtaDeferral(serializeOtaDeferral(d2.deferral))
    check(round == d2.deferral && serializeOtaDeferral(null) == "" && parseOtaDeferral("") == null) { "roundtrip differimento: $round" }
    check(parseOtaDeferral("2026-02-30T12:00|2") == null && parseOtaDeferral("2026-12-30T12:00|0") == null && parseOtaDeferral("corrotto") == null) { "persistenza tollerante: irreale/conteggio non positivo/corrotto scartati" }

    println("OtaCheck OK: canale OTA dichiarato non collegato e mai «sei aggiornato» presunto, aggiornamento solo con codice strettamente maggiore e note solo dichiarate, rinvio solo per 1/3/7 giorni da istante reale con conteggio e scadenza dichiarati, rollback solo da versione precedente valida dichiarata con perdita dei soli dati locali dichiarata, persistenza tollerante")

    // --- Passo 136: stato schermata OTA (dichiarazioni + store) ---
    val ui = buildOtaUiState("0.9.5", 95, update, d1.deferral, prev, "2026-12-21T12:00")
    check(!ui.channelConnected && ui.base.check == it.evoluzione.evo4.ui.aggiornamenti.UpdateCheck.NOT_CONNECTED && ui.base.versionLabel == "Versione installata: 0.9.5 (build 95)") { "stato schermata: base reale + canale non collegato dichiarato: ${ui.base}" }
    check(ui.ota.updateAvailable && ui.ota.deferralActive == true && ui.referenceAt == "2026-12-21T12:00" && ui.ota.rollbackAvailable) { "stato schermata derivato dai soli dichiarati: ${ui.statusText}" }
    val uiNoRef = buildOtaUiState("0.9.5", 95, update, d1.deferral, prev, "non-una-data")
    check(uiNoRef.referenceAt == null && uiNoRef.ota.deferralActive == null) { "riferimento irreale = null dichiarato, stato rinvio non calcolabile, mai un adesso presunto" }

    check(setOtaDeclaredAvailable(" 1.0.0 ", 100, listOf("Nota"), "2026-12-19T09:00").available?.version == OtaVersion("1.0.0", 100)) { "dichiarazione disponibile valida (trim nome)" }
    check(setOtaDeclaredAvailable(" ", 100, emptyList(), null).reason != null && setOtaDeclaredAvailable("1.0.0", 0, emptyList(), null).reason != null && setOtaDeclaredAvailable("1.0.0", 100, emptyList(), "2026-02-30T09:00").reason != null) { "dichiarazioni non valide rifiutate: nome vuoto/codice non positivo/pubblicazione irreale" }
    check(setOtaDeclaredPrevious("0.9.0", 90).previous == prev && setOtaDeclaredPrevious("", 90).reason != null && setOtaDeclaredPrevious("0.9.0", -1).reason != null) { "dichiarazione precedente valida/rifiuti dichiarati" }

    val declaredRound = parseOtaDeclared(serializeOtaDeclared(update, prev))
    check(declaredRound.first?.version == update.version && declaredRound.first?.notes == listOf("Nuova Home", "Correzioni sync") && declaredRound.first?.publishedAt == "2026-12-19T09:00" && declaredRound.second == prev) { "roundtrip dichiarazioni con note e pubblicazione: $declaredRound" }
    val declaredBad = parseOtaDeclared("AVAILABLE||abc|\nNOTE|orfana senza available valido\nPREVIOUS| |90\nriga corrotta")
    check(declaredBad.first == null && declaredBad.second == null && parseOtaDeclared("") == (null to null) && parseOtaDeclared(null) == (null to null)) { "persistenza dichiarazioni tollerante: righe corrotte/non valide scartate" }

    var storedDeclared: String? = null
    var storedDeferral: String? = null
    var storedReference: String? = null
    val fakeStore = object : it.evoluzione.evo4.ui.aggiornamenti.OtaStore {
        override fun readDeclaredRaw(): String? = storedDeclared
        override fun writeDeclaredRaw(raw: String) { storedDeclared = raw }
        override fun readDeferralRaw(): String? = storedDeferral
        override fun writeDeferralRaw(raw: String) { storedDeferral = raw }
        override fun readReferenceRaw(): String? = storedReference
        override fun writeReferenceRaw(raw: String) { storedReference = raw }
    }
    val persisted = persistOtaData(fakeStore, "0.9.5", 95, update, d2.deferral, prev, "2026-12-21T12:00", "salvato")
    check(persisted.savedMessage == "salvato" && persisted.ota.updateAvailable) { "persistenza via store: stato restituito coerente" }
    val reread = buildOtaUiState("0.9.5", 95, parseOtaDeclared(storedDeclared).first, parseOtaDeferral(storedDeferral), parseOtaDeclared(storedDeclared).second, storedReference)
    check(reread.declaredAvailable?.version == update.version && reread.deferral == d2.deferral && reread.declaredPrevious == prev && reread.referenceAt == "2026-12-21T12:00") { "rilettura esatta da store di dichiarazioni, differimento e riferimento: $reread" }

    println("OtaCheck OK (passo 136): stato schermata con OTA derivato dai soli dati dichiarati e canale reale dichiarato non collegato, riferimento solo reale e mai un adesso presunto, dichiarazioni disponibile/precedente con rifiuti dichiarati, salvataggio via store con rilettura esatta di dichiarazioni, differimento e riferimento")
}
