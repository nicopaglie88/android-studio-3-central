package it.evoluzione.evo4.ui.barcode

import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients
import it.evoluzione.evo4.ui.ocrlabel.labelIncoherence
import it.evoluzione.evo4.ui.ocrlabel.validateLabelNutrients

/**
 * Logica pura del BARCODE (checklist P1-15: barcode da camera e
 * lookup locale).
 *
 * Regole oneste e deterministiche:
 * - questa logica NON usa la camera e non usa rete/Android API:
 *   riceve dal chiamante la stringa letta dallo scanner (o digitata
 *   a mano) e la valida come GTIN;
 * - formati accettati: EAN-8 (8 cifre), UPC-A (12), EAN-13 (13) e
 *   GTIN-14 (14), con cifra di controllo verificata secondo
 *   l'algoritmo GS1; spazi e trattini di separazione sono rimossi
 *   e dichiarati, ogni altro carattere = codice non valido con
 *   motivo dichiarato, mai un codice "corretto" in silenzio;
 * - UPC-A e' normalizzato a EAN-13 con uno zero iniziale (stesso
 *   prodotto, stessa cifra di controllo): la normalizzazione e'
 *   dichiarata nel risultato, mai silenziosa;
 * - LOOKUP SOLO LOCALE: la ricerca avviene solo nel catalogo locale
 *   fornito dal chiamante (alimenti gia' noti sul dispositivo);
 *   codice assente dal catalogo = NON TROVATO dichiarato, nessun
 *   alimento o valore nutrizionale inventato e nessuna ricerca in
 *   rete da questa logica;
 * - un alimento puo' essere associato a un codice solo con nome e
 *   valori dichiarati e validati dall'utente (stesse regole
 *   dell'etichetta OCR: intervalli e coerenza); l'associazione e'
 *   idempotente per codice: riassociare lo stesso codice
 *   sostituisce la voce precedente, dichiarato;
 * - lo storico delle scansioni conserva codice, esito e istante
 *   dichiarati dal chiamante, senza duplicare la stessa scansione
 *   (stesso codice + stesso istante = replay dichiarato);
 * - persistenza tollerante: righe corrotte, codici invalidi o
 *   valori fuori intervallo saltati, mai voci inventate.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class BarcodeFormat { EAN8, UPCA, EAN13, GTIN14, SCONOSCIUTO }

fun barcodeFormatLabel(format: BarcodeFormat): String = when (format) {
    BarcodeFormat.EAN8 -> "EAN-8"
    BarcodeFormat.UPCA -> "UPC-A"
    BarcodeFormat.EAN13 -> "EAN-13"
    BarcodeFormat.GTIN14 -> "GTIN-14"
    BarcodeFormat.SCONOSCIUTO -> "Formato non riconosciuto"
}

data class BarcodeParse(
    val raw: String,
    /** Codice normalizzato (solo cifre, UPC-A con zero iniziale); null se non valido. */
    val gtin: String?,
    val format: BarcodeFormat,
    val normalizedFromUpc: Boolean,
    /** Motivo dichiarato se il codice non e' valido, altrimenti null. */
    val reason: String?,
) {
    val valid: Boolean get() = gtin != null
}

/** Cifra di controllo GS1 attesa per le cifre senza l'ultima. */
fun gs1CheckDigit(digitsWithoutCheck: String): Int {
    var sum = 0
    var weight = 3
    for (i in digitsWithoutCheck.length - 1 downTo 0) {
        sum += (digitsWithoutCheck[i] - '0') * weight
        weight = if (weight == 3) 1 else 3
    }
    return (10 - (sum % 10)) % 10
}

/**
 * Valida e normalizza un codice letto o digitato. Separators
 * (spazi/trattini) rimossi; lunghezza fuori dai formati, caratteri
 * non numerici o cifra di controllo errata = non valido dichiarato.
 */
