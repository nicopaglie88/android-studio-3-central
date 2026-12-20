package it.evoluzione.evo4.ui.backup

/**
 * Logica pura EXPORT EXCEL MULTISCHEDA (checklist P1-24:
 * «Export Excel multischeda»). Estende la sezione Backup/Export
 * (backup JSON completo gia' esistente in [buildExport]) con il
 * PIANO dichiarato dell'export in fogli multipli.
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API in questo file e NESSUN writer XLSX
 *   reale collegato ([ExcelExportPlan.writerConnected] sempre
 *   false, dichiarato): questa logica produce solo il piano dei
 *   fogli e un'anteprima TSV deterministica per foglio; la
 *   generazione del file .xlsx reale e la sua condivisione sono
 *   dichiarate NON ancora collegate, mai presunte fatte;
 * - i fogli, le intestazioni e le righe sono SOLO quelli
 *   DICHIARATI dal chiamante: nessun foglio, nessuna colonna e
 *   nessun valore vengono inventati; un foglio dichiarato senza
 *   righe resta nel piano come foglio VUOTO dichiarato, mai
 *   nascosto e mai riempito;
 * - NOME FOGLIO secondo le regole Excel dichiarate: 1–31
 *   caratteri e nessuno dei caratteri vietati \ / ? * [ ] : —
 *   nome non valido = foglio RIFIUTATO con motivo dichiarato,
 *   mai corretto in silenzio; nomi duplicati (confronto senza
 *   distinzione maiuscole/minuscole, come Excel) = il secondo
 *   e' rifiutato dichiarato, mai rinominato in silenzio;
 * - INTESTAZIONI: almeno una colonna, nessuna cella vuota e
 *   nessun duplicato (senza distinzione maiuscole/minuscole):
 *   intestazioni non valide = foglio rifiutato con motivo;
 * - RIGHE: una riga e' valida solo se ha ESATTAMENTE tante
 *   celle quante le intestazioni: righe con celle in piu' o in
 *   meno = rifiutate e conteggiate, mai completate con vuoti
 *   ne' tagliate; celle con tabulazioni o a-capo = riga
 *   rifiutata (il formato di anteprima TSV non le rappresenta),
 *   mai sanificate in silenzio;
 * - FORMULE: una cella che inizia (dopo gli spazi) con =, +, -
 *   o @ verrebbe interpretata da Excel come formula: viene
 *   NEUTRALIZZATA come testo dichiarato con apice iniziale e
 *   conteggiata, mai emessa come formula attiva;
 * - LIMITE RIGHE dichiarato [EXCEL_MAX_ROWS] (1.048.576, limite
 *   reale di un foglio Excel, intestazione inclusa): foglio
 *   oltre il limite = rifiutato dichiarato, mai troncato.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Limite reale di righe per foglio Excel, intestazione inclusa. */
const val EXCEL_MAX_ROWS: Int = 1_048_576

/** Lunghezza massima reale del nome di un foglio Excel. */
const val EXCEL_MAX_SHEET_NAME: Int = 31

/** Caratteri vietati da Excel nei nomi dei fogli. */
val EXCEL_FORBIDDEN_SHEET_CHARS: List<Char> = listOf('\\', '/', '?', '*', '[', ']', ':')

/** Foglio dichiarato dal chiamante: nome, intestazioni e righe di soli valori dichiarati. */
data class ExcelSheetInput(
    val name: String,
    val headers: List<String>,
    val rows: List<List<String>> = emptyList(),
)

/** Foglio valido del piano: valori gia' validati e formule neutralizzate come testo. */
data class ExcelSheetPlan(
    val name: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    /** True se il foglio dichiarato non ha righe: vuoto dichiarato, mai nascosto. */
    val emptyDeclared: Boolean,
    /** Anteprima TSV deterministica (intestazione + righe, celle separate da tabulazione). */
    val tsvPreview: String,
)

data class ExcelExportPlan(
    /** Writer XLSX reale: sempre false in questa logica, dichiarato non collegato. */
    val writerConnected: Boolean,
    /** Fogli validi in ordine dichiarato. */
    val sheets: List<ExcelSheetPlan>,
    /** Motivi dichiarati dei fogli rifiutati, in ordine di dichiarazione. */
    val rejectedSheets: List<String>,
    /** Righe rifiutate nei fogli validi (conteggio celle errato o caratteri non rappresentabili). */
    val rejectedRows: Int,
    /** Celle neutralizzate da formula a testo dichiarato. */
    val neutralizedCells: Int,
    val statusText: String,
)

/** Motivo di rifiuto del nome foglio, o null se il nome e' valido secondo le regole dichiarate. */
fun excelSheetNameError(name: String): String? = when {
    name.isBlank() -> "nome vuoto"
    name.length > EXCEL_MAX_SHEET_NAME -> "nome oltre $EXCEL_MAX_SHEET_NAME caratteri"
    name.any { it in EXCEL_FORBIDDEN_SHEET_CHARS } -> "nome con carattere vietato (\\ / ? * [ ] :)"
    else -> null
}

