package it.evoluzione.evo4.ui.backup

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord

/**
 * Logica pura IMPORT EXCEL/JSON (checklist P1-26: «Import
 * Excel/JSON: preflight, anteprima, conflitti, conferma»).
 * Estende l'import JSON gia' esistente ([parseBackup] +
 * [planImport] in BackupImportLogic) con lo strato decisionale
 * che mancava: PRIMA di scrivere qualsiasi cosa, l'utente deve
 * poter vedere un preflight e un'anteprima, conoscere i
 * conflitti uno per uno e confermare in modo esplicito.
 *
 * Regole oneste e deterministiche:
 * - PREFLIGHT JSON: il documento passa SOLO da [parseBackup],
 *   che a sua volta esige [verifyExport] (formato, versione e
 *   checksum) e conteggi coerenti: documento manomesso,
 *   estraneo, vuoto o con conteggi incoerenti = preflight
 *   FALLITO con il motivo di [parseBackup], nessun record
 *   presunto e nessuna anteprima inventata;
 * - PREFLIGHT EXCEL: opera SOLO sui fogli DICHIARATI dal
 *   chiamante ([ExcelSheetInput], stesso tipo dell'export
 *   P1-24); il lettore XLSX reale e la conversione delle righe
 *   in record sono dichiarati NON collegati
 *   ([ImportPreflight.xlsxReaderConnected] sempre false):
 *   il preflight Excel valida solo la struttura dichiarata
 *   (nomi foglio ammessi, intestazioni, conteggio celle per
 *   riga) e NON puo' mai essere confermato per l'applicazione
 *   finche' la conversione non e' collegata;
 * - SEZIONI EXCEL AMMESSE: solo «Valori giornalieri», «Pasti»,
 *   «Schede», «Sedute» (specchio delle sezioni del documento
 *   JSON): un foglio con altro nome = rifiutato con motivo,
 *   mai mappato a una sezione indovinata;
 * - ANTEPRIMA JSON: ogni record in arrivo e' classificato
 *   NUOVO (chiave assente in locale), GIA_PRESENTE (chiave e
 *   contenuto uguali: nessuna scrittura) o CONFLITTO (stessa
 *   chiave, contenuto diverso — inclusa la fusione pasto via
 *   externalRequestId con id diverso di [planImport]): i
 *   conflitti sono elencati UNO PER UNO con riepilogo del
 *   contenuto esistente e di quello in arrivo, mai risolti
 *   in silenzio e mai nascosti dietro un conteggio;
 * - DUPLICATI NEL DOCUMENTO: stessa chiave ripetuta nel
 *   documento in arrivo = occorrenze successive RIFIUTATE e
 *   conteggiate, mai applicate due volte;
 * - CONFERMA: [confirmImport] produce una decisione applicabile
 *   SOLO se il preflight e' riuscito, la conferma esplicita e'
 *   presente e OGNI conflitto ha una risoluzione dichiarata
 *   ([ImportConflictResolution.KEEP_EXISTING] o
 *   [ImportConflictResolution.USE_INCOMING]); senza conferma o
 *   con conflitti irrisolti la decisione dichiara i motivi del
 *   blocco e liste di scrittura VUOTE: nessun piano parziale
 *   viene mai spacciato per applicabile;
 * - questa logica NON applica nulla: [ImportDecision.applied]
 *   e' sempre false, dichiarato; produce solo le liste finali
 *   da scrivere secondo le risoluzioni (USE_INCOMING scrive il
 *   record in arrivo e, per la fusione pasto, dichiara l'id
 *   locale da rimuovere; KEEP_EXISTING non scrive nulla).
 * Nessuna rete, nessun Android API in questo file.
 */

enum class ImportSourceKind { JSON, EXCEL }

enum class ImportSection { DAILY, MEALS, PLANS, SESSIONS }

enum class ImportEntryAction { NEW, ALREADY_PRESENT, CONFLICT }

enum class ImportConflictResolution { KEEP_EXISTING, USE_INCOMING }