fun parseBarcode(rawInput: String): BarcodeParse {
    val raw = rawInput.trim()
    val digits = raw.replace(" ", "").replace("-", "")
    if (digits.isEmpty()) {
        return BarcodeParse(raw, null, BarcodeFormat.SCONOSCIUTO, false, "Codice vuoto: nulla da cercare")
    }
    if (digits.any { !it.isDigit() }) {
        return BarcodeParse(raw, null, BarcodeFormat.SCONOSCIUTO, false, "Il codice contiene caratteri non numerici: controlla la lettura o la digitazione")
    }
    val format = when (digits.length) {
        8 -> BarcodeFormat.EAN8
        12 -> BarcodeFormat.UPCA
        13 -> BarcodeFormat.EAN13
        14 -> BarcodeFormat.GTIN14
        else -> return BarcodeParse(
            raw, null, BarcodeFormat.SCONOSCIUTO, false,
            "Lunghezza ${digits.length} cifre: non e' EAN-8, UPC-A, EAN-13 ne' GTIN-14",
        )
    }
    val expected = gs1CheckDigit(digits.dropLast(1))
    if (digits.last() - '0' != expected) {
        return BarcodeParse(raw, null, format, false, "Cifra di controllo non valida per ${barcodeFormatLabel(format)}: lettura probabilmente errata, nessun codice corretto in silenzio")
    }
    return if (format == BarcodeFormat.UPCA) {
        BarcodeParse(raw, "0$digits", BarcodeFormat.EAN13, true, null)
    } else {
        BarcodeParse(raw, digits, format, false, null)
    }
}

/** Alimento noto in locale per un codice (nome e valori per 100 g dichiarati; null = non scritti). */
data class BarcodeFood(
    val gtin: String,
    val name: String,
    val nutrients: LabelNutrients,
)

enum class BarcodeLookupOutcome { TROVATO, NON_TROVATO, CODICE_NON_VALIDO }

data class BarcodeLookup(
    val parse: BarcodeParse,
    val outcome: BarcodeLookupOutcome,
    val food: BarcodeFood?,
    val statusText: String,
)

/**
 * Lookup SOLO nel catalogo locale fornito dal chiamante: nessuna
 * rete, nessun database esterno; assente = non trovato dichiarato.
 */
fun lookupBarcode(rawInput: String, localCatalog: List<BarcodeFood>): BarcodeLookup {
    val parse = parseBarcode(rawInput)
    if (!parse.valid) {
        return BarcodeLookup(parse, BarcodeLookupOutcome.CODICE_NON_VALIDO, null, parse.reason ?: "Codice non valido")
    }
    val food = localCatalog.firstOrNull { it.gtin == parse.gtin }
    return if (food != null) {
        BarcodeLookup(
            parse, BarcodeLookupOutcome.TROVATO, food,
            "«${food.name}» trovato nel catalogo locale per il codice ${parse.gtin}" +
                if (parse.normalizedFromUpc) " (UPC-A normalizzato a EAN-13)" else "",
        )
    } else {
        BarcodeLookup(
            parse, BarcodeLookupOutcome.NON_TROVATO, null,
            "Codice ${parse.gtin} valido (${barcodeFormatLabel(parse.format)}) ma assente dal catalogo locale: " +
                "nessun alimento inventato e nessuna ricerca in rete; puoi associarlo dichiarando nome e valori dall'etichetta",
        )
    }
}

data class BarcodeActionResult(val catalog: List<BarcodeFood>, val reason: String?)

/**
 * Associa un alimento dichiarato a un codice valido: nome e valori
 * validati come per l'etichetta OCR; stesso codice gia' presente =
 * sostituzione dichiarata, mai un duplicato.
 */
fun associateBarcodeFood(catalog: List<BarcodeFood>, rawInput: String, name: String, nutrients: LabelNutrients): BarcodeActionResult {
    val parse = parseBarcode(rawInput)
    if (!parse.valid) return BarcodeActionResult(catalog, parse.reason)
    val trimmed = name.trim()
    if (trimmed.isEmpty() || trimmed.length > 80) return BarcodeActionResult(catalog, "Nome alimento mancante o troppo lungo")
    validateLabelNutrients(nutrients)?.let { return BarcodeActionResult(catalog, it) }
    labelIncoherence(nutrients)?.let { return BarcodeActionResult(catalog, it) }
    if (nutrients.presentCount == 0) return BarcodeActionResult(catalog, "Almeno un valore nutrizionale va dichiarato: nessun valore inventato")
    val food = BarcodeFood(parse.gtin!!, trimmed, nutrients)
    val next = catalog.filter { it.gtin != food.gtin } + food
    return BarcodeActionResult(next, null)
}

