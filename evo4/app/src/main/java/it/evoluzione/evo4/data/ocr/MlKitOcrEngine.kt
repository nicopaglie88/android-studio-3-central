package it.evoluzione.evo4.data.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Motore OCR on-device reale (passo 342): ML Kit Text Recognition,
 * modello latino integrato nell'APK — gira interamente sul
 * dispositivo, nessuna rete, l'immagine non lascia il telefono.
 *
 * Consegna al chiamante i BLOCCHI di testo riconosciuti (o un motivo
 * di errore dichiarato): la conversione in righe e l'interpretazione
 * restano nella logica pura (ocrLinesFromEngineBlocks/parseOcrLines),
 * con revisione obbligatoria prima di qualsiasi importazione.
 * Provato su host: NO — questo file usa Android/ML Kit e si verifica
 * solo in CI (compilazione) e sul dispositivo reale (riconoscimento).
 */
object MlKitOcrEngine {

    fun recognize(context: Context, imageUri: Uri, onDone: (blocks: List<String>?, error: String?) -> Unit) {
        val image = try {
            InputImage.fromFilePath(context, imageUri)
        } catch (e: Exception) {
            onDone(null, "immagine non leggibile (${e.message ?: "errore di lettura"})")
            return
        }
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        client.process(image)
            .addOnSuccessListener { text -> onDone(text.textBlocks.map { it.text }, null) }
            .addOnFailureListener { e -> onDone(null, e.message ?: "errore del motore OCR") }
            .addOnCompleteListener { client.close() }
    }
}