/** Nomi foglio Excel ammessi, specchio delle sezioni del documento JSON. */
val IMPORT_EXCEL_SHEET_SECTIONS: Map<String, ImportSection> = linkedMapOf(
    "Valori giornalieri" to ImportSection.DAILY,
    "Pasti" to ImportSection.MEALS,
    "Schede" to ImportSection.PLANS,
    "Sedute" to ImportSection.SESSIONS,
)

/** Singola voce dell'anteprima: un record in arrivo classificato. */
data class ImportPreviewEntry(
    val section: ImportSection,
    /** Chiave naturale del record (daily: code|date; altri: id; pasto fuso: id in arrivo). */
    val key: String,
    val action: ImportEntryAction,
    /** Riepilogo deterministico del contenuto in arrivo. */
    val incomingSummary: String,
    /** Riepilogo del contenuto esistente; null se la chiave e' assente in locale. */
    val existingSummary: String?,
    /** Per la fusione pasto: id locale da rimuovere SOLO se il conflitto e' risolto USE_INCOMING. */
    val fusedLocalMealId: String? = null,
)

data class ImportPreflight(
    val sourceKind: ImportSourceKind,
    /** Lettore XLSX reale: sempre false in questa logica, dichiarato non collegato. */
    val xlsxReaderConnected: Boolean,
    /** True solo se il preflight e' riuscito (per Excel: struttura dichiarata valida). */
    val ok: Boolean,
    /** Motivo dichiarato dell'esito (da parseBackup per JSON, strutturale per Excel). */
    val message: String,
    /** Record in arrivo gia' letti (solo JSON riuscito); null = nessun record disponibile. */
    val parsed: ParsedBackup?,
    /** Anteprima classificata, in ordine di sezione e di documento; vuota se preflight fallito. */
    val entries: List<ImportPreviewEntry>,
    /** Occorrenze duplicate nel documento in arrivo, rifiutate e mai applicate due volte. */
    val duplicateRecordsRejected: Int,
    /** Righe Excel rifiutate (conteggio celle errato o caratteri non rappresentabili); 0 per JSON. */
    val excelRejectedRows: Int,
    /** Motivi dichiarati dei fogli Excel rifiutati; vuoto per JSON. */
    val excelRejectedSheets: List<String>,
    /** Righe Excel strutturalmente valide per sezione dichiarata; vuoto per JSON. */
    val excelValidRowsBySection: Map<ImportSection, Int>,
) {
    val newCount: Int get() = entries.count { it.action == ImportEntryAction.NEW }
    val alreadyPresentCount: Int get() = entries.count { it.action == ImportEntryAction.ALREADY_PRESENT }
    val conflicts: List<ImportPreviewEntry> get() = entries.filter { it.action == ImportEntryAction.CONFLICT }
    val statusText: String
        get() = when {
            !ok -> "Preflight fallito: $message"
            sourceKind == ImportSourceKind.EXCEL ->
                "Preflight Excel: struttura dichiarata valida (${excelValidRowsBySection.values.sum()} righe), " +
                    "ma lettore XLSX e conversione in record non sono collegati: import non confermabile"
            conflicts.isEmpty() ->
                "Anteprima: $newCount nuovi, $alreadyPresentCount gia' presenti, nessun conflitto"
            else ->
                "Anteprima: $newCount nuovi, $alreadyPresentCount gia' presenti, ${conflicts.size} conflitti da risolvere uno per uno"
        }
}

data class ImportDecision(
    /** Applicazione reale: sempre false in questa logica, dichiarato (produce solo le liste finali). */
    val applied: Boolean,
    /** True solo con preflight riuscito, conferma esplicita e tutti i conflitti risolti. */
    val canApply: Boolean,
    /** Motivi dichiarati del blocco; vuoto solo se canApply. */
    val blockedReasons: List<String>,
    val dailyToWrite: List<DailyValueRecord>,
    val mealsToWrite: List<FoodMealRecord>,
    val mealIdsToDelete: List<String>,
    val plansToWrite: List<WorkoutPlanRecord>,
    val sessionsToWrite: List<WorkoutSessionRecord>,
) {
    val summaryText: String
        get() = if (canApply)
            "Import confermato e pronto: ${dailyToWrite.size + mealsToWrite.size + plansToWrite.size + sessionsToWrite.size} record da scrivere secondo le risoluzioni dichiarate (applicazione reale non eseguita da questa logica)"
        else
            "Import non applicabile: ${blockedReasons.joinToString("; ")}"
}

