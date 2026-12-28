import it.evoluzione.evo4.data.remote.RefreshSegmentLogic
import it.evoluzione.evo4.data.remote.RefreshSegmentTimes

/** K1 (pacchetto K, lotto 877): misura per segmenti del giro Aggiorna lato app. */
fun main() {
    // Formattazione: null = n/d, arrotondamento al decimo, separatore italiano.
    check(RefreshSegmentLogic.fmtMs(null) == "n/d") { RefreshSegmentLogic.fmtMs(null) }
    check(RefreshSegmentLogic.fmtMs(0L) == "0,0 s") { RefreshSegmentLogic.fmtMs(0L) }
    check(RefreshSegmentLogic.fmtMs(44_000L) == "44,0 s") { RefreshSegmentLogic.fmtMs(44_000L) }
    check(RefreshSegmentLogic.fmtMs(1_250L) == "1,3 s") { RefreshSegmentLogic.fmtMs(1_250L) }
    // Caso reale chat 6 (giro 44-67 s, dominante = attesa canale):
    val giro = RefreshSegmentTimes(canaleMs = 52_000L, invioNeonMs = 3_000L, riletturaNeonMs = 5_000L)
    check(RefreshSegmentLogic.dominantLabel(giro) == "canale (giro server)") { RefreshSegmentLogic.dominantLabel(giro) ?: "null" }
    check(RefreshSegmentLogic.measuredTotalMs(giro) == 60_000L) { RefreshSegmentLogic.measuredTotalMs(giro).toString() }
    val line = RefreshSegmentLogic.segmentLine(giro)
    check(line.contains("canale 52,0 s")) { line }
    check(line.contains("invio telefono→Neon 3,0 s")) { line }
    check(line.contains("rilettura da Neon 5,0 s")) { line }
    check(line.contains("totale misurato 60,0 s")) { line }
    check(line.contains("Dominante: canale (giro server).")) { line }
    check(line.contains("Health Connect non misurato")) { line }
    // Dominante alternativo: rilettura piu' lunga del canale.
    val giro2 = RefreshSegmentTimes(canaleMs = 2_000L, invioNeonMs = 1_000L, riletturaNeonMs = 9_000L)
    check(RefreshSegmentLogic.dominantLabel(giro2) == "rilettura da Neon") { RefreshSegmentLogic.dominantLabel(giro2) ?: "null" }
    // Nessun segmento misurato: niente dominante, totale n/d, mai un successo inventato.
    val vuoto = RefreshSegmentTimes()
    check(RefreshSegmentLogic.dominantLabel(vuoto) == null) { "dominante non nullo" }
    check(RefreshSegmentLogic.measuredTotalMs(vuoto) == null) { "totale non nullo" }
    check(RefreshSegmentLogic.segmentLine(vuoto).contains("totale misurato n/d")) { RefreshSegmentLogic.segmentLine(vuoto) }
    // elapsedMs: mai negativo.
    check(RefreshSegmentLogic.elapsedMs(1_000_000_000L, 3_500_000_000L) == 2_500L) { RefreshSegmentLogic.elapsedMs(1_000_000_000L, 3_500_000_000L).toString() }
    check(RefreshSegmentLogic.elapsedMs(5L, 4L) == 0L) { "elapsed negativo" }
    println("AggiornaSegmentiK877Check OK: segmenti K1 (dominante, formattazione, totale, vuoti onesti)")
}
