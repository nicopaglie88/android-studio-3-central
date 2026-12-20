import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.backup.BACKUP_ROOT_FIELDS
import it.evoluzione.evo4.ui.backup.BACKUP_SCHEMA_VERSION
import it.evoluzione.evo4.ui.backup.JsonSchemaStore
import it.evoluzione.evo4.ui.backup.buildExport
import it.evoluzione.evo4.ui.backup.buildJsonSchemaDocument
import it.evoluzione.evo4.ui.backup.buildJsonSchemaUiState
import it.evoluzione.evo4.ui.backup.clearJsonSchemaDeclaredDocument
import it.evoluzione.evo4.ui.backup.parseJsonDocument
import it.evoluzione.evo4.ui.backup.parseJsonSchemaDeclaredDocument
import it.evoluzione.evo4.ui.backup.persistJsonSchemaData
import it.evoluzione.evo4.ui.backup.setJsonSchemaDeclaredDocument
import it.evoluzione.evo4.ui.backup.validateExportAgainstSchema
import it.evoluzione.evo4.ui.backup.verifyExport

/**
 * Verifica host Export JSON con schema/versione (P1-25 da mappa
 * checklist R230): schema dichiarato specchio dell'export reale,
 * documento schema deterministico, validazione strutturale con
 * errori motivati per percorso, costanti formato/versione,
 * conteggi incrociati con le sezioni, campi sconosciuti
 * conteggiati e mai trattati come noti, checksum controllato
 * solo come tipo (integrita' resta di verifyExport).
 */
