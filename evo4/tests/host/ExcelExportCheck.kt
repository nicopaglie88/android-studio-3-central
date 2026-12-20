import it.evoluzione.evo4.ui.backup.EXCEL_MAX_ROWS
import it.evoluzione.evo4.ui.backup.ExcelExportStore
import it.evoluzione.evo4.ui.backup.ExcelSheetInput
import it.evoluzione.evo4.ui.backup.addExcelSheet
import it.evoluzione.evo4.ui.backup.buildExcelExportPlan
import it.evoluzione.evo4.ui.backup.buildExcelExportUiState
import it.evoluzione.evo4.ui.backup.excelHeadersError
import it.evoluzione.evo4.ui.backup.excelSheetNameError
import it.evoluzione.evo4.ui.backup.isExcelFormulaCell
import it.evoluzione.evo4.ui.backup.parseExcelSheets
import it.evoluzione.evo4.ui.backup.persistExcelExportData
import it.evoluzione.evo4.ui.backup.removeExcelSheet
import it.evoluzione.evo4.ui.backup.serializeExcelSheets

/**
 * Verifica host Export Excel multischeda (P1-24 da mappa checklist
 * R230): piano solo dai fogli dichiarati, nomi/intestazioni secondo
 * le regole Excel dichiarate con rifiuti motivati mai corretti,
 * righe solo con conteggio celle esatto, formule neutralizzate
 * come testo, foglio vuoto dichiarato mai nascosto, writer XLSX
 * reale dichiarato non collegato.
 */
