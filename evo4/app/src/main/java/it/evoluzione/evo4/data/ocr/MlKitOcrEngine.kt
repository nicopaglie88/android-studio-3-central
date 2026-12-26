package it.evoluzione.evo4.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

    private fun processBitmap(bitmap: Bitmap, onDone: (List<String>?) -> Unit) {
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text -> onDone(text.textBlocks.map { it.text }) }
            .addOnFailureListener { onDone(null) }
            .addOnCompleteListener { client.close() }
    }

    /**
     * Lotto 652: riconoscimento in DUE passaggi per le foto
     * alimenti. Passaggio 1 sull'immagine intera a piena
     * risoluzione (decodifica completa, nessun inSampleSize: la
     * bitmap che ML Kit riceve e' l'originale). Se il chiamante
     * dichiara che serve riprovare (tabella non trovata), passaggio
     * 2 sui ritagli ingranditi di planOcrTiles e fusione con dedup
     * (mergeOcrBlocks). [meta] dichiara dimensioni reali e passaggi
     * eseguiti: e' il dato che mancava nella Diagnostica del
     * 2026-12-26 16:28 (blocchi spazzatura senza sapere a che
     * risoluzione ML Kit avesse lavorato).
     */
    fun recognizeWithZoomRetry(
        context: Context,
        imageUri: Uri,
        needsRetry: (List<String>) -> Boolean,
        onDone: (blocks: List<String>?, error: String?, meta: String) -> Unit,
    ) {
        val bitmap = try {
            context.contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
        if (bitmap == null) {
            // Decodifica completa fallita: ripiego storico dichiarato.
            recognize(context, imageUri) { blocks, error ->
                onDone(blocks, error, "pass=fallback-filepath size=?")
            }
            return
        }
        val w = bitmap.width
        val h = bitmap.height
        processBitmap(bitmap) { first ->
            if (first == null) {
                onDone(null, "errore del motore OCR", "pass=1 size=${w}x$h")
                return@processBitmap
            }
            if (!needsRetry(first)) {
                onDone(first, null, "pass=1 size=${w}x$h")
                return@processBitmap
            }
            val tiles = planOcrTiles(w, h)
            if (tiles.isEmpty()) {
                onDone(first, null, "pass=1 size=${w}x$h tiles=0")
                return@processBitmap
            }
            val tileBlocks = mutableListOf<List<String>>()
            fun step(index: Int) {
                if (index >= tiles.size) {
                    val merged = mergeOcrBlocks(first, tileBlocks)
                    onDone(merged, null, "pass=1+zoom size=${w}x$h tiles=${tiles.size} blocks=${merged.size}")
                    return
                }
                val rect = ocrTileRectPx(tiles[index], w, h)
                val crop = Bitmap.createBitmap(bitmap, rect[0], rect[1], rect[2] - rect[0], rect[3] - rect[1])
                val scaledW = (crop.width * tiles[index].scale).toInt().coerceAtMost(4096)
                val scaledH = (crop.height * tiles[index].scale).toInt().coerceAtMost(4096)
                val scaled = if (scaledW == crop.width && scaledH == crop.height) crop
                    else Bitmap.createScaledBitmap(crop, scaledW, scaledH, true)
                processBitmap(scaled) { blocks ->
                    if (blocks != null) tileBlocks += blocks
                    step(index + 1)
                }
            }
            step(0)
        }
    }
}