private fun fmtNum(v: Double?): String = when {
    v == null -> "—"
    v == v.toLong().toDouble() && kotlin.math.abs(v) < 1e15 -> v.toLong().toString()
    else -> v.toString()
}

private fun dailySummary(r: DailyValueRecord): String =
    "${r.parameterCode} ${r.recordDate} = ${fmtNum(r.valueNumeric)}${r.unit?.let { " $it" } ?: ""} (${r.source})"

private fun mealSummary(r: FoodMealRecord): String =
    "${r.mealDate} ${r.mealType}: ${r.items.size} voci (${r.source})"

private fun planSummary(r: WorkoutPlanRecord): String =
    "«${r.name}»: ${r.days.size} giorni, attiva=${r.isActive}"

private fun sessionSummary(r: WorkoutSessionRecord): String =
    "${r.sessionDate} ${r.status}: ${r.exercises.size} esercizi"

/**
 * Preflight + anteprima dell'import JSON: il documento passa
 * solo da [parseBackup] (verifica formato/versione/checksum e
 * conteggi); la classificazione usa le stesse chiavi di
 * [planImport]. Nessuna scrittura viene eseguita o presunta.
 */
fun buildJsonImportPreflight(
    text: String,
    existingDaily: List<DailyValueRecord>,
    existingMeals: List<FoodMealRecord>,
    existingPlans: List<WorkoutPlanRecord>,
    existingSessions: List<WorkoutSessionRecord>,
): ImportPreflight {
    val result = parseBackup(text)
    val parsed = result.parsed
    if (!result.ok || parsed == null) {
        return ImportPreflight(
            sourceKind = ImportSourceKind.JSON, xlsxReaderConnected = false,
            ok = false, message = result.message, parsed = null,
            entries = emptyList(), duplicateRecordsRejected = 0,
            excelRejectedRows = 0, excelRejectedSheets = emptyList(),
            excelValidRowsBySection = emptyMap(),
        )
    }
    val entries = mutableListOf<ImportPreviewEntry>()
    var duplicates = 0

    val dailyByKey = existingDaily.associateBy { it.naturalKey }
    val seenDaily = HashSet<String>()
    for (incoming in parsed.daily) {
        if (!seenDaily.add(incoming.naturalKey)) { duplicates++; continue }
        val existing = dailyByKey[incoming.naturalKey]
        entries += ImportPreviewEntry(
            ImportSection.DAILY, incoming.naturalKey,
            when { existing == null -> ImportEntryAction.NEW; existing == incoming -> ImportEntryAction.ALREADY_PRESENT; else -> ImportEntryAction.CONFLICT },
            dailySummary(incoming), existing?.let(::dailySummary),
        )
    }

    val mealsById = existingMeals.associateBy { it.backendId }
    val mealsByExt = existingMeals.mapNotNull { m -> m.externalRequestId?.let { it to m } }.toMap()
    val seenMeals = HashSet<String>()
    for (incoming in parsed.meals) {
        if (!seenMeals.add(incoming.backendId)) { duplicates++; continue }
        val byId = mealsById[incoming.backendId]
        val byExt = incoming.externalRequestId?.let { mealsByExt[it] }
        entries += when {
            byId != null && byId == incoming -> ImportPreviewEntry(
                ImportSection.MEALS, incoming.backendId, ImportEntryAction.ALREADY_PRESENT,
                mealSummary(incoming), mealSummary(byId))
            byId != null -> ImportPreviewEntry(
                ImportSection.MEALS, incoming.backendId, ImportEntryAction.CONFLICT,
                mealSummary(incoming), mealSummary(byId))
            byExt != null && byExt == incoming.copy(backendId = byExt.backendId) -> ImportPreviewEntry(
                ImportSection.MEALS, incoming.backendId, ImportEntryAction.ALREADY_PRESENT,
                mealSummary(incoming), mealSummary(byExt))
            byExt != null -> ImportPreviewEntry(
                ImportSection.MEALS, incoming.backendId, ImportEntryAction.CONFLICT,
                mealSummary(incoming), mealSummary(byExt), fusedLocalMealId = byExt.backendId)
            else -> ImportPreviewEntry(
                ImportSection.MEALS, incoming.backendId, ImportEntryAction.NEW,
                mealSummary(incoming), null)
        }
    }

    val plansById = existingPlans.associateBy { it.id }
    val seenPlans = HashSet<String>()
    for (incoming in parsed.plans) {
        if (!seenPlans.add(incoming.id)) { duplicates++; continue }
        val existing = plansById[incoming.id]
        entries += ImportPreviewEntry(
            ImportSection.PLANS, incoming.id,
            when { existing == null -> ImportEntryAction.NEW; existing == incoming -> ImportEntryAction.ALREADY_PRESENT; else -> ImportEntryAction.CONFLICT },
            planSummary(incoming), existing?.let(::planSummary),
        )
    }

    val sessionsById = existingSessions.associateBy { it.id }
    val seenSessions = HashSet<String>()
    for (incoming in parsed.sessions) {
        if (!seenSessions.add(incoming.id)) { duplicates++; continue }
        val existing = sessionsById[incoming.id]
        entries += ImportPreviewEntry(
            ImportSection.SESSIONS, incoming.id,
            when { existing == null -> ImportEntryAction.NEW; existing == incoming -> ImportEntryAction.ALREADY_PRESENT; else -> ImportEntryAction.CONFLICT },
            sessionSummary(incoming), existing?.let(::sessionSummary),
        )
    }

    return ImportPreflight(
        sourceKind = ImportSourceKind.JSON, xlsxReaderConnected = false,
        ok = true, message = result.message, parsed = parsed,
        entries = entries, duplicateRecordsRejected = duplicates,
        excelRejectedRows = 0, excelRejectedSheets = emptyList(),
        excelValidRowsBySection = emptyMap(),
    )
}

