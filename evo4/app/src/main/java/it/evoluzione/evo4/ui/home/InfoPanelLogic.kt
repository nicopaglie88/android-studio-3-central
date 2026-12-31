package it.evoluzione.evo4.ui.home

/** Superficie che chiede il pannello ℹ (lotto 990, Coppia B · B1). */
enum class InfoSurface { DASHBOARD, OGGI }

/**
 * Pattern ℹ (lotto 990, Serie 2 · Coppia B · B1 — scheda C/P:
 * C=2 · P=1, sola interfaccia): le informazioni tecniche delle
 * superfici stanno DIETRO un tap sul bottone «ℹ», in un pannello
 * a scala compatta chiuso di default. Contenuti del pannello:
 * fonti (canali + fonte di ciascuna sezione), allarmi (stato dei
 * canali detto a parole, come il contorno della barra Aggiorna),
 * tempi (orario dell'ultimo aggiornamento) e «cosa non vedi qui»
 * (dove stanno i contenuti che la facciata non mostra).
 * Spostamento dichiarato (manifesto 990, R19): l'etichetta fonte
 * delle sezioni non è più resa nella testata delle sezioni di
 * Oggi — vive solo in queste righe; nessun dato è rimosso.
 */
object InfoPanelLogic {

    const val INFO_BUTTON_TEXT: String = "ℹ"
    const val PANEL_TITLE: String = "Fonti, allarmi e tempi"

    /** Scala compatta del pannello: titolo e righe sotto la scala della facciata. */
    const val TITLE_SP: Int = 13
    const val BODY_SP: Int = 12

    /** Allarme a parole dallo stato dei due canali (stessa sintesi del contorno barra, lotto 480). */
    fun alarmText(zeppFresh: Boolean, healthFresh: Boolean): String = when (
        HomeRefreshBarLogic.borderFor(zeppFresh, healthFresh)
    ) {
        HomeRefreshBorder.GREEN -> "Allarmi: nessun allarme — entrambi i canali sono aggiornati."
        HomeRefreshBorder.YELLOW -> "Allarmi: un canale non è aggiornato (contorno giallo sulla barra Aggiorna)."
        HomeRefreshBorder.RED -> "Allarmi: nessun canale è aggiornato (contorno rosso sulla barra Aggiorna)."
    }

    /** Dove stanno i contenuti che la superficie NON mostra in facciata. */
    fun hiddenHereLines(surface: InfoSurface): String = when (surface) {
        InfoSurface.DASHBOARD ->
            "Cosa non vedi qui: i macro stanno nel Diario; il dettaglio di ogni numero sta dietro il tap sulla sua scheda; la linea del giorno sta in Oggi."
        InfoSurface.OGGI ->
            "Cosa non vedi qui: i numeri di sintesi stanno nella Dashboard; il dettaglio di un evento sta dietro il tap sulla sua riga, dove attivo."
    }

    /**
     * Righe del pannello, nell'ordine fonti · allarmi · tempi ·
     * cosa-non-vedi. Dashboard assente o orario ignoto = assenza
     * dichiarata, mai valori inventati.
     */
    fun panelLines(dashboard: HomeDashboard?, lastUpdateText: String?, surface: InfoSurface): List<String> {
        val lines = mutableListOf<String>()
        if (dashboard == null) {
            lines += "Fonti: stato dei canali non ancora disponibile."
        } else {
            lines += "Fonti: Zepp (bilancia) ${if (dashboard.zeppFresh) "aggiornato" else "non aggiornato"}" +
                " · Health (Fitbit Air) ${if (dashboard.healthFresh) "aggiornato" else "non aggiornato"}."
            if (dashboard.sections.isNotEmpty()) {
                lines += "Fonti delle sezioni: " + dashboard.sections.joinToString(" · ") { "${it.title}: ${it.sourceLabel}" }
            }
            lines += alarmText(dashboard.zeppFresh, dashboard.healthFresh)
        }
        val time = lastUpdateText?.takeIf { it.isNotBlank() }
        lines += if (time != null) "Tempi: ultimo aggiornamento $time." else "Tempi: ultimo aggiornamento non ancora noto."
        lines += hiddenHereLines(surface)
        return lines
    }
}
