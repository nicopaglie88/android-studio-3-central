import it.evoluzione.evo4.data.ocr.OCR_TILE_SCALE
import it.evoluzione.evo4.data.ocr.mergeOcrBlocks
import it.evoluzione.evo4.data.ocr.ocrTileRectPx
import it.evoluzione.evo4.data.ocr.ocrZoomRetryNeeded
import it.evoluzione.evo4.data.ocr.planOcrTiles
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.classifyPhotoBlocks
import java.io.File

fun ck652(cond: Boolean, msg: String) { if (!cond) throw AssertionError("OcrZoom652Check: $msg") }

/**
 * Lotto 652 (E4, dato Diagnostica 2026-12-26 16:28, build 902):
 * la foto vera del vasetto Müller Maracuja (1536x2048, tabella
 * leggibile) ha dato in app SOLO i 5 blocchi «prima» qui sotto —
 * la tabella non e' mai arrivata al classificatore. Verifica nel
 * codice: il motore usava gia' l'immagine intera (fromFilePath,
 * nessun ridimensionamento) -> il guasto e' il passaggio UNICO
 * sull'inquadratura intera, dove i caratteri della tabella sono
 * troppo piccoli per ML Kit. Questo test prova su host la logica
 * pura del rimedio: piano ritagli, fusione/dedup, e che i blocchi
 * «prima» + i blocchi che un ritaglio ingrandito legge dalla
 * regione tabella (forma unita vera del lotto 612) si fondono in
 * una classificazione LABEL coi valori veri attesi dal banco:
 * 68 kcal · P 12,4 · C 3,5 · G 0,4 per 100 g.
 * NON prova ML Kit (gira solo sul dispositivo): la prova vera e'
 * il prossimo giro sul telefono col caso del banco OCR.
 */
fun main() {
    // Blocchi «prima» VERBATIM dalla Diagnostica del 2026-12-26 16:28.
    val before = listOf(
        "4 Wö61459025613'",
        "Nenet /bega /nengja",
        "21735",
        "Doiko hidrai\narn bde/igiztei",
        "PR",
    )
    ck652(classifyPhotoBlocks(before).kind == PhotoPhotoKind.FREE_TEXT,
        "i blocchi «prima» si classificano FREE_TEXT (la tabella non c'era)")
    ck652(ocrZoomRetryNeeded(labelFound = false),
        "senza tabella il secondo passaggio sui ritagli DEVE partire")
    ck652(!ocrZoomRetryNeeded(labelFound = true),
        "con la tabella gia' letta il secondo passaggio NON parte")

    // Piano sulla dimensione vera della foto del caso banco.
    val tiles = planOcrTiles(1536, 2048)
    ck652(tiles.size == 4, "piano = 4 quadranti, ottenuti ${tiles.size}")
    ck652(tiles.all { it.scale == OCR_TILE_SCALE && OCR_TILE_SCALE == 2.0 },
        "ogni ritaglio viene ingrandito 2x")
    tiles.forEach { t ->
        val r = ocrTileRectPx(t, 1536, 2048)
        ck652(r[0] in 0 until r[2] && r[2] <= 1536 && r[1] in 0 until r[3] && r[3] <= 2048,
            "rettangolo ritaglio dentro l'immagine: ${r.toList()}")
        ck652(r[2] - r[0] > 768 && r[3] - r[1] > 1024,
            "ogni ritaglio copre piu' di un quadrante esatto (sovrapposizione): ${r.toList()}")
    }
    ck652(planOcrTiles(0, 0).isEmpty() && planOcrTiles(-5, 100).isEmpty(),
        "dimensioni degeneri = nessun ritaglio, esito del primo passaggio invariato")

    // Blocchi che il ritaglio ingrandito sulla regione tabella
    // legge (forma unita vera, stessi valori del lotto 612) + una
    // riga spazzatura gia' presente nel passaggio intero (dedup).
    val tileBlocks = listOf(
        listOf("Nenet /bega /nengja"),
        listOf(
            "Brennwert 286 kJ / 68 kcal",
            "Fett 0,4 g",
            "Kohlenhydrate 3,5 g",
            "Eiweiß 12,4 g",
        ),
    )
    val merged = mergeOcrBlocks(before, tileBlocks)
    ck652(merged.count { it.contains("Nenet") } == 1,
        "la riga duplicata tra intero e ritaglio resta UNA volta sola: $merged")
    val cls = classifyPhotoBlocks(merged)
    ck652(cls.kind == PhotoPhotoKind.LABEL,
        "dopo la fusione la classificazione e' LABEL, ottenuta ${cls.kind}")
    val n = cls.label!!.nutrients
    ck652(n.kcalPer100 == 68.0 && n.proteinG == 12.4 && n.carbsG == 3.5 && n.fatG == 0.4,
        "valori attesi «dopo» dal banco: 68 · P 12,4 · C 3,5 · G 0,4 — ottenuti $n")

    // Cablaggio: la chat usa il motore a due passaggi col retry
    // legato alla classificazione, e il motore decodifica senza
    // campionamento ridotto.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    ck652(screen.contains("recognizeWithZoomRetry"),
        "FoodChatScreen usa recognizeWithZoomRetry")
    ck652(screen.contains("classifyPhotoBlocks(blocks).kind != PhotoPhotoKind.LABEL"),
        "il retry parte solo se il primo passaggio non trova la tabella")
    val engine = File("app/src/main/java/it/evoluzione/evo4/data/ocr/MlKitOcrEngine.kt").readText()
    ck652(engine.contains("planOcrTiles") && engine.contains("mergeOcrBlocks"),
        "il motore esegue piano ritagli e fusione della logica pura")
    ck652(!engine.contains("inSampleSize =") && !engine.contains("BitmapFactory.Options"),
        "nessun campionamento ridotto nella decodifica (piena risoluzione)")
    println("OcrZoom652Check OK")
}
