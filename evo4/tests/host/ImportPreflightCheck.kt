import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.backup.*

/**
 * Verifica host Import P1-26: preflight JSON solo via parseBackup
 * verificato (manomesso = fallito senza record presunti),
 * anteprima con classificazione nuovo/gia' presente/conflitto
 * elencato uno per uno (fusione pasto inclusa), duplicati nel
 * documento rifiutati, conferma bloccata senza conferma
 * esplicita o con conflitti irrisolti e liste vuote, risoluzioni
 * KEEP_EXISTING/USE_INCOMING applicate alle sole liste finali;
 * preflight Excel strutturale sui soli fogli dichiarati con
 * lettore/conversione dichiarati non collegati e mai confermabile.
 */
fun main() {
    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)

    val snapshots = listOf(
        snap("2026-12-18", "weight_kg" to 82.4, "steps" to 24110.0),
        snap("2026-12-16", "weight_kg" to 82.9),
    )
    val existingDaily = snapshots.flatMap { it.values.values }
    val pranzo = FoodMealRecord("m1", "2026-12-14", "pranzo", "app", null, "m1",
        listOf(FoodItemRecord("Pasta", 100.0, "g", 472.0, 35.9, 60.0, 10.0, null, null)))
    val plan = WorkoutPlanRecord("p1", "Forza", null, true, "2026-12-01T10:00:00Z", "2026-12-01T10:00:00Z",
        listOf(PlanDayRecord(0, "Giorno A", listOf(PlanExerciseRecord(0, "Panca", 4, "8-10", 60.0, 90, null)))))
    val session = WorkoutSessionRecord("s1", "p1", 0, "Giorno A", "2026-12-15", null, null, SessionStatus.COMPLETED, null,
        listOf(SessionExerciseRecord(0, "Panca", null, null,
            listOf(ExerciseSetRecord(0, 10, 60.0, true, null)))))
    val exported = buildExport(snapshots, listOf(DayDiary("2026-12-14", listOf(pranzo))),
        listOf(plan), listOf(session), "2026-12-19T15:00:00Z")

    // Preflight su archivio vuoto: tutto NUOVO, nessun conflitto.
    val intoEmpty = buildJsonImportPreflight(exported.exportJson, emptyList(), emptyList(), emptyList(), emptyList())
    check(intoEmpty.ok && intoEmpty.newCount == 6 && intoEmpty.alreadyPresentCount == 0 &&
        intoEmpty.conflicts.isEmpty() && intoEmpty.duplicateRecordsRejected == 0) {
        "preflight su vuoto: ${intoEmpty.statusText}" }

    // Senza conferma esplicita: bloccato, liste vuote.
    val unconfirmed = confirmImport(intoEmpty, emptyMap(), explicitlyConfirmed = false)
    check(!unconfirmed.canApply && !unconfirmed.applied && unconfirmed.dailyToWrite.isEmpty() &&
        unconfirmed.blockedReasons.any { it.contains("conferma esplicita") }) {
        "senza conferma: ${unconfirmed.summaryText}" }

    // Con conferma: pronto, 6 scritture, applicazione mai eseguita dalla logica.
    val confirmed = confirmImport(intoEmpty, emptyMap(), explicitlyConfirmed = true)
    check(confirmed.canApply && !confirmed.applied && confirmed.dailyToWrite.size == 3 &&
        confirmed.mealsToWrite.size == 1 && confirmed.plansToWrite.size == 1 &&
        confirmed.sessionsToWrite.size == 1 && confirmed.mealIdsToDelete.isEmpty()) {
        "confermato su vuoto: ${confirmed.summaryText}" }

    // Replay: tutto GIA_PRESENTE, conferma con zero scritture.
    val replay = buildJsonImportPreflight(exported.exportJson, existingDaily, listOf(pranzo), listOf(plan), listOf(session))
    check(replay.ok && replay.alreadyPresentCount == 6 && replay.newCount == 0 && replay.conflicts.isEmpty()) {
        "preflight replay: ${replay.statusText}" }
    val replayDecision = confirmImport(replay, emptyMap(), explicitlyConfirmed = true)
    check(replayDecision.canApply && replayDecision.dailyToWrite.isEmpty() && replayDecision.mealsToWrite.isEmpty() &&
        replayDecision.plansToWrite.isEmpty() && replayDecision.sessionsToWrite.isEmpty()) {
        "decisione replay: ${replayDecision.summaryText}" }

    // Conflitto daily: valore locale diverso, elencato con entrambe le versioni.
    val changedDaily = existingDaily.map {
        if (it.parameterCode == "weight_kg" && it.recordDate == "2026-12-18") it.copy(valueNumeric = 80.0) else it }
    val withConflict = buildJsonImportPreflight(exported.exportJson, changedDaily, listOf(pranzo), listOf(plan), listOf(session))
    check(withConflict.conflicts.size == 1 && withConflict.conflicts[0].key == "weight_kg|2026-12-18" &&
        withConflict.conflicts[0].existingSummary!!.contains("80") &&
        withConflict.conflicts[0].incomingSummary.contains("82.4")) {
        "conflitto elencato: ${withConflict.conflicts}" }
    val unresolved = confirmImport(withConflict, emptyMap(), explicitlyConfirmed = true)
    check(!unresolved.canApply && unresolved.dailyToWrite.isEmpty() &&
        unresolved.blockedReasons.any { it.contains("weight_kg|2026-12-18") }) {
        "conflitto irrisolto blocca: ${unresolved.summaryText}" }
    val keep = confirmImport(withConflict, mapOf("weight_kg|2026-12-18" to ImportConflictResolution.KEEP_EXISTING), true)
    check(keep.canApply && keep.dailyToWrite.isEmpty()) { "KEEP_EXISTING: ${keep.summaryText}" }
    val use = confirmImport(withConflict, mapOf("weight_kg|2026-12-18" to ImportConflictResolution.USE_INCOMING), true)
    check(use.canApply && use.dailyToWrite.size == 1 && use.dailyToWrite[0].valueNumeric == 82.4) {
        "USE_INCOMING: ${use.summaryText}" }

    // Conflitto fusione pasto: id locale provvisorio, stesso externalRequestId.
    val localDraft = pranzo.copy(backendId = "draft-local", notes = "bozza")
    val fusion = buildJsonImportPreflight(exported.exportJson, existingDaily, listOf(localDraft), listOf(plan), listOf(session))
    check(fusion.conflicts.size == 1 && fusion.conflicts[0].fusedLocalMealId == "draft-local") {
        "fusione elencata: ${fusion.conflicts}" }
    val fusionUse = confirmImport(fusion, mapOf("m1" to ImportConflictResolution.USE_INCOMING), true)
    check(fusionUse.canApply && fusionUse.mealsToWrite == listOf(pranzo) &&
        fusionUse.mealIdsToDelete == listOf("draft-local")) { "fusione USE: ${fusionUse.summaryText}" }
    val fusionKeep = confirmImport(fusion, mapOf("m1" to ImportConflictResolution.KEEP_EXISTING), true)
    check(fusionKeep.canApply && fusionKeep.mealsToWrite.isEmpty() && fusionKeep.mealIdsToDelete.isEmpty()) {
        "fusione KEEP: ${fusionKeep.summaryText}" }

    // Manomesso: preflight fallito, nessun record presunto, conferma bloccata.
    val tampered = buildJsonImportPreflight(exported.exportJson.replace("82.4", "99.9"),
        emptyList(), emptyList(), emptyList(), emptyList())
    check(!tampered.ok && tampered.parsed == null && tampered.entries.isEmpty()) {
        "manomesso: ${tampered.statusText}" }
    check(!confirmImport(tampered, emptyMap(), true).canApply) { "manomesso mai confermabile" }

    // Excel: foglio ammesso con 1 riga incoerente + foglio non ammesso rifiutato con motivo.
    val excelMixed = buildExcelImportPreflight(listOf(
        ExcelSheetInput("Valori giornalieri", listOf("codice", "data", "valore"),
            listOf(listOf("weight_kg", "2026-12-18", "82.4"), listOf("steps", "2026-12-18"))),
        ExcelSheetInput("Altro", listOf("x"), listOf(listOf("1"))),
    ))
    check(!excelMixed.ok && !excelMixed.xlsxReaderConnected &&
        excelMixed.excelValidRowsBySection[ImportSection.DAILY] == 1 &&
        excelMixed.excelRejectedRows == 1 && excelMixed.excelRejectedSheets.size == 1 &&
        excelMixed.excelRejectedSheets[0].contains("non ammesso")) {
        "excel misto: ${excelMixed.message} / ${excelMixed.excelRejectedSheets}" }
    // Excel strutturalmente valido: ok ma mai confermabile (conversione non collegata).
    val excelClean = buildExcelImportPreflight(listOf(
        ExcelSheetInput("Pasti", listOf("data", "tipo"), listOf(listOf("2026-12-14", "pranzo")))))
    check(excelClean.ok && excelClean.excelValidRowsBySection[ImportSection.MEALS] == 1) {
        "excel pulito: ${excelClean.statusText}" }
    val excelDecision = confirmImport(excelClean, emptyMap(), explicitlyConfirmed = true)
    check(!excelDecision.canApply && excelDecision.mealsToWrite.isEmpty() &&
        excelDecision.blockedReasons.any { it.contains("non collegati") }) {
        "excel mai confermabile: ${excelDecision.summaryText}" }
    check(!buildExcelImportPreflight(emptyList()).ok) { "excel vuoto rifiutato" }

    println("ImportPreflightCheck OK: preflight JSON solo da documento verificato con anteprima nuovo/gia' presente/conflitto elencato uno per uno e fusione pasto dichiarata, conferma bloccata senza conferma esplicita o con conflitti irrisolti e liste vuote, risoluzioni KEEP_EXISTING/USE_INCOMING applicate alle sole liste finali, preflight Excel strutturale sui soli fogli ammessi con lettore e conversione dichiarati non collegati e mai confermabile")

    // Passo 149: stato schermata, dichiarazione/risoluzioni/conferma dichiarate e salvataggio via store.
    var storedDoc: String? = null
    var storedRes: String? = null
    var storedConf: String? = null
    val store = object : ImportPreflightStore {
        override fun readDocumentRaw(): String? = storedDoc
        override fun writeDocumentRaw(raw: String) { storedDoc = raw }
        override fun readResolutionsRaw(): String? = storedRes
        override fun writeResolutionsRaw(raw: String) { storedRes = raw }
        override fun readConfirmationRaw(): String? = storedConf
        override fun writeConfirmationRaw(raw: String) { storedConf = raw }
    }
    val uiEmpty = buildImportPreflightUiState("", existingDaily, listOf(pranzo), listOf(plan), listOf(session))
    check(uiEmpty.preflight == null && uiEmpty.decision == null && !uiEmpty.hasDeclaredDocument &&
        uiEmpty.statusText.contains("Nessun documento dichiarato")) {
        "schermata senza documento: nessun preflight e nessuna anteprima presunta: ${uiEmpty.statusText}" }
    val blankSet = setImportDeclaredDocument("", "   ")
    check(blankSet.reason != null && blankSet.document.isEmpty()) { "documento vuoto rifiutato senza modifiche: $blankSet" }
    val setOk = setImportDeclaredDocument("", exported.exportJson)
    check(setOk.reason == null && setOk.document == exported.exportJson) { "documento import conservato esatto: $setOk" }

    // Contro archivio con un conflitto daily: decisione bloccata finche' irrisolto o senza conferma.
    val uiConflict = buildImportPreflightUiState(exported.exportJson, changedDaily, listOf(pranzo), listOf(plan), listOf(session))
    check(uiConflict.preflight?.conflicts?.size == 1 && uiConflict.decision?.canApply == false &&
        uiConflict.decision?.blockedReasons?.any { it.contains("conflitti senza risoluzione") } == true) {
        "schermata con conflitto irrisolto bloccata: ${uiConflict.decision}" }
    val wrongKey = setImportResolution(emptyMap(), uiConflict.preflight, "steps|2026-12-18", ImportConflictResolution.USE_INCOMING)
    check(wrongKey.reason != null && wrongKey.resolutions.isEmpty()) { "risoluzione per chiave non in conflitto rifiutata: $wrongKey" }
    val resolved = setImportResolution(emptyMap(), uiConflict.preflight, "weight_kg|2026-12-18", ImportConflictResolution.USE_INCOMING)
    check(resolved.reason == null && resolved.resolutions.size == 1) { "risoluzione conflitto dichiarata: $resolved" }
    val removeAbsent = removeImportResolution(resolved.resolutions, "m1")
    check(removeAbsent.reason != null && removeAbsent.resolutions.size == 1) { "rimozione risoluzione assente rifiutata: $removeAbsent" }
    val removed = removeImportResolution(resolved.resolutions, "weight_kg|2026-12-18")
    check(removed.reason == null && removed.resolutions.isEmpty()) { "rimozione risoluzione presente: $removed" }

    // Salvataggio via store: documento esatto, risoluzioni e conferma riletti esatti; decisione applicabile ma mai applicata.
    val uiSaved = persistImportPreflightData(store, setOk.document, resolved.resolutions, true,
        changedDaily, listOf(pranzo), listOf(plan), listOf(session))
    check(uiSaved.decision?.canApply == true && uiSaved.decision?.applied == false &&
        uiSaved.decision?.dailyToWrite?.size == 1 && uiSaved.decision?.dailyToWrite?.get(0)?.valueNumeric == 82.4) {
        "decisione schermata confermata con risoluzione USE: ${uiSaved.decision}" }
    check(parseImportDeclaredDocument(store.readDocumentRaw()) == exported.exportJson &&
        parseImportResolutions(store.readResolutionsRaw()) == resolved.resolutions &&
        parseImportConfirmation(store.readConfirmationRaw())) {
        "salvataggio via store con rilettura esatta di documento, risoluzioni e conferma" }
    check(parseImportDeclaredDocument(null).isEmpty() && !parseImportConfirmation("yes") &&
        parseImportResolutions("riga corrotta\n\tKEEP_EXISTING\nk\tSCONOSCIUTA").isEmpty()) {
        "parse tollerante: assente = nessun documento, conferma solo con true esatto, righe corrotte scartate mai corrette" }
    val clearAbsent = clearImportDeclaredDocument("")
    check(clearAbsent.reason != null && clearAbsent.document.isEmpty()) { "rimozione senza documento rifiutata: $clearAbsent" }
    val cleared = clearImportDeclaredDocument(exported.exportJson)
    check(cleared.reason == null && cleared.document.isEmpty() &&
        buildImportPreflightUiState(cleared.document, existingDaily, listOf(pranzo), listOf(plan), listOf(session)).preflight == null) {
        "rimozione documento dichiarato: nessun preflight attivo: $cleared" }

    println("ImportPreflightCheck OK (passo 149): stato schermata con preflight e decisione derivati dal solo documento dichiarato contro l'archivio fornito e mai presunti senza documento, dichiarazione vuota rifiutata e documento conservato esatto, risoluzioni solo per chiavi in conflitto con rimozione assente rifiutata, salvataggio via store con rilettura esatta di documento, risoluzioni e conferma esplicita")
}
