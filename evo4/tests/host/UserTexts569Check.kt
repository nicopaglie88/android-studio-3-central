import it.evoluzione.evo4.ui.accessibilita.buildAccessibilityAudit
import it.evoluzione.evo4.ui.carico.buildPerceivedLoadState
import it.evoluzione.evo4.ui.personalizzazione.buildPersonalizationState

/**
 * Lotto 569 (audit A11 residuo): i testi visibili di Accessibilita',
 * Personalizzazione e Carico percepito usano linguaggio da utente:
 * niente formule interne «NON dichiarato, mai presunto» nei testi di
 * stato; i conteggi e gli esiti restano identici.
 */
fun main() {
    val a11y = buildAccessibilityAudit(null, null, emptyList(), emptyList(), emptyList(), 0)
    check(a11y.statusText.contains("tema non impostato") && a11y.statusText.contains("icona non impostata")) {
        "accessibilita' vuota in linguaggio utente: ${a11y.statusText}"
    }
    check(!a11y.statusText.contains("mai presunt") && !a11y.statusText.contains("NON dichiarat")) {
        "accessibilita': nessuna formula interna nel testo visibile: ${a11y.statusText}"
    }
    check(a11y.statusText.contains("tema e scala del sistema non vengono letti dall'app")) {
        "accessibilita': limite detto in chiaro: ${a11y.statusText}"
    }

    val pers = buildPersonalizationState(null, null, emptyList(), emptyList(), emptyList())
    check(pers.statusText.contains("tema non impostato") && pers.statusText.contains("densita' non impostata")) {
        "personalizzazione vuota in linguaggio utente: ${pers.statusText}"
    }
    check(!pers.statusText.contains("mai presunt") && !pers.statusText.contains("NON dichiarat") &&
        !pers.statusText.contains("SPEC-HOME")) {
        "personalizzazione: nessuna formula interna nel testo visibile: ${pers.statusText}"
    }

    val load = buildPerceivedLoadState(null, false, emptyList(), emptyList())
    check(load.statusText.contains("schermata non impostata") && load.statusText.contains("caricamento non impostato")) {
        "carico vuoto in linguaggio utente: ${load.statusText}"
    }
    check(!load.statusText.contains("mai presunt") && !load.statusText.contains("NON dichiarat")) {
        "carico: nessuna formula interna nel testo visibile: ${load.statusText}"
    }
    println("UserTexts569Check OK")
}
