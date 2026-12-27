import it.evoluzione.evo4.ui.diagnostica.*
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.ocrDiagnosticText

/**
 * Verifica host lotto 620 (E4-ter): la Diagnostica LEGGE il record OCR
 * scritto dal lotto 617 (prima di questo lotto nessun codice lo leggeva:
 * canale cieco, rilievo della verifica remota 2026-12-26 12:34-12:45).
 * Roundtrip col formato reale di ocrDiagnosticText, parse tollerante,
 * righe verbatim (i numeri sono il dato), vuoto dichiarato onesto,
 * stato schermata che conserva la sezione OCR anche dopo il salvataggio
 * delle preferenze crash.
 */
fun main() {
    // Record reale: blocchi in stile ML Kit dell'etichetta Mueller
    // (layout a colonne: nomi in un blocco, valori in un altro).
    val blocks = listOf(
        "Valori nutrizionali medi per 100 g\nBrennwert\nFett\ndavon gesättigte Fettsäuren\nKohlenhydrate\ndavon Zucker\nEiweiß\nSalz",
        "286 kJ / 68 kcal\n0,4 g\n0,2 g\n3,5 g\n3,1 g\n12,4 g\n0,15 g",
    )
    val raw = ocrDiagnosticText(blocks, PhotoPhotoKind.LABEL, 1_766_745_600_000L)

    // Roundtrip: kind, istante e blocchi identici all'originale
    val parsed = parseOcrDiagnostic(raw)
    check(parsed != null) { "record reale deve essere leggibile: $raw" }
    check(parsed!!.kind == "LABEL") { "classificazione preservata: ${parsed.kind}" }
    check(parsed.atMillis == 1_766_745_600_000L) { "istante preservato: ${parsed.atMillis}" }
    check(parsed.blocks == blocks) { "blocchi verbatim: ${parsed.blocks}" }

    // Righe: intestazione con classificazione e conteggio, valori NON redatti
    val lines = ocrDiagnosticLines(parsed)
    check(lines.first().startsWith("Classificazione: LABEL")) { "intestazione classificazione: ${lines.first()}" }
    check(lines.first().contains("2 blocchi OCR")) { "conteggio blocchi dichiarato: ${lines.first()}" }
    val joined = lines.joinToString("\n")
    check(joined.contains("68 kcal") && joined.contains("12,4 g")) { "valori etichetta verbatim (i numeri sono il dato): $joined" }
    check(joined.contains("— Blocco 1 —") && joined.contains("— Blocco 2 —")) { "blocchi numerati: $joined" }

    // Vuoti onesti: nessun record, record vuoto, intestazione illeggibile
    check(parseOcrDiagnostic(null) == null) { "assenza = null" }
    check(parseOcrDiagnostic("") == null && parseOcrDiagnostic("   ") == null) { "vuoto = null" }
    check(parseOcrDiagnostic("testo qualsiasi\n--- block 0 ---\nfoo") == null) { "intestazione illeggibile = null, mai inventata" }
    check(ocrDiagnosticLines(null).single().contains("nessuna foto registrata")) { "assenza dichiarata onesta" }

    // Classificazione LABEL_UNREADABLE resta leggibile (caso E4)
    val unreadable = parseOcrDiagnostic(ocrDiagnosticText(listOf("testo sfocato"), PhotoPhotoKind.LABEL_UNREADABLE, 5L))
    check(unreadable?.kind == "LABEL_UNREADABLE") { "LABEL_UNREADABLE leggibile: $unreadable" }

    // Blocchi dichiarati ma assenti: dichiarati, non inventati
    val noBlocks = parseOcrDiagnostic("kind=FREE_TEXT at=1000 blocks=0\n")
    check(noBlocks != null && noBlocks.blocks.isEmpty()) { "zero blocchi parse: $noBlocks" }
    check(ocrDiagnosticLines(noBlocks).any { it.contains("Nessun blocco OCR") }) { "zero blocchi dichiarato" }

    // Stato schermata: la sezione OCR entra nello stato e SOPRAVVIVE al
    // salvataggio delle preferenze crash (regressione: rebuild senza record)
    val facts = DiagnosticFacts("0.1.0", 45L, "15", 35)
    val state = buildDiagnosticaState(facts, CrashPrefs(), emptyList(), raw)
    check(state.ocrLines.any { it.contains("Classificazione: LABEL") }) { "stato con sezione OCR: ${state.ocrLines}" }
    class MemStore(var raw: String? = null) : DiagnosticaStore {
        override fun readRaw(): String? = raw
        override fun writeRaw(raw: String) { this.raw = raw }
    }
    val saved = saveCrashPrefs(MemStore(), CrashPrefs(true), facts, emptyList(), "ok", records = DiagnosticRecords(ocrRecord = raw))
    check(saved.ocrLines == state.ocrLines) { "sezione OCR conservata dopo salvataggio prefs" }
    val stateNoOcr = buildDiagnosticaState(facts, CrashPrefs(), emptyList())
    check(stateNoOcr.ocrLines.single().contains("nessuna foto registrata")) { "default senza canale = dichiarato" }

    println("OcrDiagnostic620Check OK: record OCR 617 finalmente letto (roundtrip verbatim, " +
        "classificazione e blocchi in Diagnostica), vuoti e illeggibili dichiarati onesti, " +
        "sezione conservata nei rebuild dello stato")
}