fun main() {
    check(EXCEL_MAX_ROWS == 1_048_576) { "limite righe Excel dichiarato: $EXCEL_MAX_ROWS" }
    check(excelSheetNameError("Diario") == null && excelSheetNameError("Dati: 2026") != null && excelSheetNameError("a".repeat(32)) != null && excelSheetNameError(" ") != null) { "nomi foglio: validi/vietati/troppo lunghi/vuoti" }
    check(excelHeadersError(listOf("Data", "Peso")) == null && excelHeadersError(listOf("Data", "data")) != null && excelHeadersError(listOf("Data", "")) != null && excelHeadersError(emptyList()) != null) { "intestazioni: duplicate senza maiuscole/vuote/assenti rifiutate" }
    check(isExcelFormulaCell("=SOMMA(A1:A2)") && isExcelFormulaCell("  +1+1") && isExcelFormulaCell("@cmd") && isExcelFormulaCell("-5") && !isExcelFormulaCell("2026-12-20") && !isExcelFormulaCell("kg 5") && !isExcelFormulaCell("")) { "celle formula riconosciute dalla regola dichiarata (iniziale =, +, - o @)" }

    val declared = listOf(
        ExcelSheetInput(
            "Diario",
            listOf("Data", "Pasto", "Kcal"),
            listOf(
                listOf("2026-12-19", "Pranzo", "720"),
                listOf("2026-12-20", "=SOMMA(A1:A2)", "650"),
                listOf("2026-12-20", "Cena"),
                listOf("2026-12-20", "Snack\tExtra", "100"),
            ),
        ),
        ExcelSheetInput("Pesi", listOf("Data", "Peso kg"), emptyList()),
        ExcelSheetInput("Dati: grezzi", listOf("X"), listOf(listOf("1"))),
        ExcelSheetInput("diario", listOf("Y"), listOf(listOf("2"))),
        ExcelSheetInput("Scheda vuota nome troppo lungo per excel", listOf("Z"), emptyList()),
    )
    val plan = buildExcelExportPlan(declared)
    check(!plan.writerConnected && plan.statusText.contains("non e' ancora collegata")) { "writer XLSX dichiarato non collegato: ${plan.statusText}" }
    check(plan.sheets.map { it.name } == listOf("Diario", "Pesi")) { "solo fogli validi in ordine dichiarato: ${plan.sheets.map { it.name }}" }
    check(plan.rejectedSheets.size == 3 && plan.rejectedSheets[0].contains("carattere vietato") && plan.rejectedSheets[1].contains("duplicato") && plan.rejectedSheets[2].contains("oltre 31 caratteri")) { "rifiuti foglio motivati: ${plan.rejectedSheets}" }
    val diario = plan.sheets[0]
    check(diario.rows.size == 2 && plan.rejectedRows == 2) { "righe: 2 valide, 2 rifiutate (celle mancanti e tabulazione): ${diario.rows.size}/${plan.rejectedRows}" }
    check(diario.rows[1][1] == "'=SOMMA(A1:A2)" && plan.neutralizedCells == 1) { "formula neutralizzata come testo e conteggiata: ${diario.rows[1][1]}/${plan.neutralizedCells}" }
    check(diario.tsvPreview == "Data\tPasto\tKcal\n2026-12-19\tPranzo\t720\n2026-12-20\t'=SOMMA(A1:A2)\t650") { "anteprima TSV deterministica: ${diario.tsvPreview}" }
    check(plan.sheets[1].emptyDeclared && plan.sheets[1].tsvPreview == "Data\tPeso kg") { "foglio senza righe dichiarato vuoto e mai nascosto: ${plan.sheets[1]}" }

    val empty = buildExcelExportPlan(emptyList())
    check(empty.sheets.isEmpty() && empty.statusText.contains("Nessun foglio dichiarato")) { "nessun foglio dichiarato = nessun foglio inventato: ${empty.statusText}" }
    val allBad = buildExcelExportPlan(listOf(ExcelSheetInput("A/B", listOf("X"), emptyList())))
    check(allBad.sheets.isEmpty() && allBad.rejectedSheets.size == 1 && allBad.statusText.contains("rifiutati")) { "tutti rifiutati dichiarati: ${allBad.statusText}" }

    val coherent = listOf(declared[0].copy(rows = declared[0].rows.take(2)), declared[1])
    val roundtrip = parseExcelSheets(serializeExcelSheets(coherent))
    check(roundtrip == coherent) { "persistenza roundtrip esatta su input coerente: $roundtrip" }
    check(parseExcelSheets(serializeExcelSheets(declared.take(2))) == coherent) { "persistenza tollerante: le righe incoerenti dichiarate non si rileggono, mai corrette" }
    val tolerant = parseExcelSheets("SHEET\tOk\nCOLS\tA\tB\nROW\t1\t2\nROW\t1\nRIGA CORROTTA\nSHEET\nCOLS\tX")
    check(tolerant == listOf(ExcelSheetInput("Ok", listOf("A", "B"), listOf(listOf("1", "2"))))) { "persistenza tollerante: righe incoerenti/corrotte scartate: $tolerant" }

    println("ExcelExportCheck OK: piano multischeda solo dai fogli dichiarati e writer XLSX reale dichiarato non collegato, nomi e intestazioni secondo le regole Excel con rifiuti motivati mai corretti, righe solo con conteggio celle esatto e rifiuti conteggiati, formule neutralizzate come testo, foglio vuoto dichiarato mai nascosto o riempito, persistenza roundtrip/tollerante")

    // Passo 140: stato schermata, aggiunta/rimozione dichiarate e salvataggio via store.
    var stored: String? = null
    val store = object : ExcelExportStore {
        override fun readRaw(): String? = stored
        override fun writeRaw(raw: String) { stored = raw }
    }
    val added = addExcelSheet(emptyList(), "Diario", listOf("Data", "Kcal"),
        listOf(listOf("2026-12-20", "650")))
    check(added.reason == null && added.sheets.size == 1) { "aggiunta foglio valido dichiarata: $added" }
    val dup = addExcelSheet(added.sheets, "diario", listOf("X"), emptyList())
    check(dup.reason != null && dup.sheets == added.sheets) { "duplicato senza maiuscole rifiutato senza modifiche: $dup" }
    val badName = addExcelSheet(added.sheets, "Dati: 2026", listOf("X"), emptyList())
    check(badName.reason != null && badName.sheets == added.sheets) { "nome vietato rifiutato senza modifiche: $badName" }
    val badRow = addExcelSheet(added.sheets, "Pesi", listOf("Data", "Peso"), listOf(listOf("2026-12-20")))
    check(badRow.reason != null && badRow.sheets == added.sheets) { "riga con celle mancanti rifiutata in dichiarazione, mai completata: $badRow" }
    val added2 = addExcelSheet(added.sheets, "Pesi", listOf("Data", "Peso kg"), emptyList())
    check(added2.reason == null && added2.sheets.size == 2) { "secondo foglio (vuoto dichiarato) aggiunto: $added2" }
    val ui = persistExcelExportData(store, added2.sheets)
    check(!ui.writerConnected && !ui.plan.writerConnected && ui.plan.sheets.map { it.name } == listOf("Diario", "Pesi") && ui.plan.sheets[1].emptyDeclared) { "stato schermata: piano dai soli dichiarati, writer non collegato: $ui" }
    check(parseExcelSheets(store.readRaw() ?: "") == added2.sheets) { "salvataggio via store con rilettura esatta dei fogli dichiarati" }
    val removedAbsent = removeExcelSheet(added2.sheets, "Assente")
    check(removedAbsent.reason != null && removedAbsent.sheets == added2.sheets) { "rimozione assente rifiutata: $removedAbsent" }
    val removed = removeExcelSheet(added2.sheets, "Pesi")
    check(removed.reason == null && removed.sheets.map { it.name } == listOf("Diario")) { "rimozione foglio dichiarato: $removed" }
    val uiEmpty = buildExcelExportUiState(emptyList())
    check(uiEmpty.declaredSheets.isEmpty() && uiEmpty.plan.sheets.isEmpty() && uiEmpty.statusText.contains("Nessun foglio dichiarato")) { "schermata senza dichiarazioni: nessun foglio inventato: ${uiEmpty.statusText}" }

    println("ExcelExportCheck OK (passo 140): stato schermata con piano derivato dai soli fogli dichiarati e writer XLSX dichiarato non collegato, aggiunta con nome duplicato/vietato e riga incoerente rifiutati senza modifiche, rimozione con assente rifiutato, salvataggio via store con rilettura esatta dei fogli dichiarati")
}
