package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.ui.barcode.BarcodeScansStore
import it.evoluzione.evo4.ui.barcode.BarcodeStore
import it.evoluzione.evo4.ui.barcode.BarcodeViewModel
import it.evoluzione.evo4.ui.barcode.parseBarcodeCatalog
import it.evoluzione.evo4.ui.cardio.CardioRefStore
import it.evoluzione.evo4.ui.cardio.CardioStore
import it.evoluzione.evo4.ui.cardio.CardioViewModel
import it.evoluzione.evo4.ui.foodsearch.FoodSearchRecentsStore
import it.evoluzione.evo4.ui.foodsearch.FoodSearchStore
import it.evoluzione.evo4.ui.foodsearch.FoodSearchViewModel
import it.evoluzione.evo4.ui.ocr.OcrLinesStore
import it.evoluzione.evo4.ui.ocr.OcrStore
import it.evoluzione.evo4.ui.ocr.OcrViewModel
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelLinesStore
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelStore
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelViewModel

/**
 * Lotto 792 (E30-a): cablaggio dei ViewModel Cardio, OCR,
 * OCR etichetta, Barcode e Ricerca alimenti, estratto da
 * MainActivity a comportamento invariato: stesse
 * SharedPreferences e chiavi.
 */

fun createCardioViewModel(context: Context): CardioViewModel {
    val cardioPrefs = context.getSharedPreferences("evo4_cardio", Context.MODE_PRIVATE)
    return CardioViewModel(object : CardioStore {
        override fun readRaw(): String? = cardioPrefs.getString("sessions", null)
        override fun writeRaw(raw: String) {
            cardioPrefs.edit().putString("sessions", raw).apply()
        }
    }, object : CardioRefStore {
        override fun readRefRaw(): String? = cardioPrefs.getString("maxhr", null)
        override fun writeRefRaw(raw: String) {
            cardioPrefs.edit().putString("maxhr", raw).apply()
        }
    })
}

fun createOcrViewModel(context: Context): OcrViewModel {
    val ocrPrefs = context.getSharedPreferences("evo4_ocr", Context.MODE_PRIVATE)
    return OcrViewModel(object : OcrStore {
        override fun readRaw(): String? = ocrPrefs.getString("candidates", null)
        override fun writeRaw(raw: String) {
            ocrPrefs.edit().putString("candidates", raw).apply()
        }
    }, object : OcrLinesStore {
        override fun readLinesRaw(): String? = ocrPrefs.getString("unrecognized", null)
        override fun writeLinesRaw(raw: String) {
            ocrPrefs.edit().putString("unrecognized", raw).apply()
        }
    })
}

fun createOcrLabelViewModel(context: Context): OcrLabelViewModel {
    val ocrLabelPrefs = context.getSharedPreferences("evo4_ocrlabel", Context.MODE_PRIVATE)
    return OcrLabelViewModel(object : OcrLabelStore {
        override fun readRaw(): String? = ocrLabelPrefs.getString("candidate", null)
        override fun writeRaw(raw: String) {
            ocrLabelPrefs.edit().putString("candidate", raw).apply()
        }
    }, object : OcrLabelLinesStore {
        override fun readLinesRaw(): String? = ocrLabelPrefs.getString("unrecognized", null)
        override fun writeLinesRaw(raw: String) {
            ocrLabelPrefs.edit().putString("unrecognized", raw).apply()
        }
    })
}

fun createBarcodeViewModel(context: Context): BarcodeViewModel {
    val barcodePrefs = context.getSharedPreferences("evo4_barcode", Context.MODE_PRIVATE)
    return BarcodeViewModel(object : BarcodeStore {
        override fun readCatalogRaw(): String? = barcodePrefs.getString("catalog", null)
        override fun writeCatalogRaw(raw: String) {
            barcodePrefs.edit().putString("catalog", raw).apply()
        }
    }, object : BarcodeScansStore {
        override fun readScansRaw(): String? = barcodePrefs.getString("scans", null)
        override fun writeScansRaw(raw: String) {
            barcodePrefs.edit().putString("scans", raw).apply()
        }
    })
}

fun createFoodSearchViewModel(context: Context): FoodSearchViewModel {
    val foodSearchPrefs = context.getSharedPreferences("evo4_foodsearch", Context.MODE_PRIVATE)
    val barcodePrefs = context.getSharedPreferences("evo4_barcode", Context.MODE_PRIVATE)
    return FoodSearchViewModel(object : FoodSearchStore {
        override fun readRaw(): String? = foodSearchPrefs.getString("favorites", null)
        override fun writeRaw(raw: String) {
            foodSearchPrefs.edit().putString("favorites", raw).apply()
        }
    }, object : FoodSearchRecentsStore {
        override fun readRecentsRaw(): String? = foodSearchPrefs.getString("recents", null)
        override fun writeRecentsRaw(raw: String) {
            foodSearchPrefs.edit().putString("recents", raw).apply()
        }
    }, catalogProvider = {
        // Catalogo locale dichiarato: alimenti associati ai codici barcode
        // su questo dispositivo, valori per 100 g come dichiarati in etichetta.
        parseBarcodeCatalog(barcodePrefs.getString("catalog", null)).map { f ->
            it.evoluzione.evo4.data.model.FoodItemRecord(
                foodName = f.name,
                quantity = 100.0,
                quantityUnit = "g",
                caloriesKcal = f.nutrients.kcalPer100,
                proteinG = f.nutrients.proteinG,
                carbohydrateG = f.nutrients.carbsG,
                fatG = f.nutrients.fatG,
                fiberG = f.nutrients.fiberG,
                brand = null)
        }
    })
}
