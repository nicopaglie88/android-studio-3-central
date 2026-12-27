import it.evoluzione.evo4.ui.cardio.*

/**
 * Verifica host cardio FC/zona e kcal seduta separate (P1-12):
 * zone solo da FCmax dichiarata (misurata o stimata dichiarata),
 * approssimazione da FC media dichiarata, kcal/passi seduta separati
 * e mai stimati, persistenza roundtrip/tollerante.
 */
fun main() {
    val measured = measuredMaxHr(190)
    check(measured != null && !measured.estimatedFromAge) { "FCmax misurata: $measured" }
    check(measuredMaxHr(100) == null && measuredMaxHr(250) == null) { "FCmax misurata fuori range rifiutata" }
    val estimated = estimatedMaxHrFromAge(40)
    check(estimated != null && estimated.bpm == 180 && estimated.estimatedFromAge) { "FCmax stimata Tanaka a 40 anni: $estimated" }
    // Lotto 695 (E46): Tanaka 208-0,7xeta' — eta' discriminanti vs 220-eta'
    check(estimatedMaxHrFromAge(30)?.bpm == 187) { "Tanaka 30 anni = 187 (220-eta' darebbe 190): ${estimatedMaxHrFromAge(30)}" }
    check(estimatedMaxHrFromAge(50)?.bpm == 173) { "Tanaka 50 anni = 173 (220-eta' darebbe 170): ${estimatedMaxHrFromAge(50)}" }
    check(estimatedMaxHrFromAge(38)?.bpm == 181) { "Tanaka 38 anni (Nicola) = 181: ${estimatedMaxHrFromAge(38)}" }
    check(estimatedMaxHrFromAge(5) == null) { "eta' fuori range rifiutata" }

    // Confini zone deterministici
    check(hrZoneForPercent(59.9) == HrZone.Z1 && hrZoneForPercent(60.0) == HrZone.Z2) { "confine Z1/Z2" }
    check(hrZoneForPercent(70.0) == HrZone.Z3 && hrZoneForPercent(80.0) == HrZone.Z4 && hrZoneForPercent(90.0) == HrZone.Z5) { "confini Z3/Z4/Z5" }
    check(hrZoneForPercent(-1.0) == null && hrZoneForPercent(131.0) == null) { "percentuale fuori scala = null" }

    val run = CardioSession(100L, 40, 152, 175, 320.0, 5200, "Corsa")
    val bike = CardioSession(101L, 60, null, null, null, null, "Bici")
    val swim = CardioSession(102L, 30, 120, 140, 210.5, null, "Nuoto")

    // Zona da FC media con FCmax misurata: 152/190 = 80% -> Z4, approssimazione dichiarata
    val zoneRun = cardioZone(run, measured)
    check(zoneRun.zone == HrZone.Z4 && zoneRun.reason.contains("approssimazione")) { "zona corsa: $zoneRun" }
    // Con FCmax stimata la stima e' dichiarata nel motivo
    val zoneEst = cardioZone(run, estimated)
    check(zoneEst.zone == HrZone.Z4 && zoneEst.reason.contains("stimata")) { "zona con FCmax stimata dichiarata: $zoneEst" }
    // Senza FC media o senza FCmax: nessuna zona inventata
    check(cardioZone(bike, measured).zone == null && cardioZone(bike, measured).reason.contains("FC media non dichiarata")) { "senza FC media" }
    check(cardioZone(run, null).zone == null && cardioZone(run, null).reason.contains("FCmax")) { "senza FCmax" }
    // Seduta non valida: nessuna zona
    check(cardioZone(CardioSession(100L, 0, 150, 170, null, null, "Corsa"), measured).zone == null) { "seduta invalida" }
    check(validateCardioSession(CardioSession(100L, 40, 170, 160, null, null, "Corsa"))!!.contains("minore")) { "FCmax < FC media rifiutata" }

    // Totali: kcal seduta separate e solo dichiarate, mancanti conteggiate, zone per durata
    val totals = buildCardioTotals(listOf(run, bike, swim), measured)
    check(totals.sessionCount == 3 && totals.totalDurationMin == 130) { "totali durata: $totals" }
    check(totals.sessionKcal == 530.5 && totals.sessionsMissingKcal == 1) { "kcal seduta solo dichiarate: $totals" }
    check(totals.sessionSteps == 5200 && totals.sessionsMissingSteps == 2) { "passi seduta separati: $totals" }
    check(totals.minutesByZone[HrZone.Z4] == 40 && totals.minutesByZone[HrZone.Z2] == 30 && totals.sessionsWithoutZone == 1) { "minuti per zona: $totals" }
    check(totals.note.contains("nessun doppio conteggio")) { "nota separazione: ${totals.note}" }
    val empty = buildCardioTotals(emptyList(), measured)
    check(empty.sessionCount == 0 && empty.statusText.contains("Nessuna seduta cardio")) { "vuoto onesto: $empty" }
    val invalidOnly = buildCardioTotals(listOf(CardioSession(-1L, 40, 150, 170, 100.0, 1, "X")), measured)
    check(invalidOnly.sessionCount == 0) { "sole invalide = vuoto: $invalidOnly" }

    // Persistenza roundtrip/tollerante
    val sessions = listOf(run, bike, swim)
    check(parseCardioSessions(serializeCardioSessions(sessions)) == sessions) { "roundtrip esatto" }
    val tolerant = parseCardioSessions("100|40|152|175|320.0|5200|Corsa\nriga-corrotta\n100|40|152|175|abc|5200|Corsa\n100|9999|152|175|320.0|5200|Corsa")
    check(tolerant == listOf(run)) { "parse tollerante: $tolerant" }
    check(parseCardioSessions(null).isEmpty() && parseCardioSessions("").isEmpty()) { "parse vuoto" }
    check(formatKcal(320.0) == "320" && formatKcal(320.5) == "320,5") { "formattazione kcal" }

    // Stato schermata, aggiunta/rimozione con rifiuti, riferimento persistito, date (passo 88)
    val uiEmpty = buildCardioUiState(emptyList(), null)
    check(uiEmpty.totals.sessionCount == 0 && uiEmpty.maxHrText.contains("non dichiarata")) { "stato vuoto senza riferimento: $uiEmpty" }
    check(buildCardioUiState(listOf(run), measured).maxHrText.contains("misurata"))
    check(buildCardioUiState(listOf(run), estimated).maxHrText.contains("stimata"))
    val added = addCardioSession(emptyList(), run)
    check(added.reason == null && added.sessions == listOf(run)) { "aggiunta valida: $added" }
    val rejected = addCardioSession(listOf(run), CardioSession(100L, 0, 150, 170, null, null, "Corsa"))
    check(rejected.reason != null && rejected.sessions == listOf(run)) { "aggiunta invalida rifiutata: $rejected" }
    val removed = removeCardioSession(listOf(run, bike), 0)
    check(removed.reason == null && removed.sessions == listOf(bike)) { "rimozione: $removed" }
    check(removeCardioSession(listOf(run), 5).reason != null) { "rimozione fuori elenco rifiutata" }
    check(parseMaxHrReference(serializeMaxHrReference(measured)) == measured) { "roundtrip riferimento misurato" }
    check(parseMaxHrReference(serializeMaxHrReference(estimated)) == estimated) { "roundtrip riferimento stimato" }
    check(parseMaxHrReference(serializeMaxHrReference(null)) == null && parseMaxHrReference("stimata|250") == null && parseMaxHrReference("boh|180") == null) { "riferimento tollerante" }
    check(parseCardioDay("2026-12-20") == parseCardioDay("20/12/2026") && formatCardioDay(parseCardioDay("2026-12-20")!!) == "20/12/2026") { "date ISO=italiana" }
    check(parseCardioDay("2026-13-40") == null && parseCardioDay("") == null) { "data invalida = null" }

    // Salvataggio via store in memoria: sedute e riferimento riletti esatti
    var rawSessions: String? = null
    var rawRef: String? = null
    val memStore = object : CardioStore {
        override fun readRaw(): String? = rawSessions
        override fun writeRaw(raw: String) { rawSessions = raw }
    }
    val memRefStore = object : CardioRefStore {
        override fun readRefRaw(): String? = rawRef
        override fun writeRefRaw(raw: String) { rawRef = raw }
    }
    val persisted = persistCardioSessions(memStore, listOf(run, bike), measured, "salvato")
    check(persisted.savedMessage == "salvato" && parseCardioSessions(memStore.readRaw()) == listOf(run, bike)) { "store sedute: $rawSessions" }
    memRefStore.writeRefRaw(serializeMaxHrReference(estimated))
    check(parseMaxHrReference(memRefStore.readRefRaw()) == estimated) { "store riferimento" }

    println("CardioCheck OK: stato schermata con riferimento misurato/stimato/assente dichiarato, aggiunta/rimozione con rifiuti, date ISO=italiana, salvataggio via store")

    println("CardioCheck OK: zone solo da FCmax dichiarata con stima dall'eta' dichiarata e approssimazione da FC media dichiarata, kcal/passi seduta separati dai quotidiani e mai stimati con mancanti conteggiati, persistenza roundtrip/tollerante")
}
