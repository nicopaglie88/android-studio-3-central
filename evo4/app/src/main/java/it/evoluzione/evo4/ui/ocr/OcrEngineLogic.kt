package it.evoluzione.evo4.ui.ocr

/**
 * Contratto puro del MOTORE OCR ON-DEVICE (passo 342, fronte 2).
 *
 * Il motore reale e' ML Kit Text Recognition con modello latino
 * INTEGRATO nell'app (data/ocr/MlKitOcrEngine.kt): gira interamente
 * sul dispositivo, nessuna rete, nessuna immagine lascia il telefono.
 * Questo file non usa Android API: definisce solo come l'uscita del
 * motore (testo per blocchi) diventa le righe che parseOcrLines gia'
 * interpreta, e i testi di stato onesti del motore.
 *
 * Regole:
 * - i blocchi del motore vengono spezzati in righe, ripuliti e le
 *   righe vuote scartate: nessuna riga aggiunta, nessuna inventata;
 * - riconoscimento vuoto = dichiarato («nessun testo riconosciuto»),
 *   mai trasformato in esercizi;
 * - errore del motore = motivo dichiarato, revisione invariata.
 */

object OcrEngineInfo {
    const val NAME: String = "ML Kit Text Recognition (modello latino integrato, on-device)"
    const val STATUS_READY: String =
        "Motore OCR on-device collegato: $NAME. Le foto restano sul dispositivo, nessuna rete usata."
}

/** Blocchi di testo del motore -> righe pulite per parseOcrLines (ordine conservato). */
fun ocrLinesFromEngineBlocks(blocks: List<String>): List<String> =
    blocks.flatMap { it.split("\n") }.map { it.trim() }.filter { it.isNotEmpty() }

/** Esito motore dichiarato: righe riconosciute o motivo onesto del nulla/errore. */
fun ocrEngineOutcomeText(lines: List<String>?, error: String?): String = when {
    error != null -> "OCR on-device non riuscito: $error. Nessuna riga interpretata, revisione invariata."
    lines == null -> "OCR on-device non riuscito: nessun risultato dal motore. Revisione invariata."
    lines.isEmpty() ->
        "OCR on-device completato: nessun testo riconosciuto nella foto. Nessun esercizio proposto, nulla di inventato."
    else ->
        "OCR on-device completato: ${lines.size} righe riconosciute e interpretate qui sotto, da revisionare prima di qualsiasi importazione."
}
