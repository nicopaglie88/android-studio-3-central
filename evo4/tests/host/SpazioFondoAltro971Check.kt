import it.evoluzione.evo4.ui.altro.ALTRO_PLUS_CLEARANCE_DP
import it.evoluzione.evo4.ui.altro.AltroBottomGeometry
import it.evoluzione.evo4.ui.altro.altroBottomPaddingDp
import it.evoluzione.evo4.ui.altro.altroLastCardRestsAbovePlus
import it.evoluzione.evo4.ui.home.BAR_PLUS_DIAMETER_DP
import it.evoluzione.evo4.ui.home.BAR_PLUS_GAP_ABOVE_BAR_DP
import it.evoluzione.evo4.ui.home.FLOATING_BAR_CONTENT_CLEARANCE_DP
import it.evoluzione.evo4.ui.home.barPlusVisible
import java.io.File

/**
 * Lotto 971 (micro-correzione dichiarata, disposizione principale
 * 2026-12-30 04:32 punto 4): in Altro il «+» fluttuante (56dp +
 * stacco 16dp sopra la barra, lotto 968) non deve coprire l'angolo
 * «Apri ›» dell'ULTIMA card della pagina: la pagina riserva in
 * basso almeno la fascia del «+», cosi' l'ultima card scorre e si
 * posa interamente sopra la sua zona.
 * Test di regressione (metodo N): la variante ROSSA pre-correzione
 * con sole API pre-esistenti (barPlusGeometry del 968) falliva in
 * modo comportamentale — padding attuale 8dp: ultima card a
 * 96+8 = 104dp dal fondo, zona «+» fino a 132dp (inset 0): COPERTA.
 * Verde dopo il padding inferiore maggiorato in AltroLogic/Screen.
 */
fun main() {
    // La fascia dichiarata e' esattamente diametro + stacco del «+».
    check(ALTRO_PLUS_CLEARANCE_DP == BAR_PLUS_DIAMETER_DP + BAR_PLUS_GAP_ABOVE_BAR_DP) {
        "fascia fondo Altro = diametro «+» + stacco: $ALTRO_PLUS_CLEARANCE_DP"
    }
    check(ALTRO_PLUS_CLEARANCE_DP >= BAR_PLUS_DIAMETER_DP + BAR_PLUS_GAP_ABOVE_BAR_DP) {
        "fascia fondo Altro almeno pari all'altezza occupata dal «+» + stacco"
    }
    // Padding effettivo: base invariata + fascia; base negativa -> 0.
    check(altroBottomPaddingDp(8) == 80) { "padding inferiore Altro con base 8: ${altroBottomPaddingDp(8)}" }
    check(altroBottomPaddingDp(0) == ALTRO_PLUS_CLEARANCE_DP) { "padding inferiore Altro con base 0" }
    check(altroBottomPaddingDp(-5) == ALTRO_PLUS_CLEARANCE_DP) { "base negativa trattata come 0" }

    // Geometria con i valori reali: distanza contenitore 96
    // (MainActivity, passo 474), barra dichiarata 60, «+» 56+16.
    val clearance = FLOATING_BAR_CONTENT_CLEARANCE_DP
    val newPadding = altroBottomPaddingDp(8)
    for (inset in listOf(0, 16, 24, 36)) {
        // Lotto 972: stessa geometria, valori raccolti in AltroBottomGeometry.
        check(altroLastCardRestsAbovePlus(AltroBottomGeometry(clearance, newPadding, 60, inset, BAR_PLUS_DIAMETER_DP, BAR_PLUS_GAP_ABOVE_BAR_DP))) {
            "con il padding 971 l'ultima card deve posarsi SOPRA la zona «+» (inset $inset)"
        }
        // Controprova: col padding pre-correzione (sola base 8) la
        // stessa geometria resta SOTTO la zona «+» — e' il difetto.
        check(!altroLastCardRestsAbovePlus(AltroBottomGeometry(clearance, 8, 60, inset, BAR_PLUS_DIAMETER_DP, BAR_PLUS_GAP_ABOVE_BAR_DP))) {
            "controprova: col padding pre-971 l'ultima card deve risultare coperta (inset $inset)"
        }
    }

    // Guardia sorgente: AltroScreen applica il padding maggiorato
    // alla colonna scorrevole; «+» e barra non toccati (964/968).
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/altro/AltroScreen.kt").readText()
    check(screen.contains("altroBottomPaddingDp(AppDensity.SCREEN_V_PADDING_DP)")) {
        "AltroScreen deve usare altroBottomPaddingDp per il padding inferiore della colonna"
    }
    check(screen.contains("verticalScroll(rememberScrollState())")) {
        "la colonna Altro resta scorrevole: lo spazio aggiuntivo estende la corsa, non sposta le card"
    }
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(bar.contains("if (barPlusVisible(selectedRoute))") && bar.contains("plus.gapAboveBarDp")) {
        "«+» invariato: visibilita' solo-Altro (964) e stacco in flusso (968) non toccati dal 971"
    }
    check(barPlusVisible("altro") && !barPlusVisible("dashboard")) {
        "visibilita' del «+» invariata: solo in Altro"
    }
    println("SpazioFondoAltro971Check OK: fondo pagina Altro +${ALTRO_PLUS_CLEARANCE_DP}dp, ultima card sopra la zona «+» (inset 0..36), «+» invariato")
}