fun main() {
    // Documento schema deterministico e ancorato a formato/versione reali.
    val schemaDoc = buildJsonSchemaDocument()
    check(schemaDoc == buildJsonSchemaDocument()) { "documento schema deterministico" }
    check(BACKUP_SCHEMA_VERSION == 1 && schemaDoc.contains("\"schema\":\"evo4-backup-schema\"") && schemaDoc.contains("\"format\":\"evo4-backup\"") && schemaDoc.contains("\"version\":1")) { "schema ancorato a nome/formato/versione dichiarati: $schemaDoc" }
    check(parseJsonDocument(schemaDoc) != null) { "documento schema e' JSON valido per il parser interno" }
    check(BACKUP_ROOT_FIELDS.map { it.name } == listOf("app", "format", "version", "exportedAt", "counts", "daily", "meals", "plans", "sessions", "checksum")) { "campioni radice dichiarati in ordine di export: ${BACKUP_ROOT_FIELDS.map { it.name }}" }
    check(parseJsonDocument("") == null && parseJsonDocument("testo libero") == null && parseJsonDocument("{\"a\":}") == null && parseJsonDocument("[1,2") == null) { "parser: testi non JSON rifiutati, mai corretti" }

    // Export reale da buildExport: deve essere conforme allo schema dichiarato.
    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val snapshots = listOf(
        snap("2026-12-18", "weight_kg" to 82.4, "steps" to 24110.0),
        snap("2026-12-16", "weight_kg" to 82.9),
    )
    val pranzo = FoodMealRecord("m1", "2026-12-14", "pranzo", "app", null, "m1",
        listOf(FoodItemRecord("Pasta integrale", 100.0, "g", 472.0, 35.9, 60.0, 10.0, null, null)))
    val plan = WorkoutPlanRecord("p1", "Forza", null, true, "2026-12-01T10:00:00Z", "2026-12-01T10:00:00Z",
        listOf(PlanDayRecord(0, "Giorno A", listOf(PlanExerciseRecord(0, "Panca", 4, "8-10", 60.0, 90, null)))))
    val session = WorkoutSessionRecord("s1", "p1", 0, "Giorno A", "2026-12-15", null, null, SessionStatus.COMPLETED, null,
        listOf(SessionExerciseRecord(0, "Panca", null, null,
            listOf(ExerciseSetRecord(0, 10, 60.0, true, null)))))
    val export = buildExport(snapshots, listOf(DayDiary("2026-12-14", listOf(pranzo))), listOf(plan), listOf(session), "2026-12-19T15:00:00Z")
    check(verifyExport(export.exportJson).ok) { "fixture: export reale integro per verifyExport" }
    val ok = validateExportAgainstSchema(export.exportJson)
    check(ok.valid && ok.errors.isEmpty() && ok.unknownFields == 0) { "export reale conforme allo schema dichiarato: ${ok.errors}" }
    check(ok.checkedRecords == 6) { "record controllati: 3 daily + 1 pasto + 1 scheda + 1 seduta = 6, trovati ${ok.checkedRecords}" }
    check(ok.statusText.contains("conforme") && ok.statusText.contains("checksum")) { "stato onesto: conformita' strutturale distinta dall'integrita': ${ok.statusText}" }

    // Tipo diverso dallo schema: valore numerico come stringa.
    val wrongType = validateExportAgainstSchema(export.exportJson.replace("\"value\":82.4", "\"value\":\"82.4\""))
    check(!wrongType.valid && wrongType.errors.any { it.startsWith("daily[") && it.contains(".value") }) { "tipo errato rifiutato con percorso: ${wrongType.errors}" }

    // Campo obbligatorio mancante.
    val missing = validateExportAgainstSchema(export.exportJson.replaceFirst(",\"source\":\"health_connect\"", ""))
    check(!missing.valid && missing.errors.any { it.contains("source") && it.contains("obbligatorio") }) { "obbligatorio mancante rifiutato: ${missing.errors}" }

    // Null dove lo schema non lo ammette (code), ammesso dove dichiarato (unit e' gia' null nella fixture).
    val nullBad = validateExportAgainstSchema(export.exportJson.replaceFirst("\"code\":\"steps\"", "\"code\":null"))
    check(!nullBad.valid && nullBad.errors.any { it.contains("code") }) { "null non ammesso rifiutato: ${nullBad.errors}" }

    // Versione diversa: nessuna compatibilita' presunta.
    val v2 = validateExportAgainstSchema(export.exportJson.replace("\"version\":1", "\"version\":2"))
    check(!v2.valid && v2.errors.any { it.startsWith("version:") }) { "versione diversa rifiutata dichiarata: ${v2.errors}" }

    // Conteggi che non tornano con le sezioni.
    val badCounts = validateExportAgainstSchema(export.exportJson.replace("\"dailyValues\":3", "\"dailyValues\":4"))
    check(!badCounts.valid && badCounts.errors.any { it.startsWith("counts.dailyValues") }) { "conteggi incrociati non coerenti rifiutati: ${badCounts.errors}" }
    val badItems = validateExportAgainstSchema(export.exportJson.replace("\"items\":1", "\"items\":2"))
    check(!badItems.valid && badItems.errors.any { it.startsWith("counts.items") }) { "conteggio voci incrociato rifiutato: ${badItems.errors}" }

    // Campo sconosciuto: segnalato e conteggiato, mai trattato come noto, documento resta conforme.
    val unknown = validateExportAgainstSchema(export.exportJson.replaceFirst("{\"app\":", "{\"futuro\":1,\"app\":"))
    check(unknown.valid && unknown.unknownFields == 1 && unknown.statusText.contains("non dichiarati")) { "campo sconosciuto conteggiato e segnalato: $unknown" }

    // Checksum malformato come tipo dichiarato (integrita' resta di verifyExport).
    val badChecksum = validateExportAgainstSchema(export.exportJson.replace(Regex("\"checksum\":\"[0-9a-f]{64}\""), "\"checksum\":\"xyz\""))
    check(!badChecksum.valid && badChecksum.errors.any { it.startsWith("checksum:") }) { "checksum non esadecimale rifiutato come tipo: ${badChecksum.errors}" }

    // Testo non JSON e radice non oggetto.
    check(!validateExportAgainstSchema("non json").valid) { "testo libero rifiutato" }
    check(!validateExportAgainstSchema("[1,2,3]").valid) { "radice array rifiutata" }
    check(!validateExportAgainstSchema("{}").valid) { "oggetto vuoto rifiutato: tutti gli obbligatori mancanti" }

    println("JsonSchemaCheck OK: schema dichiarato specchio dell'export reale con documento schema deterministico, validazione strutturale con errori motivati per percorso e null ammesso solo dove dichiarato, costanti formato/versione senza compatibilita' presunta, conteggi incrociati con le sezioni, campi sconosciuti conteggiati e mai trattati come noti, checksum controllato solo come tipo con integrita' riservata a verifyExport")

    // Passo 144: stato schermata, dichiarazione/rimozione dichiarate e salvataggio via store.
    var stored: String? = null
    val store = object : JsonSchemaStore {
        override fun readRaw(): String? = stored
        override fun writeRaw(raw: String) { stored = raw }
    }
    val uiEmpty = buildJsonSchemaUiState("")
    check(uiEmpty.validation == null && !uiEmpty.hasDeclaredDocument && uiEmpty.schemaDocument == schemaDoc && uiEmpty.statusText.contains("Nessun documento dichiarato")) { "schermata senza documento: nessuna validazione e nessuna conformita' presunta: ${uiEmpty.statusText}" }
    val blankSet = setJsonSchemaDeclaredDocument("", "   ")
    check(blankSet.reason != null && blankSet.document.isEmpty()) { "documento vuoto rifiutato senza modifiche: $blankSet" }
    val setOk = setJsonSchemaDeclaredDocument("", export.exportJson)
    check(setOk.reason == null && setOk.document == export.exportJson) { "documento dichiarato conservato esatto, mai corretto: $setOk" }
    val uiOk = persistJsonSchemaData(store, setOk.document)
    check(uiOk.validation?.valid == true && uiOk.validation?.checkedRecords == 6 && uiOk.hasDeclaredDocument) { "stato schermata: validazione derivata dal solo documento dichiarato: $uiOk" }
    check(parseJsonSchemaDeclaredDocument(store.readRaw()) == export.exportJson) { "salvataggio via store con rilettura esatta del documento dichiarato" }
    check(parseJsonSchemaDeclaredDocument(null).isEmpty()) { "store vuoto = nessun documento dichiarato, mai inventato" }
    val uiBad = buildJsonSchemaUiState(export.exportJson.replace("\"version\":1", "\"version\":2"))
    check(uiBad.validation?.valid == false && uiBad.validation?.errors?.any { it.startsWith("version:") } == true) { "documento non conforme salvato e dichiarato con errori, mai nascosto: ${uiBad.validation}" }
    val clearAbsent = clearJsonSchemaDeclaredDocument("")
    check(clearAbsent.reason != null && clearAbsent.document.isEmpty()) { "rimozione senza documento rifiutata: $clearAbsent" }
    val cleared = clearJsonSchemaDeclaredDocument(export.exportJson)
    check(cleared.reason == null && cleared.document.isEmpty() && buildJsonSchemaUiState(cleared.document).validation == null) { "rimozione documento dichiarato: $cleared" }

    println("JsonSchemaCheck OK (passo 144): stato schermata con schema deterministico e validazione derivata dal solo documento dichiarato e mai presunta senza documento, dichiarazione vuota rifiutata senza modifiche e documento conservato esatto con non conformita' dichiarate mai nascoste, rimozione con assente rifiutato, salvataggio via store con rilettura esatta del documento dichiarato")
}
