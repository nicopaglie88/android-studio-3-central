package it.evoluzione.evo4.data.ocr

/**
 * Lotto 652 (E4, dato Diagnostica 2026-12-26 16:28): piano dei
 * ritagli per il SECONDO passaggio OCR sulle foto alimenti.
 *
 * Dato di campo: la foto Müller Maracuja (1536×2048, tabella
 * leggibile a vista) ha prodotto in app SOLO 5 blocchi spazzatura
 * (barcode e scritte grandi): la tabella, coi caratteri piccoli
 * rispetto all'inquadratura intera, non arriva al classificatore.
 * Verifica nel codice: MlKitOcrEngine usava gia'
 * InputImage.fromFilePath (immagine intera, NESSUN ridimensionamento
 * nel codice) — il guasto non e' un thumbnail, e' il passaggio unico
 * sull'intera inquadratura: ML Kit perde il testo piccolo.
 *
 * Rimedio: se il primo passaggio non trova una tabella, si riprova
 * su ritagli ingranditi (quadranti con sovrapposizione, scala 2x):
 * nei ritagli i caratteri della tabella sono grandi il doppio in
 * termini relativi e il riconoscitore li aggancia. Logica pura:
 * piano, fusione e dedup dei blocchi sono provati su host; il
 * ritaglio/scala bitmap e ML Kit girano solo sul dispositivo.
 */
data class OcrTile(
    val leftFrac: Double,
    val topFrac: Double,
    val rightFrac: Double,
    val bottomFrac: Double,
    val scale: Double,
)

/** Sovrapposizione tra quadranti adiacenti (frazione del lato). */
const val OCR_TILE_OVERLAP = 0.20

/** Ingrandimento applicato a ogni ritaglio prima del riconoscimento. */
const val OCR_TILE_SCALE = 2.0

/**
 * Piano ritagli per un'immagine WxH: 4 quadranti con
 * sovrapposizione del 20% su entrambi gli assi, ognuno da
 * ingrandire di OCR_TILE_SCALE. Immagini degeneri (<=0) = piano
 * vuoto (nessun secondo passaggio, esito del primo invariato).
 */
fun planOcrTiles(widthPx: Int, heightPx: Int): List<OcrTile> {
    if (widthPx <= 0 || heightPx <= 0) return emptyList()
    val midX = 0.5
    val midY = 0.5
    val ox = OCR_TILE_OVERLAP / 2.0
    val oy = OCR_TILE_OVERLAP / 2.0
    return listOf(
        OcrTile(0.0, 0.0, midX + ox, midY + oy, OCR_TILE_SCALE),
        OcrTile(midX - ox, 0.0, 1.0, midY + oy, OCR_TILE_SCALE),
        OcrTile(0.0, midY - oy, midX + ox, 1.0, OCR_TILE_SCALE),
        OcrTile(midX - ox, midY - oy, 1.0, 1.0, OCR_TILE_SCALE),
    )
}

/** Rettangolo in pixel di un ritaglio, sempre dentro l'immagine e mai vuoto. */
fun ocrTileRectPx(tile: OcrTile, widthPx: Int, heightPx: Int): IntArray {
    val l = (tile.leftFrac * widthPx).toInt().coerceIn(0, widthPx - 1)
    val t = (tile.topFrac * heightPx).toInt().coerceIn(0, heightPx - 1)
    val r = (tile.rightFrac * widthPx).toInt().coerceIn(l + 1, widthPx)
    val b = (tile.bottomFrac * heightPx).toInt().coerceIn(t + 1, heightPx)
    return intArrayOf(l, t, r, b)
}

/**
 * Il secondo passaggio serve solo quando il primo NON ha trovato
 * la tabella: con la tabella gia' letta non si spreca tempo e non
 * si rischia di sporcare i blocchi buoni.
 */
fun ocrZoomRetryNeeded(labelFound: Boolean): Boolean = !labelFound

/** Chiave di dedup: riga normalizzata (spazi collassati, minuscole). */
private fun ocrLineKey(line: String): String =
    line.trim().lowercase().replace(Regex("""\s+"""), " ")

/**
 * Fusione dei blocchi del passaggio intero con quelli dei ritagli:
 * ordine stabile (prima l'intero, poi i ritagli in ordine di piano),
 * righe duplicate (stessa riga normalizzata) tenute UNA volta sola.
 * Blocchi che diventano vuoti dopo la dedup spariscono.
 */
fun mergeOcrBlocks(full: List<String>, tiles: List<List<String>>): List<String> {
    val seen = mutableSetOf<String>()
    val out = mutableListOf<String>()
    fun addBlock(block: String) {
        val kept = block.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            .filter { seen.add(ocrLineKey(it)) }
        if (kept.isNotEmpty()) out += kept.joinToString("\n")
    }
    full.forEach(::addBlock)
    tiles.forEach { tile -> tile.forEach(::addBlock) }
    return out
}
