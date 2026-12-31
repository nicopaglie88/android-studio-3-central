import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoSurface

/**
 * Test del lotto 992 (Serie 2 · Coppia C · C1) — scritto PRIMA
 * dell'implementazione. Regola (scheda C/P C1, C=2 · P=1, stessa
 * famiglia delle Coppie B): (1) tap su ℹ -> pannello con fonti,
 * allarmi, tempi e «cosa non vedi qui» su Altro; (2) le
 * informazioni tecniche stanno solo dietro il tap; assenze
 * sempre dichiarate, mai inventate.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    // 1) Altro senza orario: fonti, allarme proprio assente
    //    dichiarato con rinvio, tempi dichiarati, cosa-non-vedi.
    val alt = InfoPanelLogic.altroPanelLines(null)
    ck(alt.any { it.startsWith("Fonti:") && it.contains("Evoluzione") && it.contains("dispositivo") },
        "altro fonti: $alt")
    ck(alt.any { it.startsWith("Allarmi: nessun allarme proprio") && it.contains("Dashboard") },
        "altro allarmi: assenza propria dichiarata: $alt")
    ck(alt.any { it == "Tempi: ultimo aggiornamento non ancora noto." },
        "altro tempi: assenza dichiarata: $alt")
    ck(alt.any { it.startsWith("Cosa non vedi qui:") && it.contains("Diagnostica") },
        "altro cosa non vedi qui: $alt")

    // 2) Altro con orario: riga tempi con orario, nessun null.
    val altOra = InfoPanelLogic.altroPanelLines("07:52")
    ck(altOra.any { it == "Tempi: ultimo aggiornamento 07:52." },
        "altro tempi con orario: $altOra")
    ck(altOra.none { it.contains("null") }, "nessun null reso: $altOra")

    // 3) Superficie nuova presente e scala compatta invariata.
    ck(InfoSurface.ALTRO.name == "ALTRO", "superficie ALTRO")
    ck(InfoPanelLogic.hiddenHereLines(InfoSurface.ALTRO).startsWith("Cosa non vedi qui:"),
        "hiddenHereLines ALTRO")
    ck(InfoPanelLogic.INFO_BUTTON_TEXT == "ℹ", "bottone ℹ")
    ck(InfoPanelLogic.BODY_SP <= 13, "scala compatta: ${InfoPanelLogic.BODY_SP}sp")

    println("InfoPanel992Check OK")
}
