package it.evoluzione.evo4.ui.home

/**
 * Riga «Aggiorna» in Home (passo 480; forma dettata da Nicola il
 * 2026-12-24 08:07-08:08): UNA riga a tutta larghezza, piu' stretta in
 * verticale delle card normali, TUTTA la riga e' il tasto di
 * aggiornamento manuale di ENTRAMBI i canali (stesso comando del tasto
 * in Evoluzione, passo 479). Dentro: da una parte «Zepp», dall'altra
 * «Health», separate da una barra verticale CORTA (non per tutta
 * l'altezza). La riga sostituisce la vecchia striscia «Sync non
 * collegata · dati locali sul telefono» nella stessa posizione.
 *
 * CONTORNO secondo lo stato complessivo dei due canali:
 * - VERDE  = entrambi aggiornati;
 * - GIALLO = aggiornato uno solo dei due;
 * - ROSSO  = nessuno dei due aggiornato.
 * Lo stato di ciascun canale segue le regole di freschezza gia' in
 * vigore (LED delle sezioni dashboard, passo 468): canale aggiornato
 * se almeno un suo dato della dashboard ha il LED verde per il giorno
 * mostrato. Mai uno stato dichiarato senza dati: senza dashboard o
 * senza alcun LED verde il contorno e' ROSSO, mai verde presunto.
 * Logica pura, verificabile su host; la schermata rende solo questa.
 */
enum class HomeRefreshBorder { GREEN, YELLOW, RED }

object HomeRefreshBarLogic {

    /** Altezza della riga: ridotta rispetto alle card normali. */
    const val ROW_HEIGHT_DP: Int = 44

    /** La barra verticale di separazione copre meta' dell'altezza della riga (corta, mai intera). */
    const val DIVIDER_HEIGHT_FRACTION: Float = 0.5f

    const val ZEPP_LABEL: String = "Zepp"
    const val HEALTH_LABEL: String = "Health"

    /** Sintesi dei due stati canale nel colore del contorno. */
    fun borderFor(zeppFresh: Boolean, healthFresh: Boolean): HomeRefreshBorder = when {
        zeppFresh && healthFresh -> HomeRefreshBorder.GREEN
        zeppFresh || healthFresh -> HomeRefreshBorder.YELLOW
        else -> HomeRefreshBorder.RED
    }

    /** Canale aggiornato se almeno un dato delle sue sezioni ha LED verde. */
    fun channelFresh(sections: List<DashSection>): Boolean =
        sections.any { section -> (section.big + section.rows).any { it.fresh.ledGreen() } }
}
