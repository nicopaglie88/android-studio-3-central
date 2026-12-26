import it.evoluzione.evo4.ui.foodchat.BarcodeProductStatus
import it.evoluzione.evo4.ui.foodchat.bindLabelLine
import it.evoluzione.evo4.ui.foodchat.extractBarcodeFromBlocks
import it.evoluzione.evo4.ui.foodchat.labelChatLine
import it.evoluzione.evo4.ui.foodchat.openFoodFactsProductUrl
import it.evoluzione.evo4.ui.foodchat.parseOpenFoodFacts
import it.evoluzione.evo4.ui.foodchat.parseOpenFoodFactsProduct
import java.io.File

fun ck655(cond: Boolean, msg: String) { if (!cond) throw AssertionError("BarcodePhoto655Check: $msg") }

/**
 * Lotto 655 (E4): ROTTA BARCODE PRIMA nella chat foto.
 * Dati veri: record Diagnostica 918 (30 blocchi, intestazioni
 * tabella + barcode «4 061459 025613», ZERO valori numerici) e
 * risposta REALE dell'API product OFF per EAN 4061459025613
 * (verificata dal vivo il 2026-12-26: Milsani, 68 kcal · P 12,4 ·
 * C 3,5 · G 0,4 · zuccheri 3,0 · saturi 0,3 · sale 0,13 per 100 g,
 * identici all'etichetta fisica).
 */
