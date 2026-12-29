package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.ui.ocr.OcrLinesStore
import it.evoluzione.evo4.ui.ocr.OcrStore
import it.evoluzione.evo4.ui.ocr.OcrViewModel
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelLinesStore
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelStore
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelViewModel

/**
 * Lotto 792 (E30-a): cablaggio dei ViewModel OCR e
 * OCR etichetta, estratto da MainActivity a comportamento
 * invariato: stesse SharedPreferences e chiavi.
 * Lotto 953 (sezione B): la fabbrica del ViewModel Cardio e' uscita
 * con la schermata Cardio-strumento; il riferimento FCmax si legge
 * da SettingsWiring (readCardioMaxHrReference).
 */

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

