package it.evoluzione.evo4.ui.foodchat

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.barcode.parseBarcode
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients

/**
 * Lotto 655 (E4, esito Diagnostica 918 letto da remoto il 2026-12-26
 * 19:05): ROTTA CODICE A BARRE PRIMA nella chat foto.
 *
 * Dato di campo: sulla foto del vasetto Müller i ritagli OCR 2x
 * (lotto 652) hanno prodotto 30 blocchi con le intestazioni della
 * tabella ma ZERO valori numerici — la via OCR-tabella su quel
 * vasetto curvo e' esaurita (due tentativi di natura diversa
 * falliti). Il codice a barre invece e' l'elemento piu' robusto
 * della foto: le sue cifre compaiono persino nei blocchi OCR
 * falliti («4 061459 025613»). Da qui la rotta:
 *   foto -> scansione barcode ML Kit (motore dedicato, in app)
 *        -> EAN valido (cifra di controllo GS1, BarcodeLogic)
 *        -> Open Food Facts per CODICE (API product, gratuita)
 *        -> proposta coi valori per 100 g; quantita' poi come al
 *           solito («200g di questo» si lega alla proposta).
 * Niente barcode, prodotto assente o senza valori -> percorso OCR
 * attuale, invariato (decide il ViewModel).
 *
 * Prova alla fonte (chat principale, 2026-12-26 19:05): EAN
 * 4061459025613 su Open Food Facts = «Milsani Protein Pfirsich
 * Maracuja», per 100 g 68 kcal · P 12,4 · C 3,5 · G 0,4 — IDENTICI
 * all'etichetta fisica del vasetto.
 * Nessuna rete e nessuna API Android in questo file: l'HTTP e'
 * iniettato dal chiamante via [OpenFoodFactsProductFetcher].
 */

/** Scarica il JSON grezzo del prodotto OFF per codice; null = rete non raggiungibile. */
fun interface OpenFoodFactsProductFetcher {
    suspend fun productJson(gtin: String): String?
}

/**
 * Estrae un EAN/GTIN valido dai blocchi OCR: sequenze di cifre
 * (spazi di raggruppamento ammessi, come li rende ML Kit:
 * «4 061459 025613») con cifra di controllo GS1 valida. Testo
 * storpiato senza un codice valido = null, mai un codice inventato
 * o «corretto» in silenzio.
 */
fun extractBarcodeFromBlocks(blocks: List<String>): String? {
    val joined = blocks.joinToString(" ")
    val candidates = Regex("""\d[\d ]{6,}\d""").findAll(joined)
    for (match in candidates) {
        val digits = match.value.replace(" ", "")
        if (digits.length !in intArrayOf(8, 12, 13, 14)) continue
        val parsed = parseBarcode(digits)
        if (parsed.valid) return parsed.gtin
    }
    return null
}

/** URL del prodotto Open Food Facts per codice (API v2, gratuita, senza chiave). */
fun openFoodFactsProductUrl(gtin: String): String =
    "https://world.openfoodfacts.org/api/v2/product/$gtin.json" +
        "?fields=product_name,product_name_it,generic_name,brands,nutriments"

enum class BarcodeProductStatus { FOUND, NOT_FOUND, NO_VALUES, NETWORK_ERROR, UNREADABLE }

data class BarcodeProductResult(
    val status: BarcodeProductStatus,
    /** Proposta etichetta (nome + valori per 100 g) se FOUND, altrimenti null. */
    val proposal: LabelPhotoProposal?,
    val statusText: String,
)

/**
 * Parsa la risposta dell'API product di Open Food Facts:
 * {"status":1,"product":{...}} = trovato; status 0 = assente
 * dichiarato. Valori SOLO per 100 g dai nutriments (stesse regole
 * della ricerca: kcal da energy-kcal_100g o energy_100g kJ/4,184;
 * macro assenti = null, mai inventate). Prodotto senza nome o
 * senza kcal = NO_VALUES dichiarato, mai valori parziali spacciati.
 */
fun parseOpenFoodFactsProduct(json: String?, gtin: String): BarcodeProductResult {
    if (json == null) {
        return BarcodeProductResult(BarcodeProductStatus.NETWORK_ERROR, null,
            "Codice $gtin letto, ma Open Food Facts non ha risposto (connessione): provo con la lettura della tabella.")
    }
    val root = try { OffJson.parse(json) as? Map<*, *> } catch (e: Exception) { null }
        ?: return BarcodeProductResult(BarcodeProductStatus.UNREADABLE, null,
            "Risposta Open Food Facts non leggibile per il codice $gtin: provo con la lettura della tabella.")
    val product = root["product"] as? Map<*, *>
    if (product == null || (root["status"] as? Number)?.toInt() != 1) {
        return BarcodeProductResult(BarcodeProductStatus.NOT_FOUND, null,
            "Codice $gtin valido ma prodotto assente su Open Food Facts: provo con la lettura della tabella.")
    }
    val record = offProductRecord(product)
        ?: return BarcodeProductResult(BarcodeProductStatus.NO_VALUES, null,
            "Prodotto trovato su Open Food Facts per il codice $gtin ma senza nome o kcal per 100 g utilizzabili: provo con la lettura della tabella.")
    val nutriments = product["nutriments"] as? Map<*, *> ?: emptyMap<Any, Any>()
    val nutrients = LabelNutrients(
        kcalPer100 = record.caloriesKcal,
        proteinG = record.proteinG,
        carbsG = record.carbohydrateG,
        sugarsG = nutriments.numOrNull("sugars_100g"),
        fatG = record.fatG,
        saturatedFatG = nutriments.numOrNull("saturated-fat_100g"),
        fiberG = record.fiberG,
        saltG = nutriments.numOrNull("salt_100g"),
        portionGrams = null,
    )
    return BarcodeProductResult(
        BarcodeProductStatus.FOUND,
        LabelPhotoProposal(record.foodName, nutrients),
        barcodeProposalStatusText(gtin, record),
    )
}

private fun Map<*, *>.numOrNull(key: String): Double? = (this[key] as? Number)?.toDouble()

/** Testo della proposta da codice a barre: fonte dichiarata, valori per 100 g. */
fun barcodeProposalStatusText(gtin: String, record: FoodItemRecord): String {
    val parts = mutableListOf<String>()
    record.caloriesKcal?.let { parts += "${fmtDecIT(it)} kcal" }
    record.proteinG?.let { parts += "P ${fmtDecIT(it)} g" }
    record.carbohydrateG?.let { parts += "C ${fmtDecIT(it)} g" }
    record.fatG?.let { parts += "G ${fmtDecIT(it)} g" }
    return "Codice a barre $gtin: «${record.foodName}» su Open Food Facts — ${parts.joinToString(" · ")} per 100 g. " +
        "Scrivi la quantita' (es. «200 grammi di questo») per aggiungerla al pasto."
}
