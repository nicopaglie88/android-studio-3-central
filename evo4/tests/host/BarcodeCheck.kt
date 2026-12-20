import it.evoluzione.evo4.ui.barcode.*
import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients

/**
 * Verifica host barcode e lookup locale (P1-15): validazione GTIN
 * con cifra di controllo GS1, normalizzazione UPC-A dichiarata,
 * lookup solo nel catalogo locale con non-trovato dichiarato e
 * nessun valore inventato, associazione dichiarata e idempotente,
 * storico senza duplicati, persistenza tollerante.
 */
fun main() {
    // Validazione formati e cifra di controllo
    val ean13 = parseBarcode("8000500310427")
    check(ean13.valid && ean13.format == BarcodeFormat.EAN13 && ean13.gtin == "8000500310427" && !ean13.normalizedFromUpc) { "EAN-13: $ean13" }
    check(parseBarcode("12345670").format == BarcodeFormat.EAN8) { "EAN-8" }
    check(parseBarcode("12345678901231").format == BarcodeFormat.GTIN14) { "GTIN-14" }
    check(parseBarcode("8000500310428").reason!!.contains("Cifra di controllo")) { "check digit errata rifiutata" }
    check(parseBarcode("80005003104").reason!!.contains("Lunghezza")) { "lunghezza rifiutata" }
    check(parseBarcode("80005003104A7").reason!!.contains("non numerici")) { "lettere rifiutate" }
    check(parseBarcode("  ").reason!!.contains("vuoto")) { "vuoto rifiutato" }
    check(parseBarcode("8000 5003 1042 7").valid) { "separatori spazi rimossi" }

    // UPC-A normalizzato a EAN-13, dichiarato
    val upc = parseBarcode("036000291452")
    check(upc.valid && upc.normalizedFromUpc && upc.gtin == "0036000291452" && upc.format == BarcodeFormat.EAN13) { "UPC-A normalizzato: $upc" }

    // Lookup solo locale: trovato, non trovato dichiarato, invalido
    val nutrients = LabelNutrients(539.0, 6.3, 57.5, 56.3, 30.9, 10.6, 3.4, 0.107, null)
    val catalog = listOf(BarcodeFood("8000500310427", "Crema spalmabile", nutrients))
    val found = lookupBarcode("8000500310427", catalog)
    check(found.outcome == BarcodeLookupOutcome.TROVATO && found.food?.name == "Crema spalmabile") { "trovato: $found" }
    check(lookupBarcode("036000291452", listOf(BarcodeFood("0036000291452", "Burro di arachidi", nutrients))).outcome == BarcodeLookupOutcome.TROVATO) { "lookup via UPC normalizzato" }
    val missing = lookupBarcode("12345670", catalog)
    check(missing.outcome == BarcodeLookupOutcome.NON_TROVATO && missing.food == null && missing.statusText.contains("nessuna ricerca in rete")) { "non trovato onesto: $missing" }
    check(lookupBarcode("123", catalog).outcome == BarcodeLookupOutcome.CODICE_NON_VALIDO) { "invalido dichiarato" }

    // Associazione dichiarata, validata e idempotente per codice
    val assoc = associateBarcodeFood(emptyList(), "12345670", "Snack", nutrients)
    check(assoc.reason == null && assoc.catalog.size == 1 && assoc.catalog[0].gtin == "12345670") { "associazione: $assoc" }
    val replaced = associateBarcodeFood(assoc.catalog, "12345670", "Snack nuovo nome", nutrients)
    check(replaced.catalog.size == 1 && replaced.catalog[0].name == "Snack nuovo nome") { "riassociazione sostituisce, mai duplica: $replaced" }
    check(associateBarcodeFood(emptyList(), "12345671", "Snack", nutrients).reason != null) { "codice invalido rifiutato" }
    check(associateBarcodeFood(emptyList(), "12345670", " ", nutrients).reason != null) { "nome vuoto rifiutato" }
    check(associateBarcodeFood(emptyList(), "12345670", "Snack", nutrients.copy(kcalPer100 = 1200.0)).reason != null) { "fuori intervallo rifiutato" }
    check(associateBarcodeFood(emptyList(), "12345670", "Snack", nutrients.copy(sugarsG = 90.0)).reason != null) { "incoerente rifiutato" }
    check(associateBarcodeFood(emptyList(), "12345670", "Snack", LabelNutrients(null, null, null, null, null, null, null, null, null)).reason != null) { "nessun valore dichiarato rifiutato" }
    val removed = removeBarcodeFood(assoc.catalog, "12345670")
    check(removed.reason == null && removed.catalog.isEmpty()) { "rimozione: $removed" }
    check(removeBarcodeFood(assoc.catalog, "8000500310427").reason!!.contains("non presente")) { "rimozione assente rifiutata" }

    // Storico: registrazione, replay senza duplicato, conteggi onesti
    val (h1, r1) = recordBarcodeScan(emptyList(), "8000500310427", true, 1_000L)
    check(r1 == null && h1.size == 1) { "prima scansione: $h1" }
    val (h2, _) = recordBarcodeScan(h1, "8000500310427", true, 1_000L)
    check(h2.size == 1) { "replay stesso codice+istante: nessun duplicato" }
    val (h3, _) = recordBarcodeScan(h2, "12345670", false, 2_000L)
    val state = buildBarcodeHistoryState(h3)
    check(state.foundCount == 1 && state.notFoundCount == 1 && state.statusText.contains("2 scansioni")) { "conteggi: $state" }
    check(recordBarcodeScan(h3, "123", false, 3_000L).second != null) { "scansione invalida rifiutata" }
    check(recordBarcodeScan(h3, "12345670", false, 0L).second != null) { "istante invalido rifiutato" }
    check(buildBarcodeHistoryState(emptyList()).statusText.contains("Nessuna scansione")) { "vuoto onesto" }

    // Persistenza roundtrip e tollerante
    val catRound = parseBarcodeCatalog(serializeBarcodeCatalog(catalog + assoc.catalog))
    check(catRound.size == 2 && catRound.first { it.gtin == "8000500310427" }.nutrients.kcalPer100 == 539.0) { "roundtrip catalogo: $catRound" }
    check(parseBarcodeCatalog("8000500310428|Check errata|1||||||||").isEmpty()) { "riga con check digit errata saltata" }
    check(parseBarcodeCatalog("8000500310427||1||||||||").isEmpty()) { "riga senza nome saltata" }
    check(parseBarcodeCatalog("8000500310427|X|||||||||").isEmpty()) { "riga senza valori saltata" }
    check(parseBarcodeCatalog("riga corrotta").isEmpty() && parseBarcodeCatalog(null).isEmpty()) { "corrotte saltate" }
    val scansRound = parseBarcodeScans(serializeBarcodeScans(h3))
    check(scansRound == h3) { "roundtrip storico: $scansRound" }
    check(parseBarcodeScans("123|x|5\n8000500310427|1|0").isEmpty()) { "storico tollerante" }

    // Stato schermata e salvataggio via store (passo 100)
    val memCatalog = object : BarcodeStore {
        var raw: String? = null
        override fun readCatalogRaw(): String? = raw
        override fun writeCatalogRaw(raw: String) { this.raw = raw }
    }
    val memScans = object : BarcodeScansStore {
        var raw: String? = null
        override fun readScansRaw(): String? = raw
        override fun writeScansRaw(raw: String) { this.raw = raw }
    }
    val emptyUi = buildBarcodeUiState(emptyList(), emptyList())
    check(emptyUi.catalog.isEmpty() && emptyUi.lastLookup == null && emptyUi.statusText.contains("Catalogo locale vuoto") && emptyUi.history.statusText.contains("Nessuna scansione")) { "stato vuoto onesto: $emptyUi" }
    val savedUi = persistBarcodeData(memCatalog, memScans, catalog, h3, found, "salvato")
    check(savedUi.catalog.size == 1 && savedUi.scans.size == 2 && savedUi.lastLookup?.outcome == BarcodeLookupOutcome.TROVATO && savedUi.savedMessage == "salvato" && savedUi.statusText.contains("1 alimenti")) { "stato salvato: $savedUi" }
    val reread = buildBarcodeUiState(parseBarcodeCatalog(memCatalog.readCatalogRaw()), parseBarcodeScans(memScans.readScansRaw()))
    check(reread.catalog == catalog && reread.scans == h3) { "rilettura esatta via store: $reread" }

    println("BarcodeCheck OK: validazione GTIN con cifra di controllo GS1 e normalizzazione UPC-A dichiarata, lookup solo locale con non-trovato dichiarato e nessun valore inventato, associazione dichiarata/idempotente e storico senza duplicati, persistenza roundtrip/tollerante")
    println("BarcodeCheck OK: stato schermata con catalogo/storico/ultimo lookup derivati e vuoti dichiarati, salvataggio via store con rilettura esatta di catalogo e storico")
}