/**
 * Preflight strutturale dell'import Excel sui soli fogli
 * dichiarati: nomi ammessi, intestazioni valide secondo le
 * regole dichiarate di P1-24, righe solo con conteggio celle
 * esatto e senza tabulazioni/a-capo. Nessuna riga viene
 * convertita in record: lettore e conversione sono dichiarati
 * non collegati, quindi questo preflight non e' confermabile.
 */
fun buildExcelImportPreflight(declared: List<ExcelSheetInput>): ImportPreflight {
    val rejectedSheets = mutableListOf<String>()
    var rejectedRows = 0
    val validRows = linkedMapOf<ImportSection, Int>()
    val seenNames = HashSet<String>()
    for (sheet in declared) {
        val section = IMPORT_EXCEL_SHEET_SECTIONS[sheet.name]
        val nameError = excelSheetNameError(sheet.name)
        when {
            nameError != null -> rejectedSheets += "«${sheet.name}»: $nameError"
            section == null -> rejectedSheets += "«${sheet.name}»: nome non ammesso per l'import (ammessi: ${IMPORT_EXCEL_SHEET_SECTIONS.keys.joinToString(", ")}), mai mappato a una sezione indovinata"
            !seenNames.add(sheet.name.lowercase()) -> rejectedSheets += "«${sheet.name}»: foglio duplicato, mai unito in silenzio"
            else -> {
                val headersError = excelHeadersError(sheet.headers)
                if (headersError != null) {
                    rejectedSheets += "«${sheet.name}»: $headersError"
                } else {
                    var valid = 0
                    for (row in sheet.rows) {
                        if (row.size == sheet.headers.size && row.none { it.contains('\t') || it.contains('\n') }) valid++
                        else rejectedRows++
                    }
                    validRows[section] = (validRows[section] ?: 0) + valid
                }
            }
        }
    }
    val ok = declared.isNotEmpty() && rejectedSheets.isEmpty()
    return ImportPreflight(
        sourceKind = ImportSourceKind.EXCEL, xlsxReaderConnected = false,
        ok = ok,
        message = when {
            declared.isEmpty() -> "nessun foglio dichiarato: preflight Excel senza contenuto, mai inventato"
            rejectedSheets.isNotEmpty() -> "fogli rifiutati: ${rejectedSheets.joinToString("; ")}"
            else -> "struttura dichiarata valida su ${declared.size} fogli"
        },
        parsed = null, entries = emptyList(), duplicateRecordsRejected = 0,
        excelRejectedRows = rejectedRows, excelRejectedSheets = rejectedSheets,
        excelValidRowsBySection = validRows,
    )
}

