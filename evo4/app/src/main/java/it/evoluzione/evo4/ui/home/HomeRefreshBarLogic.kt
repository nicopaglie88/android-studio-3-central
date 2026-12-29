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

/** Da dove arriva l'icona di un canale nella riga «Aggiorna» (passo 488). */
enum class ChannelIconSource { INSTALLED_APP, BUNDLED_ASSET }

/**
 * Icona di un canale (passo 488, Nicola 2026-12-24 12:30: «Non si
 * possono mettere le icone delle rispettive app? E cancellare z e
 * h?»): al posto dei distintivi con LETTERA ci sono le ICONE ORIGINALI
 * delle due app. Via preferita: icona letta sul telefono dall'app
 * installata (PackageManager), provando in ordine i pacchetti
 * candidati del canale; se nessun pacchetto risulta installato,
 * ripiego sull'asset incluso nell'app che riproduce l'icona
 * originale. MAI tornare ai distintivi con lettera.
 */
data class ChannelIconSpec(
    val label: String,
    val candidatePackages: List<String>,
    val fallbackAssetName: String,
    val iconSizeDp: Int = 24,
)

object ChannelIconLogic {

    val ZEPP_SPEC: ChannelIconSpec = ChannelIconSpec(
        label = HomeRefreshBarLogic.ZEPP_LABEL,
        candidatePackages = listOf(
            "com.huami.watch.hmwatchmanager", // Zepp (ex Amazfit)
            "com.xiaomi.hm.health", // Zepp Life
        ),
        fallbackAssetName = "ic_channel_zepp",
    )

    val HEALTH_SPEC: ChannelIconSpec = ChannelIconSpec(
        label = HomeRefreshBarLogic.HEALTH_LABEL,
        candidatePackages = listOf(
            "com.google.android.apps.healthdata",
            "com.fitbit.FitbitMobile",
            "com.google.android.apps.fitness",
        ),
        fallbackAssetName = "ic_channel_health",
    )

    val SPECS: List<ChannelIconSpec> = listOf(ZEPP_SPEC, HEALTH_SPEC)

    /** Primo pacchetto candidato realmente installato, o null. */
    fun installedPackageFor(spec: ChannelIconSpec, installedPackages: Set<String>): String? =
        spec.candidatePackages.firstOrNull { it in installedPackages }

    /** Fonte dell'icona: app installata se presente, altrimenti asset incluso. Mai lettera. */
    fun iconSourceFor(spec: ChannelIconSpec, installedPackages: Set<String>): ChannelIconSource =
        if (installedPackageFor(spec, installedPackages) != null) ChannelIconSource.INSTALLED_APP
        else ChannelIconSource.BUNDLED_ASSET
}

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

    // ---- Stato di attesa NELLA riga (lotto 601, residuo AGG-598
    // provato sul campo sulla build 880, 2026-12-25 20:51-21:13):
    // al tap su «Aggiorna» la richiesta partiva e l'attesa attiva
    // (lotto 598) aggiornava solo il testo in Evoluzione: nella riga
    // in Home/Dashboard non si vedeva NESSUNO stato di lavoro.
    // Qui la riga mostra indicatore + testo breve finche' l'attesa
    // e' in corso; a esito chiuso (fatto/fallito) la riga torna ai
    // due canali e il dettaglio resta in Evoluzione. Mai dichiarare
    // «aggiornato» nella riga: quello stato non esiste qui.
    const val WAITING_TEXT: String = "Aggiornamento in corso…"
    const val ARRIVING_TEXT: String = "Aggiornamento in arrivo…"

    /**
     * Testo breve di stato per la riga, o null se la riga deve
     * mostrare i due canali. In corso: aggiornamento manuale in
     * esecuzione, attesa attiva (testo «Aggiornamento in corso…» di
     * RefreshWaitLogic) o richiesta appena registrata in attesa dei
     * fetcher. Tetto scaduto: «in arrivo», mai «aggiornato».
     */
    /**
     * Etichetta dell'orario dell'ultimo aggiornamento dati, a destra
     * nella striscia (lotto 911, E99/scheda n. 21): «agg. HH:mm» con
     * l'orario vero esposto dal canale (E82); senza orario noto la
     * striscia resta com'era (null, mai un'ora inventata).
     */
    fun lastUpdateLabel(timeText: String?): String? =
        timeText?.takeIf { it.isNotBlank() }?.let { "agg. $it" }

    fun rowStatusText(running: Boolean, statusText: String?): String? = when {
        running -> WAITING_TEXT
        statusText == null -> null
        statusText.startsWith("Aggiornamento in corso") -> WAITING_TEXT
        statusText.startsWith("Aggiornamento ancora in arrivo") -> ARRIVING_TEXT
        statusText.startsWith("Richiesta di aggiornamento") -> WAITING_TEXT
        statusText.startsWith("Richiesta n.") && statusText.contains("registrata") -> WAITING_TEXT
        else -> null
    }
}
