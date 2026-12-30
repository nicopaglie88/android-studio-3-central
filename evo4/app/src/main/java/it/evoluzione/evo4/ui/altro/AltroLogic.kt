package it.evoluzione.evo4.ui.altro

/**
 * Logica pura della sezione «Altro» (SPEC-HOME §2.8 + voci checklist
 * aggiunte nel tempo: Account, Allegati,
 * Diagnostica, Misure personalizzate,
 * Pianificazione, OCR schede/etichette,
 * Copia pasti, Dimagrimento, Grafici, Health Connect,
 * Freschezza, Accessibilita', Carico, Formule,
 * Widget). Tutte le voci hanno una schermata
 * reale (route non nulla). Il riepilogo in testata usa solo fatti
 * locali (giorni con dati, schede).
 *
 * Passo 407 (pulizia da verifica remota, raggruppamento chiesto da
 * Nicola il 2026-12-23): in primo piano SOLO le voci d'uso vero —
 * Evoluzione, Storici, Impostazioni, Account — e TUTTE le altre sotto
 * UNA unica voce contenitore, nessuna voce eliminata.
 * Lotto 626 (audit ottimizzazioni 2026-12-26 13:51): il contenitore si
 * chiama «Strumenti e diagnostica» — e' l'area tecnica dell'app, non
 * un secondo menu quotidiano.
 * Descrizioni riscritte in linguaggio utente semplice e corto: i
 * contenuti tecnici di dettaglio restano nelle singole schermate e in
 * Diagnostica, non piu' nel catalogo.
 */
data class AltroEntry(
    val label: String,
    val description: String,
    /** Rotta di navigazione se la sezione esiste; null = non ancora disponibile. */
    val route: String?,
) {
    val available: Boolean get() = route != null
    val statusText: String get() = if (available) "Apri ›" else "Non ancora disponibile"
}

/** Voci in primo piano nel menu' Altro (uso vero, ordine di Nicola).
 *  Lotto 961 (D4): non piu' rese come lista dalla schermata — le stesse
 *  voci vivono nelle tre famiglie [ALTRO_FAMILIES]; la costante resta
 *  come riferimento di compatibilita' per i check storici. */
val ALTRO_PRIMARY_LABELS: List<String> = listOf("Evoluzione", "Storici", "Impostazioni", "Account")

/** Lotto 961 (D4, dossier unico — chiude V4-10 di E68): una famiglia
 *  della pagina Altro: nome + voci compatte a un tap. */
data class AltroFamily(
    val name: String,
    val entries: List<AltroEntry>,
)

const val ALTRO_FAMILY_DATI = "Dati"
const val ALTRO_FAMILY_ALLENAMENTI = "Allenamenti"
const val ALTRO_FAMILY_ACCOUNT_APP = "Account e app"

/** Etichette di catalogo gia' rappresentate nelle famiglie: il
 *  contenitore tecnico non le ripete (niente doppioni, R19). */
val ALTRO_FAMILY_CATALOG_LABELS: List<String> =
    listOf("Evoluzione", "Storici", "Impostazioni", "Account", "Aggiornamenti")

/**
 * Le TRE FAMIGLIE della pagina Altro (D4, disegno chat 4):
 * - Dati: Storici · «Evoluzione e fonti» (rotta evoluzione esistente)
 * - Allenamenti: «Tutti gli allenamenti» (rotta storici: la vista del
 *   lotto 955 sta in testa a StoriciScreen — residuo C2 chiuso qui) ·
 *   «Rilevamento automatico» (rotta rilevamento: apre Allenamento,
 *   dove vive la riga-monitor)
 * - Account e app: Account · «Impostazioni e obiettivi» (rotta
 *   impostazioni esistente) · Aggiornamenti
 * Le altre 17 voci del catalogo NON sono nelle famiglie e NON sono
 * rimosse: restano nel contenitore «Strumenti e diagnostica»
 * (residuo dichiarato nel manifesto 961).
 */
val ALTRO_FAMILIES: List<AltroFamily> = listOf(
    AltroFamily(ALTRO_FAMILY_DATI, listOf(
        AltroEntry("Storici", "Misure, pasti e allenamenti passati", "storici"),
        AltroEntry("Evoluzione e fonti", "Fonti collegate, sincronizzazione e dati", "evoluzione"),
    )),
    AltroFamily(ALTRO_FAMILY_ALLENAMENTI, listOf(
        AltroEntry("Tutti gli allenamenti", "Pesi e Cardio del giorno, per data", "storici"),
        AltroEntry("Rilevamento automatico", "Sessioni riconosciute da sole in Allenamento", "rilevamento"),
    )),
    AltroFamily(ALTRO_FAMILY_ACCOUNT_APP, listOf(
        AltroEntry("Account", "Accesso e sessione sul dispositivo", "account"),
        AltroEntry("Impostazioni e obiettivi", "Obiettivi, calcoli e preferenze", "impostazioni"),
        AltroEntry("Aggiornamenti", "Versione installata e aggiornamenti", "aggiornamenti"),
    )),
)