/** Motivo di rifiuto delle intestazioni, o null se valide secondo le regole dichiarate. */
fun excelHeadersError(headers: List<String>): String? = when {
    headers.isEmpty() -> "nessuna colonna dichiarata"
    headers.any { it.isBlank() } -> "intestazione vuota"
    headers.map { it.trim().lowercase() }.distinct().size != headers.size -> "intestazioni duplicate"
    headers.any { it.contains('\t') || it.contains('\n') } -> "intestazione con tabulazione o a-capo"
    else -> null
}

/** True se la cella verrebbe letta da Excel come formula (inizia con =, +, - o @ dopo gli spazi). */
fun isExcelFormulaCell(cell: String): Boolean {
    val t = cell.trimStart()
    return t.isNotEmpty() && (t[0] == '=' || t[0] == '+' || t[0] == '-' || t[0] == '@')
}

/** Neutralizza una cella formula come testo dichiarato (apice iniziale); le altre restano invariate. */
fun neutralizeExcelCell(cell: String): String = if (isExcelFormulaCell(cell)) "'$cell" else cell

/**
 * Costruisce il piano di export multischeda dai soli fogli
 * dichiarati. Fogli/righe non validi sono rifiutati e conteggiati
 * con motivo, mai corretti; il writer XLSX reale resta dichiarato
 * non collegato.
 */
fun buildExcelExportPlan(declared: List<ExcelSheetInput>): ExcelExportPlan {
    val sheets = mutableListOf<ExcelSheetPlan>()
    val rejectedSheets = mutableListOf<String>()
    var rejectedRows = 0
    var neutralized = 0
    val seenNames = mutableSetOf<String>()
    for (input in declared) {
        val label = input.name.ifBlank { "(senza nome)" }
        val nameError = excelSheetNameError(input.name)
        if (nameError != null) {
            rejectedSheets += "$label: $nameError"
            continue
        }
        if (!seenNames.add(input.name.lowercase())) {
            rejectedSheets += "$label: nome duplicato (Excel non distingue maiuscole/minuscole)"
            continue
        }
        val headersError = excelHeadersError(input.headers)
        if (headersError != null) {
            rejectedSheets += "$label: $headersError"
            continue
        }
        if (input.rows.size + 1 > EXCEL_MAX_ROWS) {
            rejectedSheets += "$label: oltre il limite di $EXCEL_MAX_ROWS righe per foglio"
            continue
        }
        val validRows = mutableListOf<List<String>>()
        for (row in input.rows) {
            if (row.size != input.headers.size || row.any { it.contains('\t') || it.contains('\n') }) {
                rejectedRows++
                continue
            }
            validRows += row.map { cell ->
                if (isExcelFormulaCell(cell)) {
                    neutralized++
                    neutralizeExcelCell(cell)
                } else {
                    cell
                }
            }
        }
        val tsv = buildString {
            append(input.headers.joinToString("\t"))
            for (row in validRows) {
                append('\n')
                append(row.joinToString("\t"))
            }
        }
        sheets += ExcelSheetPlan(input.name, input.headers, validRows, validRows.isEmpty(), tsv)
    }
    val statusText = when {
        declared.isEmpty() ->
            "Nessun foglio dichiarato: nessun export Excel da preparare e nessun foglio inventato; la generazione del file .xlsx reale non e' ancora collegata"
        sheets.isEmpty() ->
            "Tutti i ${declared.size} fogli dichiarati sono stati rifiutati con motivo dichiarato; la generazione del file .xlsx reale non e' ancora collegata"
        else ->
            "Piano Excel dichiarato: ${sheets.size} fogli validi su ${declared.size} dichiarati, ${sheets.sumOf { it.rows.size }} righe; la generazione del file .xlsx reale non e' ancora collegata"
    }
    return ExcelExportPlan(false, sheets, rejectedSheets, rejectedRows, neutralized, statusText)
}

/**
 * Serializza i fogli dichiarati (formato a righe con tabulazioni:
 * SHEET, COLS, ROW). Celle con tabulazioni/a-capo non sono
 * rappresentabili e vengono scartate in lettura, mai corrette.
 */
fun serializeExcelSheets(sheets: List<ExcelSheetInput>): String =
    sheets.joinToString("\n") { sheet ->
        buildString {
            append("SHEET\t").append(sheet.name)
            append("\nCOLS\t").append(sheet.headers.joinToString("\t"))
            for (row in sheet.rows) {
                append("\nROW\t").append(row.joinToString("\t"))
            }
        }
    }

// ---------- Stato schermata Export Excel (passo 140) ----------

/**
 * Stato schermata Export Excel (P1-24): i fogli sono SOLO quelli
 * DICHIARATI in questa schermata e salvati in locale; il piano e'
 * derivato dalla logica pura [buildExcelExportPlan]; il writer
 * XLSX reale NON e' collegato (writerConnected=false dichiarato):
 * nessun file .xlsx viene generato o condiviso da questa
 * schermata, mai presunto fatto.
 */