/**
 * Decisione di conferma: applicabile SOLO con preflight
 * riuscito, conferma esplicita e ogni conflitto risolto in
 * modo dichiarato. Le liste finali seguono le risoluzioni:
 * NEW e USE_INCOMING scrivono, ALREADY_PRESENT e KEEP_EXISTING
 * no; la fusione pasto dichiara l'id locale da rimuovere solo
 * con USE_INCOMING. Se bloccata, le liste sono vuote.
 */
fun confirmImport(
    preflight: ImportPreflight,
    resolutions: Map<String, ImportConflictResolution>,
    explicitlyConfirmed: Boolean,
): ImportDecision {
    val blocked = mutableListOf<String>()
    if (!preflight.ok) blocked += "preflight non riuscito (${preflight.message})"
    if (preflight.sourceKind == ImportSourceKind.EXCEL)
        blocked += "lettore XLSX e conversione in record non collegati: import Excel non confermabile"
    if (preflight.parsed == null && preflight.sourceKind == ImportSourceKind.JSON)
        blocked += "nessun record letto dal documento"
    if (!explicitlyConfirmed) blocked += "conferma esplicita mancante"
    val unresolved = preflight.conflicts.filter { it.key !in resolutions }
    if (unresolved.isNotEmpty())
        blocked += "${unresolved.size} conflitti senza risoluzione dichiarata: ${unresolved.joinToString(", ") { it.key }}"
    if (blocked.isNotEmpty()) {
        return ImportDecision(
            applied = false, canApply = false, blockedReasons = blocked,
            dailyToWrite = emptyList(), mealsToWrite = emptyList(), mealIdsToDelete = emptyList(),
            plansToWrite = emptyList(), sessionsToWrite = emptyList(),
        )
    }
    val parsed = preflight.parsed!!
    fun wanted(entry: ImportPreviewEntry): Boolean = when (entry.action) {
        ImportEntryAction.NEW -> true
        ImportEntryAction.ALREADY_PRESENT -> false
        ImportEntryAction.CONFLICT -> resolutions[entry.key] == ImportConflictResolution.USE_INCOMING
    }
    val bySection = preflight.entries.groupBy { it.section }
    val dailyKeys = bySection[ImportSection.DAILY].orEmpty().filter(::wanted).map { it.key }.toSet()
    val mealKeys = bySection[ImportSection.MEALS].orEmpty().filter(::wanted).map { it.key }.toSet()
    val planKeys = bySection[ImportSection.PLANS].orEmpty().filter(::wanted).map { it.key }.toSet()
    val sessionKeys = bySection[ImportSection.SESSIONS].orEmpty().filter(::wanted).map { it.key }.toSet()
    return ImportDecision(
        applied = false, canApply = true, blockedReasons = emptyList(),
        dailyToWrite = parsed.daily.distinctBy { it.naturalKey }.filter { it.naturalKey in dailyKeys },
        mealsToWrite = parsed.meals.distinctBy { it.backendId }.filter { it.backendId in mealKeys },
        mealIdsToDelete = preflight.entries.filter {
            it.section == ImportSection.MEALS && it.fusedLocalMealId != null &&
                resolutions[it.key] == ImportConflictResolution.USE_INCOMING
        }.mapNotNull { it.fusedLocalMealId },
        plansToWrite = parsed.plans.distinctBy { it.id }.filter { it.id in planKeys },
        sessionsToWrite = parsed.sessions.distinctBy { it.id }.filter { it.id in sessionKeys },
    )
}