/** Lotto 961 (D4): padding verticale delle righe compatte di famiglia
 *  (una riga sola: etichetta + «Apri ›») — la pagina intera, a
 *  contenitore chiuso, sta in una schermata senza scorrimento. */
const val ALTRO_FAMILY_ROW_V_PADDING_DP: Int = 4

/** Etichetta dell'unica voce contenitore (area tecnica) con tutte le altre sezioni. */
const val ALTRO_GROUP_LABEL = "Strumenti e diagnostica"

/** Lotto 783 (E55, quadro C.6): padding verticale compatto delle righe-indice del menu Altro.
 *  Lotto 809 (E68, V4-10): 10 -> 6 — le schede misurate dalla chat 4
 *  sulla 1017 erano ~215-240 px (~62-68 dp); a 6 dp la scheda scende
 *  a ~54 dp senza toccare testi, voci ne' rotte. */
const val ALTRO_ENTRY_V_PADDING_DP: Int = 6
const val ALTRO_GROUP_V_PADDING_DP: Int = 6

/**
 * Lotto 971 (micro-correzione dichiarata, disposizione principale
 * 2026-12-30 04:32 punto 4): spazio inferiore AGGIUNTIVO della
 * pagina Altro perche' il «+» fluttuante (solo in Altro, lotti
 * 964/968: cerchio 56dp in flusso sopra la barra, staccato di
 * 16dp) non copra l'angolo «Apri ›» dell'ULTIMA card. La fascia
 * occupata dal «+» sopra il bordo superiore della barra e'
 * diametro (BAR_PLUS_DIAMETER_DP = 56, FloatingBarLogic) + stacco
 * (BAR_PLUS_GAP_ABOVE_BAR_DP = 16) = 72dp: il padding inferiore
 * della colonna scorrevole deve crescere almeno di questa fascia,
 * cosi' a fine scorrimento l'ultima card si posa interamente
 * SOPRA la zona del «+». Costante documentata qui per non
 * accoppiare la logica pura di Altro a quella della barra.
 */
const val ALTRO_PLUS_CLEARANCE_DP: Int = 72

/** Padding inferiore effettivo della pagina Altro (lotto 971):
 *  base invariata + fascia del «+»; base negativa trattata come 0. */
fun altroBottomPaddingDp(baseBottomPaddingDp: Int): Int =
    baseBottomPaddingDp.coerceAtLeast(0) + ALTRO_PLUS_CLEARANCE_DP

/**
 * Geometria del fondo pagina Altro (lotto 972): i 6 valori della
 * geometria pura del lotto 971 raccolti in un'unica data class —
 * correzione strutturale detekt LongParameterList (CI 971 rossa,
 * classe E28/analisi statica), comportamento INVARIATO: la
 * funzione sotto riceve questa sola geometria invece di 6
 * parametri scalari (soglia detekt 6), senza alzare soglie e
 * senza voci di baseline.
 */
data class AltroBottomGeometry(
    val containerClearanceDp: Int,
    val pageBottomPaddingDp: Int,
    val barContentHeightDp: Int,
    val systemNavInsetDp: Int,
    val plusDiameterDp: Int,
    val plusGapAboveBarDp: Int,
)

/**
 * Geometria pura del fondo pagina Altro (lotto 971, firma
 * raccolta in [AltroBottomGeometry] dal lotto 972), in dp dal
 * fondo schermo: a fine scorrimento il bordo inferiore dell'ultima
 * card si posa a (distanza contenitore + padding inferiore pagina)
 * dal fondo; la zona del «+» arriva a (altezza barra + inset di
 * sistema + stacco + diametro). True se l'ultima card resta
 * interamente sopra la zona del «+» (mai coperta, «Apri ›»
 * visibile e toccabile). Col padding pre-971 (sola base 8dp) la
 * stessa geometria e' falsa: 96+8 = 104 < 60+0+16+56 = 132.
 */
fun altroLastCardRestsAbovePlus(geometry: AltroBottomGeometry): Boolean {
    val lastCardBottomFromBottomDp = geometry.containerClearanceDp + geometry.pageBottomPaddingDp
    val plusTopFromBottomDp = geometry.barContentHeightDp + geometry.systemNavInsetDp.coerceAtLeast(0) +
        geometry.plusGapAboveBarDp + geometry.plusDiameterDp
    return lastCardBottomFromBottomDp >= plusTopFromBottomDp
}

