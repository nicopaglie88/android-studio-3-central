import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoSurface

/**
 * Test del lotto 991 (Serie 2 · Coppia B · B2) — scritto PRIMA
 * dell'implementazione. Regola (scheda C/P B2, C=2 · P=1, gemella
 * di B1 lotto 990): (1) tap su ℹ -> pannello con fonti, allarmi,
 * tempi e «cosa non vedi qui» su Allenamento e Diario; (2) le
 * informazioni tecniche stanno solo dietro il tap — in Allenamento
 * lo stato del monitoraggio (monitorStatus, mai reso in facciata)
 * vive nel pannello; assenze sempre dichiarate, mai inventate.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    // 1) Allenamento con monitoraggio noto: fonti, allarme dal
    //    monitoraggio, tempi dichiarati, cosa-non-vedi.
    val all = InfoPanelLogic.trainingPanelLines("attivo · ultima scansione 07:30", null)
    ck(all.any { it.startsWith("Fonti:") && it.contains("Neon") && it.contains("Fitbit Air") },
        "allenamento fonti: $all")
    ck(all.any { it == "Allarmi: monitoraggio sessioni — attivo · ultima scansione 07:30." },
        "allenamento allarmi dal monitorStatus: $all")
    ck(all.any { it == "Tempi: ultimo aggiornamento non ancora noto." },
        "allenamento tempi: assenza dichiarata: $all")
    ck(all.any { it.startsWith("Cosa non vedi qui:") && it.contains("Dashboard") },
        "allenamento cosa non vedi qui: $all")

    // 2) Allenamento senza monitoraggio: assenza dichiarata.
    val allVuoto = InfoPanelLogic.trainingPanelLines(null, "07:41")
    ck(allVuoto.any { it == "Allarmi: stato del monitoraggio non ancora noto." },
        "allenamento senza monitorStatus: assenza dichiarata: $allVuoto")
    ck(allVuoto.any { it == "Tempi: ultimo aggiornamento 07:41." },
        "allenamento tempi con orario: $allVuoto")
    ck(allVuoto.none { it.contains("null") }, "nessun null reso: $allVuoto")

    // 3) Diario: fonti (chat collegata, Atwater, motore), nessun
    //    allarme proprio dichiarato, cosa-non-vedi onesto.
    val dia = InfoPanelLogic.diaryPanelLines(null)
    ck(dia.any { it.startsWith("Fonti:") && it.contains("chat di inserimento") && it.contains("Atwater") },
        "diario fonti: $dia")
    ck(dia.any { it.startsWith("Allarmi: nessun allarme proprio") && it.contains("Dashboard") },
        "diario allarmi: assenza propria dichiarata: $dia")
    ck(dia.any { it == "Tempi: ultimo aggiornamento non ancora noto." },
        "diario tempi: assenza dichiarata: $dia")
    ck(dia.any { it.startsWith("Cosa non vedi qui:") && it.contains("chat collegata") },
        "diario cosa non vedi qui: inserimento nella chat: $dia")

    // 4) Superfici nuove presenti e scala compatta invariata.
    ck(InfoSurface.ALLENAMENTO.name == "ALLENAMENTO", "superficie ALLENAMENTO")
    ck(InfoSurface.DIARIO.name == "DIARIO", "superficie DIARIO")
    ck(InfoPanelLogic.hiddenHereLines(InfoSurface.ALLENAMENTO).startsWith("Cosa non vedi qui:"),
        "hiddenHereLines ALLENAMENTO")
    ck(InfoPanelLogic.hiddenHereLines(InfoSurface.DIARIO).startsWith("Cosa non vedi qui:"),
        "hiddenHereLines DIARIO")
    ck(InfoPanelLogic.INFO_BUTTON_TEXT == "ℹ", "bottone ℹ")
    ck(InfoPanelLogic.BODY_SP <= 13, "scala compatta: ${InfoPanelLogic.BODY_SP}sp")

    println("InfoPanel991Check OK")
}
