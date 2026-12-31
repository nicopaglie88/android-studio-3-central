package it.evoluzione.evo4.ui.home

/** Superficie che chiede il pannello ℹ (lotto 990, Coppia B · B1; ALLENAMENTO/DIARIO dal lotto 991, B2; ALTRO dal lotto 992, Coppia C · C1; IMPOSTAZIONI dal lotto 993, Coppia C · C2). */
enum class InfoSurface { DASHBOARD, OGGI, ALLENAMENTO, DIARIO, ALTRO, IMPOSTAZIONI }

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
        InfoSurface.ALLENAMENTO ->
            "Cosa non vedi qui: i numeri di sintesi stanno nella Dashboard; i pasti stanno nel Diario; la gestione completa delle schede sta nella sua pagina."
        InfoSurface.DIARIO ->
            "Cosa non vedi qui: l'inserimento si fa nella chat collegata (card sopra i pasti); i numeri di sintesi stanno nella Dashboard; la linea del giorno sta in Oggi."
        InfoSurface.ALTRO ->
            "Cosa non vedi qui: i numeri del giorno stanno in Dashboard e Oggi; il dettaglio tecnico sta in Diagnostica, dentro «Strumenti e diagnostica»; lo stato delle fonti sta in Evoluzione."
        InfoSurface.IMPOSTAZIONI ->
            "Cosa non vedi qui: i numeri che questi obiettivi alimentano stanno in Dashboard e nel Diario; lo stato delle fonti sta in Evoluzione; il dettaglio dei gruppi sta nell'area tecnica di questa pagina."
    }

    /** Riga tempi condivisa: orario ignoto = assenza dichiarata, mai inventata. */
    private fun timeLine(lastUpdateText: String?): String {
        val time = lastUpdateText?.takeIf { it.isNotBlank() }
        return if (time != null) "Tempi: ultimo aggiornamento $time." else "Tempi: ultimo aggiornamento non ancora noto."
    }

    /**
     * Lotto 991 (Coppia B · B2): righe del pannello ℹ di
     * Allenamento. Fonti dichiarate della superficie (schede e
     * sedute in app/Neon, attività e battito dai canali
     * Health/Fitbit Air, riconciliazione del Worker); l'allarme è
     * lo stato del monitoraggio sessioni (monitorStatus, parametro
     * esistente mai reso in facciata — SPOSTATO dichiarato nel
     * manifesto 991: vive solo qui); assenza = dichiarata.
     */
    fun trainingPanelLines(monitorStatus: String?, lastUpdateText: String?): List<String> {
        val lines = mutableListOf<String>()
        lines += "Fonti: schede e sedute salvate in app e su Neon · attività e battito dai canali Health (Fitbit Air) · riconciliazione dal Worker (session_matches)."
        val monitor = monitorStatus?.takeIf { it.isNotBlank() }
        lines += if (monitor != null) "Allarmi: monitoraggio sessioni — $monitor."
            else "Allarmi: stato del monitoraggio non ancora noto."
        lines += timeLine(lastUpdateText)
        lines += hiddenHereLines(InfoSurface.ALLENAMENTO)
        return lines
    }

    /**
     * Lotto 991 (Coppia B · B2): righe del pannello ℹ del Diario.
     * Fonti dichiarate della superficie (pasti dalla chat di
     * inserimento collegata via Neon, obiettivo dai macro di
     * Nicola a fattori Atwater, presunte dal motore EVO); il
     * Diario non ha allarmi propri — lo stato dei canali sta nel
     * pannello ℹ della Dashboard, dichiarato qui.
     */
    fun diaryPanelLines(lastUpdateText: String?): List<String> {
        val lines = mutableListOf<String>()
        lines += "Fonti: pasti dalla chat di inserimento collegata, sincronizzati via Neon · obiettivo dai tuoi macro (Atwater) · presunte dal motore EVO."
        lines += "Allarmi: nessun allarme proprio di questa pagina — lo stato dei canali sta nel pannello ℹ della Dashboard."
        lines += timeLine(lastUpdateText)
        lines += hiddenHereLines(InfoSurface.DIARIO)
        return lines
    }

    /**
     * Lotto 992 (Coppia C · C1): righe del pannello ℹ di Altro.
     * Fonti dichiarate della superficie (testata dai dati locali
     * sul dispositivo, sezioni collegate in app, stato delle fonti
     * nella pagina Evoluzione); Altro non ha allarmi propri — lo
     * stato dei canali sta nel pannello ℹ della Dashboard,
     * dichiarato qui; tempi con assenza dichiarata.
     */
    fun altroPanelLines(lastUpdateText: String?): List<String> {
        val lines = mutableListOf<String>()
        lines += "Fonti: testata dai dati locali su questo dispositivo · sezioni collegate in app · stato delle fonti e sincronizzazione in Evoluzione."
        lines += "Allarmi: nessun allarme proprio di questa pagina — lo stato dei canali sta nel pannello ℹ della Dashboard."
        lines += timeLine(lastUpdateText)
        lines += hiddenHereLines(InfoSurface.ALTRO)
        return lines
    }

    /**
     * Lotto 993 (Coppia C · C2): righe del pannello ℹ di
     * Impostazioni. Fonti dichiarate della superficie (obiettivi,
     * profilo e macro salvati su questo dispositivo; chiave Gemini
     * che resta solo sul telefono); Impostazioni non ha allarmi
     * propri — lo stato dei canali sta nel pannello ℹ della
     * Dashboard, dichiarato qui; tempi con assenza dichiarata.
     */
    fun settingsPanelLines(lastUpdateText: String?): List<String> {
        val lines = mutableListOf<String>()
        lines += "Fonti: obiettivi, profilo e macro salvati su questo dispositivo · chiave Gemini che resta solo su questo telefono."
        lines += "Allarmi: nessun allarme proprio di questa pagina — lo stato dei canali sta nel pannello ℹ della Dashboard."
        lines += timeLine(lastUpdateText)
        lines += hiddenHereLines(InfoSurface.IMPOSTAZIONI)
        return lines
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
        lines += timeLine(lastUpdateText)
        lines += hiddenHereLines(surface)
        return lines
    }
}