val AltroCatalog: List<AltroEntry> = listOf(
    AltroEntry("Evoluzione", "Fonti collegate, sincronizzazione e dati", "evoluzione"),
    AltroEntry("Storici", "Misure, pasti e allenamenti passati", "storici"),
    AltroEntry("Impostazioni", "Obiettivi, calcoli e preferenze", "impostazioni"),
    AltroEntry("Backup / Export", "Copia di sicurezza ed esportazione dei dati", "backup"),
    AltroEntry("Aggiornamenti", "Versione installata e aggiornamenti", "aggiornamenti"),
    AltroEntry("Account", "Accesso e sessione sul dispositivo", "account"),
    AltroEntry("Allegati", "Foto e documenti collegati ai tuoi dati", "allegati"),
    AltroEntry("Diagnostica", "Informazioni tecniche e ultimo errore", "diagnostica"),
    AltroEntry("Misure personalizzate", "Misure create da te", "misurepers"),
    AltroEntry("Pianificazione settimanale", "Settimane di allenamento e scarico", "pianificazione"),
    AltroEntry("OCR schede", "Leggi una scheda da foto e rivedila", "ocr"),
    AltroEntry("OCR etichette", "Leggi un'etichetta da foto e rivedila", "ocrlabel"),
    AltroEntry("Copia pasti e template", "Copia pasti e salva modelli", "copiapasti"),
    AltroEntry("Dimagrimento", "Andamento del peso e traguardo", "dimagrimento"),
    AltroEntry("Grafici", "Andamenti nel tempo", "grafici"),
    AltroEntry("Granularita' Health Connect", "Permessi per ogni tipo di dato", "hcgranularita"),
    AltroEntry("Storico e sync Health Connect", "Dati Health Connect degli ultimi 7 giorni", "hcsync"),
    AltroEntry("Freschezza globale", "Quanto sono recenti i dati di ogni fonte", "freschezza"),
    AltroEntry("Accessibilita'", "Testi grandi, contrasto e tocchi ampi", "accessibilita"),
    AltroEntry("Carico percepito", "Come l'app mostra i caricamenti", "carico"),
    AltroEntry("Formule", "Coefficienti dei calcoli", "formule"),
    AltroEntry("Widget e scorciatoie", "Widget sulla schermata del telefono e scorciatoie", "widget"),
)

data class AltroUiState(
    val headerText: String,
    /** Catalogo completo, ordine storico (compatibilita' e test). */
    val entries: List<AltroEntry>,
    /** Voci in primo piano (passo 407): Evoluzione, Storici, Impostazioni, Account.
     *  Lotto 961: campo di compatibilita' — la schermata rende [families]. */
    val primaryEntries: List<AltroEntry> = entries.filter { it.label in ALTRO_PRIMARY_LABELS },
    /** Lotto 961 (D4): le tre famiglie compatte rese in pagina. */
    val families: List<AltroFamily> = ALTRO_FAMILIES,
    /** Le voci NON rappresentate nelle famiglie, sotto l'unica voce
     *  contenitore [ALTRO_GROUP_LABEL] (17 voci: nessuna rimossa). */
    val groupedEntries: List<AltroEntry> = entries.filter { it.label !in ALTRO_FAMILY_CATALOG_LABELS },
)

/**
 * @param localDays giorni con dati presenti in locale (Room); 0 = archivio vuoto
 * @param planCount schede locali presenti; valori negativi trattati come 0
 */
fun buildAltroState(localDays: Int, planCount: Int): AltroUiState {
    val days = localDays.coerceAtLeast(0)
    val plans = planCount.coerceAtLeast(0)
    // Lotto 568 (audit A11): singolare/plurale corretti («1 scheda»).
    val daysLabel = if (days == 1) "1 giorno" else "$days giorni"
    val plansLabel = if (plans == 1) "1 scheda" else "$plans schede"
    val headerText = when {
        days == 0 && plans == 0 ->
            "Nessun dato locale su questo dispositivo: le sezioni si popolano con la prima sync o il primo inserimento"
        days == 0 ->
            "Schede locali: $plansLabel · nessun giorno di dati ancora presente"
        plans == 0 ->
            "Dati locali: $daysLabel · nessuna scheda ancora creata"
        else ->
            "Dati locali: $daysLabel · $plansLabel"
    }
    return AltroUiState(headerText, AltroCatalog)
}

/** Rotta per una voce del menu: null se la voce non è disponibile (nessuna navigazione). */
fun routeFor(entry: AltroEntry): String? = entry.route
