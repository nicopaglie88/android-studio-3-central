import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.ui.aggiornamenti.buildAggiornamenti
import it.evoluzione.evo4.ui.aggiornamenti.buildOtaUiState
import it.evoluzione.evo4.ui.home.NAV_BAR_LABELS
import it.evoluzione.evo4.ui.home.navLabelSpec
import it.evoluzione.evo4.ui.home.navLabelStaysWhole

fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

fun main() {
    // (1) Barra: le 5 etichette reali (lotto 915, scheda n. 19: il «+»
    // non e' piu' una voce della barra), ognuna su una riga sola, intera.
    val fromBar = EvoBottomBar.map { item ->
        when (item) {
            is BottomBarItem.Dest -> item.destination.label
            BottomBarItem.Other -> "Altro"
            BottomBarItem.Insert -> "+ Inserisci"
        }
    }
    check(fromBar == NAV_BAR_LABELS, "etichette barra diverse da NAV_BAR_LABELS: $fromBar")
    check(NAV_BAR_LABELS.size == 5, "la barra deve avere 5 etichette")
    NAV_BAR_LABELS.forEach { label ->
        val spec = navLabelSpec(label)
        check(spec.maxLines == 1, "$label: maxLines deve essere 1, era ${spec.maxLines}")
        check(!spec.softWrap, "$label: softWrap deve essere false (parola mai spezzata)")
        check(navLabelStaysWhole(label), "$label: deve restare intera su una riga")
    }
    val allenamento = navLabelSpec("Allenamento")
    check(allenamento.fontSizeSp < navLabelSpec("Oggi").fontSizeSp,
        "Allenamento deve usare una dimensione ridotta rispetto alle etichette corte")
    // Passo 407: banda aggiornata col margine reale (sul dispositivo a 9sp
    // «Allenamento» restava tronca: il modello di larghezza la porta a 7-8sp).
    check(allenamento.fontSizeSp in 7..10, "Allenamento: dimensione etichetta fuori banda: ${allenamento.fontSizeSp}")

    // (2) Versione visibile: la release reale sta in testa all'etichetta.
    val withRelease = buildAggiornamenti("0.1.0+704", 704, "EVO4-704")
    check(withRelease.versionLabel == "Release installata: EVO4-704 · versione 0.1.0+704 (build 704)",
        "etichetta con release errata: ${withRelease.versionLabel}")
    val localBuild = buildAggiornamenti("0.1.0", 1, "build locale (nessuna release CI)")
    check(localBuild.versionLabel.startsWith("Release installata: build locale"), "build locale non dichiarata: ${localBuild.versionLabel}")
    val legacy = buildAggiornamenti("0.1.0", 1)
    check(legacy.versionLabel == "Versione installata: 0.1.0 (build 1)", "comportamento storico alterato: ${legacy.versionLabel}")
    val blankRelease = buildAggiornamenti("0.1.0", 1, "  ")
    check(blankRelease.versionLabel == legacy.versionLabel, "release vuota deve ricadere sul comportamento storico")
    val ui = buildOtaUiState("0.1.0+704", 704, null, null, null, null, "EVO4-704")
    check(ui.base.versionLabel.contains("EVO4-704"), "buildOtaUiState non propaga la release: ${ui.base.versionLabel}")
    check(ui.ota.installedLabel.contains("EVO4-704"), "buildOtaState non propaga la release: ${ui.ota.installedLabel}")
    println("NavLabelRelease389Check OK")
}
