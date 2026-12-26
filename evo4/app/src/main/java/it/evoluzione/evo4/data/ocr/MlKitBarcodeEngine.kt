package it.evoluzione.evo4.data.ocr

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/**
 * Lotto 655: scansione CODICE A BARRE on-device sulla foto della
 * chat alimenti (ML Kit Barcode Scanning, modello integrato):
 * la rotta barcode viene PRIMA della lettura della tabella OCR,
 * perche' sul vasetto curvo di campo il codice e' l'elemento piu'
 * robusto della foto (Diagnostica 918, 2026-12-26 19:05).
 * Restituisce il primo valore grezzo EAN/UPC trovato (la validita'
 * GS1 la decide la logica pura, BarcodeLogic/parseBarcode) o null
 * dichiarato. Provato su host: NO — ML Kit gira solo sul
 * dispositivo; qui solo compilazione CI, la prova e' il prossimo
 * giro foto sul telefono.
 */
object MlKitBarcodeEngine {

    fun scan(context: Context, imageUri: Uri, onDone: (String?) -> Unit) {
        val bitmap = try {
            context.contentResolver.openInputStream(imageUri)?.use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
        if (bitmap == null) {
            onDone(null)
            return
        }
        val client = BarcodeScanning.getClient()
        client.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { barcodes ->
                val ean = barcodes.firstOrNull {
                    it.format == Barcode.FORMAT_EAN_13 || it.format == Barcode.FORMAT_EAN_8 ||
                        it.format == Barcode.FORMAT_UPC_A || it.format == Barcode.FORMAT_UPC_E ||
                        it.format == Barcode.FORMAT_ITF
                }?.rawValue
                onDone(ean)
            }
            .addOnFailureListener { onDone(null) }
            .addOnCompleteListener { client.close() }
    }
}