data class ExcelExportUiState(
    /** Fogli DICHIARATI in schermata, in ordine di dichiarazione. */
    val declaredSheets: List<ExcelSheetInput>,
    /** Piano derivato dai soli fogli dichiarati. */
    val plan: ExcelExportPlan,
    val writerConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = plan.statusText
}

/** Stato schermata dai soli fogli dichiarati: nessun foglio inventato, writer dichiarato non collegato. */
fun buildExcelExportUiState(declaredSheets: List<ExcelSheetInput>): ExcelExportUiState =
    ExcelExportUiState(declaredSheets, buildExcelExportPlan(declaredSheets), writerConnected = false)

data class ExcelSheetAddResult(
    val sheets: List<ExcelSheetInput>,
    val reason: String?,
)

/**
 * Dichiara un nuovo foglio: nome e intestazioni devono superare
 * le stesse regole Excel del piano (nome valido e non duplicato
 * senza distinzione maiuscole, intestazioni valide) e ogni riga
 * dichiarata deve avere esattamente tante celle quante le
 * intestazioni e nessuna tabulazione/a-capo — cosi' il foglio
 * salvato si rilegge sempre esatto; in caso contrario rifiuto
 * dichiarato senza modifiche, mai correzioni in silenzio.
 */
fun addExcelSheet(
    current: List<ExcelSheetInput>,
    name: String,
    headers: List<String>,
    rows: List<List<String>>,
): ExcelSheetAddResult {
    val cleanName = name.trim()
    excelSheetNameError(cleanName)?.let {
        return ExcelSheetAddResult(current, "Nome foglio «$cleanName»: $it — dichiarazione rifiutata, mai corretta")
    }
    if (current.any { it.name.lowercase() == cleanName.lowercase() }) {
        return ExcelSheetAddResult(current, "Nome foglio «$cleanName» duplicato (Excel non distingue maiuscole/minuscole): dichiarazione rifiutata, mai rinominata")
    }
    excelHeadersError(headers)?.let {
        return ExcelSheetAddResult(current, "Intestazioni del foglio «$cleanName»: $it — dichiarazione rifiutata")
    }
    val badRow = rows.indexOfFirst { row ->
        row.size != headers.size || row.any { c -> c.contains('\t') || c.contains('\n') }
    }
    if (badRow >= 0) {
        return ExcelSheetAddResult(current, "Riga ${badRow + 1} del foglio «$cleanName» non valida (serve esattamente ${headers.size} celle e nessuna tabulazione o a-capo): dichiarazione rifiutata, mai completata o tagliata")
    }
    return ExcelSheetAddResult(current + ExcelSheetInput(cleanName, headers, rows), null)
}

data class ExcelSheetRemoveResult(
    val sheets: List<ExcelSheetInput>,
    val reason: String?,
)

/** Rimuove un foglio dichiarato per nome esatto: assente = rifiuto dichiarato, nessuna modifica. */
fun removeExcelSheet(current: List<ExcelSheetInput>, name: String): ExcelSheetRemoveResult {
    if (current.none { it.name == name }) {
        return ExcelSheetRemoveResult(current, "Foglio «$name» non presente tra quelli dichiarati: rimozione rifiutata")
    }
    return ExcelSheetRemoveResult(current.filterNot { it.name == name }, null)
}

interface ExcelExportStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Salvataggio: persiste i soli fogli dichiarati e restituisce lo stato schermata aggiornato. */
fun persistExcelExportData(
    store: ExcelExportStore,
    declaredSheets: List<ExcelSheetInput>,
    message: String = "Fogli Excel dichiarati salvati su questo dispositivo",
): ExcelExportUiState {
    store.writeRaw(serializeExcelSheets(declaredSheets))
    return buildExcelExportUiState(declaredSheets).copy(savedMessage = message)
}

/** Lettura tollerante di [serializeExcelSheets]: righe corrotte o incoerenti scartate, mai corrette. */
fun parseExcelSheets(text: String): List<ExcelSheetInput> {
    val out = mutableListOf<ExcelSheetInput>()
    var name: String? = null
    var headers: List<String>? = null
    val rows = mutableListOf<List<String>>()
    fun flush() {
        val n = name
        val h = headers
        if (n != null && h != null) out += ExcelSheetInput(n, h, rows.toList())
        name = null
        headers = null
        rows.clear()
    }
    for (line in text.lines()) {
        if (line.isBlank()) continue
        val parts = line.split("\t")
        when (parts[0]) {
            "SHEET" -> {
                flush()
                if (parts.size == 2) name = parts[1]
            }
            "COLS" -> if (name != null && parts.size >= 2) headers = parts.drop(1)
            "ROW" -> {
                val h = headers
                if (h != null && parts.size - 1 == h.size) rows += parts.drop(1)
            }
        }
    }
    flush()
    return out
}