fun main() {
    // --- Estrazione EAN dai blocchi di campo (forma reale 918) ---
    val fieldBlocks = listOf(
        "urchschnittliche Nährwerte pro / Valori nutrizionali medi per / Povprečne hranilne vrednosti na 100 g",
        "Brennwert / Energia / Energijska vrednost 100 g",
        "Kohlenhydrate / Carboidrati / Ogljikovi hidrati",
        "4 061459 025613",
        "davon Zucker / di cui zuccheri / od tega sladkorji",
        "Eiweiß / Proteine / Beljakovine",
        "Salz / Sale / Sol",
    )
    ck655(extractBarcodeFromBlocks(fieldBlocks) == "4061459025613",
        "dai blocchi reali 918 (barcode con spazi) esce l'EAN 4061459025613")
    ck655(extractBarcodeFromBlocks(listOf("4061459025613")) == "4061459025613",
        "EAN compatto senza spazi estratto")
    ck655(extractBarcodeFromBlocks(listOf("21735", "PR", "Nenet /bega")) == null,
        "blocchi spazzatura 902 senza codice valido = null, nessun codice inventato")
    ck655(extractBarcodeFromBlocks(listOf("4 061459 025614")) == null,
        "cifra di controllo errata = null (mai corretto in silenzio)")
    ck655(extractBarcodeFromBlocks(listOf("286", "68", "12,4")) == null,
        "numeri della tabella non sono un barcode")

    // --- URL product ---
    ck655(openFoodFactsProductUrl("4061459025613") ==
        "https://world.openfoodfacts.org/api/v2/product/4061459025613.json?fields=product_name,product_name_it,generic_name,brands,nutriments",
        "URL API product per codice esatto")

    // --- Parse della risposta REALE (forma e valori dal vivo) ---
    val realJson = """{"code":"4061459025613","status":1,"status_verbose":"product found","product":{"brands":"Milsani","product_name":"Protein Pfirsich Maracuja","nutriments":{"carbohydrates_100g":3.5,"energy-kcal_100g":68,"energy_100g":285.1,"fat_100g":0.4,"proteins_100g":12.4,"salt_100g":0.13,"saturated-fat_100g":0.3,"sugars_100g":3.0,"fiber_100g":0.5}}}"""
    val found = parseOpenFoodFactsProduct(realJson, "4061459025613")
    ck655(found.status == BarcodeProductStatus.FOUND && found.proposal != null,
        "prodotto reale: FOUND con proposta")
    val n = found.proposal!!.nutrients
    ck655(found.proposal!!.name == "Protein Pfirsich Maracuja", "nome dal prodotto OFF")
    ck655(n.kcalPer100 == 68.0 && n.proteinG == 12.4 && n.carbsG == 3.5 && n.fatG == 0.4,
        "valori esatti dell'etichetta: 68 · P 12,4 · C 3,5 · G 0,4")
    ck655(n.sugarsG == 3.0 && n.saturatedFatG == 0.3 && n.saltG == 0.13,
        "anche zuccheri/saturi/sale per 100 g dalla risposta reale")
    ck655(found.statusText.contains("4061459025613") && found.statusText.contains("68,0 kcal"),
        "testo proposta dichiara codice, fonte e valori")

    // --- Casi onesti: assente / senza valori / rete muta / illeggibile ---
    ck655(parseOpenFoodFactsProduct("""{"code":"4061459025613","status":0,"status_verbose":"product not found"}""",
        "4061459025613").status == BarcodeProductStatus.NOT_FOUND,
        "status 0 = NOT_FOUND dichiarato (il ViewModel cade sull'OCR)")
    ck655(parseOpenFoodFactsProduct("""{"status":1,"product":{"product_name":"Senza valori","nutriments":{}}}""",
        "1234567890123").status == BarcodeProductStatus.NO_VALUES,
        "prodotto senza kcal per 100 g = NO_VALUES, mai valori inventati")
    ck655(parseOpenFoodFactsProduct(null, "4061459025613").status == BarcodeProductStatus.NETWORK_ERROR,
        "json null = NETWORK_ERROR distinto dal non trovato")
    ck655(parseOpenFoodFactsProduct("<html>no</html>", "4061459025613").status == BarcodeProductStatus.UNREADABLE,
        "risposta non JSON = UNREADABLE dichiarato")

    // --- Proposta -> riga chat -> quantita' «200g di questo» ---
    val line = labelChatLine(found.proposal!!)
    val bound = bindLabelLine(line, 200.0, null)
    ck655(kotlin.math.abs((bound.caloriesKcal ?: -1.0) - 136.0) < 0.001 &&
        kotlin.math.abs((bound.proteinG ?: -1.0) - 24.8) < 0.001 &&
        kotlin.math.abs((bound.carbohydrateG ?: -1.0) - 7.0) < 0.001 &&
        kotlin.math.abs((bound.fatG ?: -1.0) - 0.8) < 0.001,
        "a 200 g la proposta da EAN da' 136 kcal · P 24,8 · C 7,0 · G 0,8 (atteso banco)")

    // --- Regressione: la ricerca testuale OFF usa lo stesso parser prodotto ---
    val search = parseOpenFoodFacts(
        """{"hits":[{"product_name":"Protein Pfirsich Maracuja","brands":"Milsani","nutriments":{"energy-kcal_100g":68,"proteins_100g":12.4,"carbohydrates_100g":3.5,"fat_100g":0.4}}]}""",
        "protein")
    ck655(search.proposals.size == 1 && search.proposals[0].caloriesKcal == 68.0,
        "ricerca testuale invariata dopo l'estrazione di offProductRecord")

    // --- Cablaggi sorgente ---
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    ck655(vm.contains("extractBarcodeFromBlocks(blocks)") && vm.contains("parseOpenFoodFactsProduct"),
        "il ViewModel prova la rotta barcode PRIMA del percorso OCR")
    ck655(vm.indexOf("parseOpenFoodFactsProduct") < vm.indexOf("private fun analyzePhotoOcr"),
        "ordine sorgente: barcode prima, OCR come ripiego")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    ck655(screen.contains("MlKitBarcodeEngine.scan"),
        "la schermata scansiona il barcode sulla foto prima dell'OCR")
    val gradle = File("app/build.gradle").readText()
    ck655(gradle.contains("com.google.mlkit:barcode-scanning:17.3.0"),
        "dipendenza ML Kit Barcode Scanning dichiarata")
    println("BarcodePhoto655Check OK")
}