/** Rimuove l'associazione di un codice dal catalogo locale; assente = rifiuto dichiarato. */
fun removeBarcodeFood(catalog: List<BarcodeFood>, rawInput: String): BarcodeActionResult {
    val parse = parseBarcode(rawInput)
    if (!parse.valid) return BarcodeActionResult(catalog, parse.reason)
    if (catalog.none { it.gtin == parse.gtin }) {
        return BarcodeActionResult(catalog, "Codice ${parse.gtin} non presente nel catalogo locale: nulla da rimuovere")
    }
    return BarcodeActionResult(catalog.filter { it.gtin != parse.gtin }, null)
}

/** Una scansione nello storico: codice normalizzato, esito e istante dichiarati dal chiamante. */
data class BarcodeScan(
    val gtin: String,
    val found: Boolean,
    val scannedAtEpochMs: Long,
)

data class BarcodeHistoryState(
    val scans: List<BarcodeScan>,
    val foundCount: Int,
    val notFoundCount: Int,
    val statusText: String,
)

/** Stato storico onesto: conteggi dai soli esiti registrati, vuoto dichiarato. */
fun buildBarcodeHistoryState(scans: List<BarcodeScan>): BarcodeHistoryState {
    val found = scans.count { it.found }
    return BarcodeHistoryState(
        scans = scans,
        foundCount = found,
        notFoundCount = scans.size - found,
        statusText = when {
            scans.isEmpty() -> "Nessuna scansione registrata: storico vuoto, nulla di inventato"
            else -> "${scans.size} scansioni registrate: $found con alimento trovato in locale, ${scans.size - found} senza riscontro locale"
        },
    )
}

/**
 * Registra una scansione valida: replay (stesso codice e stesso
 * istante) = nessun duplicato, dichiarato dal conteggio invariato;
 * codice non valido = rifiuto dichiarato, storico invariato.
 */
fun recordBarcodeScan(scans: List<BarcodeScan>, rawInput: String, found: Boolean, scannedAtEpochMs: Long): Pair<List<BarcodeScan>, String?> {
    val parse = parseBarcode(rawInput)
    if (!parse.valid) return scans to parse.reason
    if (scannedAtEpochMs <= 0) return scans to "Istante di scansione non valido: scansione non registrata"
    val scan = BarcodeScan(parse.gtin!!, found, scannedAtEpochMs)
    if (scans.any { it.gtin == scan.gtin && it.scannedAtEpochMs == scan.scannedAtEpochMs }) {
        return scans to null
    }
    return (scans + scan) to null
}

// --- Stato schermata e persistenza (passo 100) ---

data class BarcodeUiState(
    val catalog: List<BarcodeFood>,
    val history: BarcodeHistoryState,
    /** Ultimo lookup di sessione; null = nessun codice ancora cercato. */
    val lastLookup: BarcodeLookup? = null,
    val savedMessage: String? = null,
) {
    val scans: List<BarcodeScan> get() = history.scans
    val statusText: String get() = when {
        catalog.isEmpty() ->
            "Catalogo locale vuoto: nessun alimento associato a un codice su questo dispositivo"
        else ->
            "Catalogo locale: ${catalog.size} alimenti associati a un codice su questo dispositivo"
    }
}

/** Stato schermata onesto: catalogo e storico dai soli dati dati, vuoti dichiarati. */
fun buildBarcodeUiState(
    catalog: List<BarcodeFood>,
    scans: List<BarcodeScan>,
    lastLookup: BarcodeLookup? = null,
): BarcodeUiState = BarcodeUiState(catalog, buildBarcodeHistoryState(scans), lastLookup)

/** Archivio grezzo del catalogo locale (in app: SharedPreferences; host: in memoria). */
interface BarcodeStore {
    fun readCatalogRaw(): String?
    fun writeCatalogRaw(raw: String)
}

