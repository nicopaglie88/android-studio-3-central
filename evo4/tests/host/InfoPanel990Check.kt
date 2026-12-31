import it.evoluzione.evo4.ui.home.DashMetric
import it.evoluzione.evo4.ui.home.DashSection
import it.evoluzione.evo4.ui.home.FreshKind
import it.evoluzione.evo4.ui.home.HomeDashboard
import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoSurface

/**
 * Test del lotto 990 (Serie 2 · Coppia B · B1) — scritto PRIMA
 * dell'implementazione. Regola (scheda C/P B1, C=2 · P=1):
 * (1) tap su ℹ -> pannello con fonti, allarmi, tempi e «cosa non
 * vedi qui»; (2) le informazioni tecniche oggi in vista (etichetta
 * fonte delle sezioni) stanno solo dietro il tap — spostamento
 * dichiarato nel manifesto 990, nessuna rimozione: il contenuto
 * resta nelle righe del pannello.
 */
fun main() {
    fun ck(cond: Boolean, msg: String) { check(cond) { msg } }

    fun dash(zepp: Boolean, health: Boolean) = HomeDashboard(
        sections = listOf(
            DashSection("CORPO", "Bilancia Zepp", listOf(
                DashMetric("Peso", "88,3 kg", if (zepp) FreshKind.FRESH else FreshKind.STALE)), emptyList()),
            DashSection("ATTIVITÀ", "Fitbit Air", listOf(
                DashMetric("Passi", "1.234", if (health) FreshKind.FRESH else FreshKind.MISSING)), emptyList()),
        ),
        selectedIso = "2026-12-31", todayIso = "2026-12-31",
        zeppFresh = zepp, healthFresh = health,
    )

    // 1) Entrambi i canali aggiornati: nessun allarme, fonti e tempi presenti.
    val ok = InfoPanelLogic.panelLines(dash(true, true), "07:12", InfoSurface.DASHBOARD)
    ck(ok.any { it.startsWith("Fonti:") && it.contains("Zepp") && it.contains("Health") },
        "fonti: riga con entrambi i canali: $ok")
    ck(ok.any { it.contains("Fonti delle sezioni:") && it.contains("CORPO: Bilancia Zepp") && it.contains("ATTIVITÀ: Fitbit Air") },
        "fonti delle sezioni (spostate dalla facciata) nel pannello: $ok")
    ck(ok.any { it == "Allarmi: nessun allarme — entrambi i canali sono aggiornati." },
        "allarmi: nessun allarme coi due canali freschi: $ok")
    ck(ok.any { it == "Tempi: ultimo aggiornamento 07:12." },
        "tempi: orario dell'ultimo aggiornamento: $ok")
    ck(ok.any { it.startsWith("Cosa non vedi qui:") && it.contains("Diario") },
        "cosa non vedi qui (Dashboard): rimando al Diario: $ok")

    // 2) Un canale fermo: allarme singolo dichiarato, mai nascosto.
    val uno = InfoPanelLogic.panelLines(dash(true, false), null, InfoSurface.OGGI)
    ck(uno.any { it == "Allarmi: un canale non è aggiornato (contorno giallo sulla barra Aggiorna)." },
        "allarmi: un canale fermo dichiarato: $uno")
    ck(uno.any { it == "Tempi: ultimo aggiornamento non ancora noto." },
        "tempi: assenza dichiarata, nessun orario inventato: $uno")
    ck(uno.any { it.startsWith("Cosa non vedi qui:") && it.contains("Dashboard") },
        "cosa non vedi qui (Oggi): rimando alla Dashboard: $uno")

    // 3) Nessun canale: allarme totale.
    val nessuno = InfoPanelLogic.panelLines(dash(false, false), "06:40", InfoSurface.DASHBOARD)
    ck(nessuno.any { it == "Allarmi: nessun canale è aggiornato (contorno rosso sulla barra Aggiorna)." },
        "allarmi: nessun canale aggiornato: $nessuno")

    // 4) Dashboard assente: stato non disponibile dichiarato, pannello comunque onesto.
    val vuoto = InfoPanelLogic.panelLines(null, null, InfoSurface.OGGI)
    ck(vuoto.any { it.contains("stato dei canali non ancora disponibile") },
        "dashboard assente: assenza dichiarata: $vuoto")
    ck(vuoto.none { it.contains("Fonti delle sezioni:") },
        "dashboard assente: nessuna fonte di sezione inventata: $vuoto")

    // 5) Pattern: bottone e titolo a scala compatta dichiarati.
    ck(InfoPanelLogic.INFO_BUTTON_TEXT == "ℹ", "bottone ℹ")
    ck(InfoPanelLogic.PANEL_TITLE == "Fonti, allarmi e tempi", "titolo pannello")
    ck(InfoPanelLogic.BODY_SP <= 13, "scala compatta del pannello: ${InfoPanelLogic.BODY_SP}sp")

    println("InfoPanel990Check OK")
}