// ---------- Stato schermata Import preflight (passo 149) ----------

/**
 * Stato schermata Import (P1-26): il documento e' SOLO quello
 * DICHIARATO in schermata e salvato in locale, conservato ESATTO;
 * preflight e anteprima sono derivati dalla logica pura
 * [buildJsonImportPreflight] contro l'archivio locale fornito dal
 * chiamante (in app: letto da Room dal ViewModel); la decisione e'
 * derivata da [confirmImport] con le sole risoluzioni DICHIARATE
 * e la conferma esplicita dichiarata. Nessun documento dichiarato
 * = nessun preflight eseguito e nessuna anteprima presunta.
 * Questa sezione NON applica nulla: la decisione produce solo le
 * liste finali (applied sempre false, dichiarato); l'applicazione
 * reale resta il pulsante «Applica import» esistente qui sotto.
 * Il preflight Excel resta strutturale: lettore XLSX e conversione
 * dichiarati non collegati, import Excel mai confermabile.
 */
data class ImportPreflightUiState(
    val declaredDocument: String,
    val preflight: ImportPreflight?,
    val resolutions: Map<String, ImportConflictResolution>,
    val explicitlyConfirmed: Boolean,
    val decision: ImportDecision?,
    val savedMessage: String? = null,
) {
    val hasDeclaredDocument: Boolean get() = declaredDocument.isNotBlank()
    val statusText: String
        get() = preflight?.statusText
            ?: "Nessun documento dichiarato: nessun preflight eseguito e nessuna anteprima presunta; dichiara un backup JSON per vedere preflight, anteprima e conflitti prima di qualsiasi conferma"
}

fun buildImportPreflightUiState(
    declaredDocument: String,
    existingDaily: List<DailyValueRecord>,
    existingMeals: List<FoodMealRecord>,
    existingPlans: List<WorkoutPlanRecord>,
    existingSessions: List<WorkoutSessionRecord>,
    resolutions: Map<String, ImportConflictResolution> = emptyMap(),
    explicitlyConfirmed: Boolean = false,
): ImportPreflightUiState {
    val preflight = if (declaredDocument.isBlank()) null
        else buildJsonImportPreflight(declaredDocument, existingDaily, existingMeals, existingPlans, existingSessions)
    return ImportPreflightUiState(
        declaredDocument = declaredDocument,
        preflight = preflight,
        resolutions = resolutions,
        explicitlyConfirmed = explicitlyConfirmed,
        decision = preflight?.let { confirmImport(it, resolutions, explicitlyConfirmed) },
    )
}

data class ImportDocumentSetResult(val document: String, val reason: String?)

/** Dichiara il documento da importare: vuoto/soli spazi = rifiuto senza modifiche; testo accettato conservato ESATTO, mai corretto (un documento manomesso viene salvato e il preflight ne dichiara il fallimento). */
fun setImportDeclaredDocument(current: String, text: String): ImportDocumentSetResult {
    if (text.isBlank()) return ImportDocumentSetResult(current, "Documento vuoto: dichiarazione rifiutata, nessun documento vuoto viene salvato come dichiarato")
    return ImportDocumentSetResult(text, null)
}

/** Rimuove documento dichiarato, risoluzioni e conferma: nessun documento presente = rifiuto dichiarato. */
fun clearImportDeclaredDocument(current: String): ImportDocumentSetResult {
    if (current.isBlank()) return ImportDocumentSetResult(current, "Nessun documento dichiarato presente: rimozione rifiutata")
    return ImportDocumentSetResult("", null)
}

data class ImportResolutionResult(val resolutions: Map<String, ImportConflictResolution>, val reason: String?)