/** Archivio grezzo dello storico scansioni (in app: SharedPreferences; host: in memoria). */
interface BarcodeScansStore {
    fun readScansRaw(): String?
    fun writeScansRaw(raw: String)
}

/** Salvataggio: persiste catalogo e storico, ritorna lo stato col messaggio. */
fun persistBarcodeData(
    store: BarcodeStore,
    scansStore: BarcodeScansStore,
    catalog: List<BarcodeFood>,
    scans: List<BarcodeScan>,
    lastLookup: BarcodeLookup? = null,
    message: String = "Dati barcode salvati su questo dispositivo",
): BarcodeUiState {
    store.writeCatalogRaw(serializeBarcodeCatalog(catalog))
    scansStore.writeScansRaw(serializeBarcodeScans(scans))
    return buildBarcodeUiState(catalog, scans, lastLookup).copy(savedMessage = message)
}

// --- Persistenza locale (serializzazione tollerante) ---

private fun num(v: Double?): String = v?.toString() ?: ""

/**
 * Catalogo locale, una voce per riga:
 * gtin|nome|kcal|proteine|carboidrati|zuccheri|grassi|saturi|fibre|sale|porzione
 * (vuoto = valore non dichiarato).
 */
fun serializeBarcodeCatalog(catalog: List<BarcodeFood>): String =
    catalog.joinToString("\n") { f ->
        val n = f.nutrients
        listOf(
            f.gtin, f.name.replace("|", " ").replace("\n", " ").trim(),
            num(n.kcalPer100), num(n.proteinG), num(n.carbsG), num(n.sugarsG), num(n.fatG),
            num(n.saturatedFatG), num(n.fiberG), num(n.saltG), num(n.portionGrams),
        ).joinToString("|")
    }

/**
 * Parse tollerante del catalogo: righe corrotte, codici invalidi
 * (cifra di controllo inclusa), nomi vuoti, numeri non validi,
 * valori fuori intervallo o nessun valore = riga saltata; codici
 * duplicati: vince l'ultima riga; mai voci inventate.
 */
fun parseBarcodeCatalog(raw: String?): List<BarcodeFood> {
    if (raw.isNullOrBlank()) return emptyList()
    val byGtin = linkedMapOf<String, BarcodeFood>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size != 11) return@forEach
        val parse = parseBarcode(p[0])
        if (!parse.valid) return@forEach
        val name = p[1].trim()
        if (name.isEmpty()) return@forEach
        fun optDouble(i: Int): Double? = if (p[i].trim().isEmpty()) null else p[i].trim().toDoubleOrNull()
        for (i in 2..10) if (p[i].trim().isNotEmpty() && optDouble(i) == null) return@forEach
        val nutrients = LabelNutrients(
            optDouble(2), optDouble(3), optDouble(4), optDouble(5), optDouble(6),
            optDouble(7), optDouble(8), optDouble(9), optDouble(10),
        )
        if (validateLabelNutrients(nutrients) != null) return@forEach
        if (nutrients.presentCount == 0) return@forEach
        byGtin[parse.gtin!!] = BarcodeFood(parse.gtin, name, nutrients)
    }
    return byGtin.values.toList()
}

/** Storico scansioni, una per riga: gtin|trovato(1/0)|istanteMs. */
fun serializeBarcodeScans(scans: List<BarcodeScan>): String =
    scans.joinToString("\n") { "${it.gtin}|${if (it.found) "1" else "0"}|${it.scannedAtEpochMs}" }

/** Parse tollerante dello storico: righe corrotte o codici invalidi saltate, mai scansioni inventate. */
fun parseBarcodeScans(raw: String?): List<BarcodeScan> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("\n").mapNotNull { line ->
        val p = line.split("|")
        if (p.size != 3) return@mapNotNull null
        val parse = parseBarcode(p[0])
        if (!parse.valid) return@mapNotNull null
        val at = p[2].trim().toLongOrNull() ?: return@mapNotNull null
        if (at <= 0) return@mapNotNull null
        BarcodeScan(parse.gtin!!, p[1].trim() == "1", at)
    }
}
