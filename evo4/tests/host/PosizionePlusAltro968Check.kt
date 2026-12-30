import it.evoluzione.evo4.ui.home.BAR_PLUS_GAP_ABOVE_BAR_DP
import it.evoluzione.evo4.ui.home.barPlusGeometry
import it.evoluzione.evo4.ui.home.barPlusSpec
import it.evoluzione.evo4.ui.home.barPlusVisible
import java.io.File

/**
 * Lotto 968 (scheda n. 27 riaperta sul punto POSIZIONE, disposizione
 * principale 2026-12-30 03:40): in Altro il «+» deve fluttuare
 * nell'AREA DELLA PAGINA, lato destro, SOPRA la barra e STACCATO
 * da essa — MAI sovrapposto alla quinta voce «Altro» (icona ed
 * etichetta sempre interamente visibili e toccabili).
 * Test di regressione scritto PRIMA della correzione (metodo N):
 * la variante con sole API pre-esistenti era ROSSA in modo
 * comportamentale — con inset di sistema 16dp il bordo del «+» a
 * offset fisso 74dp cadeva DENTRO la barra reale (60+16=76dp,
 * stacco -2). Verde dopo l'ancoraggio in flusso con stacco puro.
 */
fun main() {
    val spec = barPlusSpec()
    check(spec.gapAboveBarDp == BAR_PLUS_GAP_ABOVE_BAR_DP && spec.gapAboveBarDp >= 12) {
        "stacco dichiarato del «+» sopra la barra: ${spec.gapAboveBarDp}dp"
    }
    check(spec.endMarginDp in 8..24) { "«+» a destra, area pagina lato Altro: ${spec.endMarginDp}dp" }
    // Geometria pura: per ogni inset di sistema plausibile la
    // regione del «+» e' disgiunta dalla regione della barra e lo
    // stacco e' esattamente il gap dichiarato (mai negativo, mai
    // dipendente da un offset assoluto giusto per un solo inset).
    for (inset in listOf(0, 16, 24, 36, 48)) {
        val g = barPlusGeometry(barContentHeightDp = 60, systemNavInsetDp = inset)
        check(g.barTopFromBottomDp == 60 + inset) { "bordo superiore barra con inset $inset: $g" }
        check(!g.overlapsBar) { "il «+» NON deve sovrapporsi alla barra (inset $inset): $g" }
        check(g.gapAboveBarDp == spec.gapAboveBarDp) { "stacco effettivo = dichiarato (inset $inset): $g" }
        check(g.plusBottomFromBottomDp == g.barTopFromBottomDp + spec.gapAboveBarDp) {
            "bordo inferiore «+» subito sopra la barra con lo stacco (inset $inset): $g"
        }
        check(g.plusTopFromBottomDp == g.plusBottomFromBottomDp + spec.diameterDp) {
            "regione «+» coerente col diametro (inset $inset): $g"
        }
    }
    // Presenza (lotto 964) invariata: solo in Altro.
    check(barPlusVisible("altro")) { "il «+» deve restare visibile in Altro" }
    for (route in listOf("oggi", "allenamento", "diario", "dashboard")) {
        check(!barPlusVisible(route)) { "il «+» deve restare assente da $route" }
    }
    // Guardia sorgente: il render e' in FLUSSO sopra la barra
    // (riga del «+» prima della colonna barra nella stessa Column),
    // non piu' un overlay ancorato al fondo sopra le voci.
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(!bar.contains("Alignment.BottomEnd")) {
        "ancoraggio overlay BottomEnd rimosso: il «+» non deve piu' stare sopra la voce Altro"
    }
    check(!bar.contains("plus.bottomOffsetDp")) {
        "nessun offset assoluto dal fondo per il «+»: la posizione nasce dal flusso sopra la barra"
    }
    check(bar.contains("plus.gapAboveBarDp")) {
        "lo stacco sopra la barra deve venire dalla specifica pura (gapAboveBarDp)"
    }
    check(bar.indexOf("barPlusVisible(selectedRoute)") < bar.indexOf("navigationBarsPadding()")) {
        "la riga del «+» deve essere resa PRIMA (sopra) della colonna della barra"
    }
    check(bar.contains("if (barPlusVisible(selectedRoute))")) {
        "visibilita' solo-Altro (964) invariata"
    }
    check(bar.contains("onQuickAdd()") && bar.contains("CircleShape")) {
        "comportamento invariato: cerchio che apre il menu' di inserimento esistente"
    }
    println("PosizionePlusAltro968Check OK: «+» in Altro sopra la barra, staccato di ${spec.gapAboveBarDp}dp, mai sulla voce Altro (inset 0..48)")
}