/** Risolve UN conflitto dichiarato per chiave: chiave che non e' un conflitto del preflight corrente = rifiuto senza modifiche, mai una risoluzione inventata o orfana salvata come valida. */
fun setImportResolution(
    current: Map<String, ImportConflictResolution>,
    preflight: ImportPreflight?,
    key: String,
    resolution: ImportConflictResolution,
): ImportResolutionResult {
    if (preflight == null) return ImportResolutionResult(current, "Nessun preflight attivo: risoluzione rifiutata, dichiara prima un documento")
    if (preflight.conflicts.none { it.key == key }) return ImportResolutionResult(current, "Chiave «$key» non e' un conflitto del preflight corrente: risoluzione rifiutata senza modifiche")
    return ImportResolutionResult(current + (key to resolution), null)
}

/** Rimuove la risoluzione di una chiave: chiave senza risoluzione = rifiuto dichiarato. */
fun removeImportResolution(
    current: Map<String, ImportConflictResolution>,
    key: String,
): ImportResolutionResult {
    if (key !in current) return ImportResolutionResult(current, "Nessuna risoluzione dichiarata per «$key»: rimozione rifiutata")
    return ImportResolutionResult(current - key, null)
}

/** Serializzazione risoluzioni: una riga chiave<TAB>risoluzione per voce, in ordine di chiave. */
fun serializeImportResolutions(resolutions: Map<String, ImportConflictResolution>): String =
    resolutions.entries.sortedBy { it.key }.joinToString("\n") { "${it.key}\t${it.value.name}" }

/** Parse tollerante: righe corrotte, chiavi vuote o risoluzioni sconosciute scartate, mai corrette o inventate. */
fun parseImportResolutions(text: String?): Map<String, ImportConflictResolution> {
    if (text.isNullOrBlank()) return emptyMap()
    val out = linkedMapOf<String, ImportConflictResolution>()
    for (line in text.lines()) {
        val parts = line.split("\t")
        if (parts.size != 2 || parts[0].isBlank()) continue
        val resolution = ImportConflictResolution.entries.firstOrNull { it.name == parts[1] } ?: continue
        out[parts[0]] = resolution
    }
    return out
}

fun serializeImportConfirmation(confirmed: Boolean): String = if (confirmed) "true" else "false"

/** Solo «true» esatto = conferma esplicita presente; qualsiasi altro testo = nessuna conferma, mai presunta. */
fun parseImportConfirmation(text: String?): Boolean = text == "true"

interface ImportPreflightStore {
    fun readDocumentRaw(): String?
    fun writeDocumentRaw(raw: String)
    fun readResolutionsRaw(): String?
    fun writeResolutionsRaw(raw: String)
    fun readConfirmationRaw(): String?
    fun writeConfirmationRaw(raw: String)
}

/** Salvataggio: persiste documento esatto, risoluzioni e conferma dichiarati e restituisce lo stato schermata aggiornato. */
fun persistImportPreflightData(
    store: ImportPreflightStore,
    declaredDocument: String,
    resolutions: Map<String, ImportConflictResolution>,
    explicitlyConfirmed: Boolean,
    existingDaily: List<DailyValueRecord>,
    existingMeals: List<FoodMealRecord>,
    existingPlans: List<WorkoutPlanRecord>,
    existingSessions: List<WorkoutSessionRecord>,
    message: String = "Dati import dichiarati salvati su questo dispositivo",
): ImportPreflightUiState {
    store.writeDocumentRaw(declaredDocument)
    store.writeResolutionsRaw(serializeImportResolutions(resolutions))
    store.writeConfirmationRaw(serializeImportConfirmation(explicitlyConfirmed))
    return buildImportPreflightUiState(declaredDocument, existingDaily, existingMeals, existingPlans, existingSessions, resolutions, explicitlyConfirmed)
        .copy(savedMessage = message)
}

/** Lettura documento dichiarato persistito: testo salvato restituito ESATTO; assente = nessun documento (stringa vuota), mai inventato. */
fun parseImportDeclaredDocument(text: String?): String = text ?: ""
