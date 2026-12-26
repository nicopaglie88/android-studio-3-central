import it.evoluzione.evo4.ui.diagnostica.*
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.ocrDiagnosticText

/**
 * Verifica host lotto 654 (Categoria A, banco prove OCR): l'export
 * testuale del record OCR in Diagnostica. Prima di questo lotto la
 * sezione OCR era solo leggibile a video (screenshot): il banco
 * richiede l'export del record nel formato scritto da
 * ocrDiagnosticText, ri-parsabile senza perdite. Casi: record REALE
 * del 2026-12-26 16:28 (build 902, classificazione FREE_TEXT, 5 blocchi
 * spazzatura verbatim dal caso attesi/caso-muller-telefono-20261226),
 * record LABEL, assenza onesta, punto fisso parse->export->parse.
 */
fun main() {
    // Record reale 16:28: blocchi ML Kit veri (barcode e scritte grandi,
    // la tabella non arrivo' mai al classificatore).
    val realBlocks = listOf(
        "4 Wö61459025613'",
        "Nenet /bega /nengja",
        "21735",
        "Doiko hidrai\narn bde/igiztei",
        "PR",
    )
    val raw = ocrDiagnosticText(realBlocks, PhotoPhotoKind.FREE_TEXT, 1_766_762_400_000L)
    val parsed = parseOcrDiagnostic(raw)
    check(parsed != null && parsed.kind == "FREE_TEXT" && parsed.blocks == realBlocks) {
        "record reale parsabile: $parsed"
    }

    // Export = formato del record: ri-parse identico (nessuna perdita)
    val export = buildOcrExportText(parsed)
    val reparsed = parseOcrDiagnostic(export)
    check(reparsed == parsed) { "roundtrip export senza perdite: $reparsed vs $parsed" }
    check(export == raw.trimEnd('\n')) { "export identico al record scritto (a meno del newline finale):\n$export\n---\n$raw" }
    check(buildOcrExportText(reparsed) == export) { "export punto fisso: esportare l'export non cambia nulla" }

    // Record LABEL (etichetta letta): export conserva classificazione e valori
    val labelBlocks = listOf(
        "Valori nutrizionali medi per 100 g\nBrennwert\nFett\nKohlenhydrate\nEiweiß",
        "286 kJ / 68 kcal\n0,4 g\n3,5 g\n12,4 g",
    )
    val labelParsed = parseOcrDiagnostic(ocrDiagnosticText(labelBlocks, PhotoPhotoKind.LABEL, 1_766_745_600_000L))
    val labelExport = buildOcrExportText(labelParsed)
    check(labelExport.startsWith("kind=LABEL at=1766745600000 blocks=2")) { "intestazione export LABEL: $labelExport" }
    check(labelExport.contains("68 kcal") && labelExport.contains("12,4 g")) { "valori verbatim nell'export: $labelExport" }
    check(parseOcrDiagnostic(labelExport) == labelParsed) { "roundtrip LABEL identico" }

    // Assenza onesta: nessun record inventato
    check(buildOcrExportText(null).contains("nessuna foto registrata")) { "assenza dichiarata, mai inventata" }
    check(parseOcrDiagnostic(buildOcrExportText(null)) == null) { "l'export di assenza non e' un record" }

    // Zero blocchi dichiarati: export coerente col record
    val empty = parseOcrDiagnostic("kind=FREE_TEXT at=1000 blocks=0\n")
    check(buildOcrExportText(empty) == "kind=FREE_TEXT at=1000 blocks=0") { "zero blocchi: ${buildOcrExportText(empty)}" }

    // Stato schermata: l'export entra nello stato insieme alle righe
    val facts = DiagnosticFacts("0.1.0", 45L, "15", 35)
    val state = buildDiagnosticaState(facts, CrashPrefs(), emptyList(), raw)
    check(state.ocrExportText == export) { "stato porta l'export OCR: ${state.ocrExportText}" }
    val emptyState = buildDiagnosticaState(facts, CrashPrefs(), emptyList(), null)
    check(emptyState.ocrExportText.contains("nessuna foto registrata")) { "stato senza foto: export onesto" }

    println("OcrExport654Check OK")
}
