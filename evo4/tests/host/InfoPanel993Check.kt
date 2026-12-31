import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoSurface

/**
 * Test del lotto 993 (Serie 2 · Coppia C · C2) — scritto PRIMA
 * dell'implementazione. Regola (scheda C/P C2, C=2 · P=1, stessa
 * famiglia delle Coppie B e di C1): (1) tap su ℹ -> pannello con
 * fonti, allarmi, tempi e «cosa non vedi qui» su Impostazioni;
 * (2) le informazioni tecniche stanno solo dietro il tap; assenze
 * sempre dichiarate, mai inventate.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    // 1) Impostazioni senza orario: fonti, allarme proprio assente
    //    dichiarato con rinvio, tempi dichiarati, cosa-non-vedi.
    val imp = InfoPanelLogic.settingsPanelLines(null)
    ck(imp.any { it.startsWith("Fonti:") && it.contains("dispositivo") && it.contains("Gemini") },
        "impostazioni fonti: $imp")
    ck(imp.any { it.startsWith("Allarmi: nessun allarme proprio") && it.contains("Dashboard") },
        "impostazioni allarmi: assenza propria dichiarata: $imp")
    ck(imp.any { it == "Tempi: ultimo aggiornamento non ancora noto." },
        "impostazioni tempi: assenza dichiarata: $imp")
    ck(imp.any { it.startsWith("Cosa non vedi qui:") && it.contains("Evoluzione") },
        "impostazioni cosa non vedi qui: $imp")

    // 2) Impostazioni con orario: riga tempi con orario, nessun null.
    val impOra = InfoPanelLogic.settingsPanelLines("07:52")
    ck(impOra.any { it == "Tempi: ultimo aggiornamento 07:52." },
        "impostazioni tempi con orario: $impOra")
    ck(impOra.none { it.contains("null") }, "nessun null reso: $impOra")

    // 3) Superficie nuova presente e scala compatta invariata.
    ck(InfoSurface.IMPOSTAZIONI.name == "IMPOSTAZIONI", "superficie IMPOSTAZIONI")
    ck(InfoPanelLogic.hiddenHereLines(InfoSurface.IMPOSTAZIONI).startsWith("Cosa non vedi qui:"),
        "hiddenHereLines IMPOSTAZIONI")
    ck(InfoPanelLogic.INFO_BUTTON_TEXT == "ℹ", "bottone ℹ")
    ck(InfoPanelLogic.BODY_SP <= 13, "scala compatta: ${InfoPanelLogic.BODY_SP}sp")

    println("InfoPanel993Check OK")
}
