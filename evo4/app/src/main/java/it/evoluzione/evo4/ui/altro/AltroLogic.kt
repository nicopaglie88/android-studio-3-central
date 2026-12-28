package it.evoluzione.evo4.ui.altro

/**
 * Logica pura della sezione «Altro» (SPEC-HOME §2.8 + voci checklist
 * aggiunte nel tempo: Account, Allegati, Notifiche, Sicurezza,
 * Cancellazione, Diagnostica, Registro, Misure personalizzate,
 * Pianificazione, Sostituzioni, Cardio, OCR schede/etichette, Barcode,
 * Copia pasti, Ricerca alimenti, Dimagrimento, Grafici, Health Connect,
 * Freschezza, Accessibilita', Personalizzazione, Carico, Formule,
 * Stato sync, Guida diario, Prove, Flussi, Accettazione, Widget,
 * Tracciabilita', Piano di collaudo). Tutte le voci hanno una schermata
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

/** Voci in primo piano nel menu' Altro (uso vero, ordine di Nicola). */
val ALTRO_PRIMARY_LABELS: List<String> = listOf("Evoluzione", "Storici", "Impostazioni", "Account")

/** Etichetta dell'unica voce contenitore (area tecnica) con tutte le altre sezioni. */
const val ALTRO_GROUP_LABEL = "Strumenti e diagnostica"

/** Lotto 783 (E55, quadro C.6): padding verticale compatto delle righe-indice del menu Altro.
 *  Lotto 809 (E68, V4-10): 10 -> 6 — le schede misurate dalla chat 4
 *  sulla 1017 erano ~215-240 px (~62-68 dp); a 6 dp la scheda scende
 *  a ~54 dp senza toccare testi, voci ne' rotte. */
const val ALTRO_ENTRY_V_PADDING_DP: Int = 6
const val ALTRO_GROUP_V_PADDING_DP: Int = 6

val AltroCatalog: List<AltroEntry> = listOf(
    AltroEntry("Evoluzione", "Fonti collegate, sincronizzazione e dati", "evoluzione"),
    AltroEntry("Storici", "Misure, pasti e allenamenti passati", "storici"),
    AltroEntry("Impostazioni", "Obiettivi, calcoli e preferenze", "impostazioni"),
    AltroEntry("Backup / Export", "Copia di sicurezza ed esportazione dei dati", "backup"),
    AltroEntry("Aggiornamenti", "Versione installata e aggiornamenti", "aggiornamenti"),
    AltroEntry("Account", "Accesso e sessione sul dispositivo", "account"),
    AltroEntry("Allegati", "Foto e documenti collegati ai tuoi dati", "allegati"),
    AltroEntry("Notifiche", "Avvisi, orari silenziosi e anteprime", "notifiche"),
    AltroEntry("Sicurezza", "Blocco dell'app con PIN o impronta", "sicurezza"),
    AltroEntry("Cancellazione guidata", "Cancella i dati locali con conferma", "cancellazione"),
    AltroEntry("Diagnostica", "Informazioni tecniche e ultimo errore", "diagnostica"),
    AltroEntry("Registro modifiche", "Modifiche e correzioni registrate", "registro"),
    AltroEntry("Misure personalizzate", "Misure create da te", "misurepers"),
    AltroEntry("Pianificazione settimanale", "Settimane di allenamento e scarico", "pianificazione"),
    AltroEntry("Sostituzioni e storico", "Esercizi alternativi e storico dei carichi", "sostituzioni"),
    AltroEntry("Cardio", "Sedute cardio con battito e calorie", "cardio"),
    AltroEntry("OCR schede", "Leggi una scheda da foto e rivedila", "ocr"),
    AltroEntry("OCR etichette", "Leggi un'etichetta da foto e rivedila", "ocrlabel"),
    AltroEntry("Barcode", "Cerca un prodotto dal codice a barre", "barcode"),
    AltroEntry("Copia pasti e template", "Copia pasti e salva modelli", "copiapasti"),
    AltroEntry("Ricerca alimenti", "Cerca nel catalogo, recenti e preferiti", "foodsearch"),
    AltroEntry("Dimagrimento", "Andamento del peso e traguardo", "dimagrimento"),
    AltroEntry("Grafici", "Andamenti nel tempo", "grafici"),
    AltroEntry("Granularita' Health Connect", "Permessi per ogni tipo di dato", "hcgranularita"),
    AltroEntry("Storico e sync Health Connect", "Dati Health Connect degli ultimi 7 giorni", "hcsync"),
    AltroEntry("Freschezza globale", "Quanto sono recenti i dati di ogni fonte", "freschezza"),
    AltroEntry("Accessibilita'", "Testi grandi, contrasto e tocchi ampi", "accessibilita"),
    AltroEntry("Personalizzazione", "Tema, densita' e ordine della Home", "personalizzazione"),
    AltroEntry("Carico percepito", "Come l'app mostra i caricamenti", "carico"),
    AltroEntry("Formule", "Coefficienti dei calcoli", "formule"),
    AltroEntry("Stato sync unico", "Ultima sincronizzazione riuscita e errori", "statosync"),
    AltroEntry("Guida diario da chat", "Inserisci pasti dalla chat, passo per passo", "guidachat"),
    AltroEntry("Prove screenshot", "Prove visive delle schermate", "screenshotqa"),
    AltroEntry("Flussi maestro", "Percorsi principali dell'app", "flussimaestro"),
    AltroEntry("Porte di accettazione", "Controlli finali prima della consegna", "accettazione"),
    AltroEntry("Widget e scorciatoie", "Widget sulla schermata del telefono e scorciatoie", "widget"),
    AltroEntry("Tracciabilita' prove", "Dove sono registrate le prove dei collaudi", "prove"),
    AltroEntry("Piano di collaudo", "Passi per provare l'app sul telefono", "pianocollaudo"),
    AltroEntry("Checklist verifica remota", "Novita' da guardare a vista sul telefono, una per una", "checklistremota"),
)

data class AltroUiState(
    val headerText: String,
    /** Catalogo completo, ordine storico (compatibilita' e test). */
    val entries: List<AltroEntry>,
    /** Voci in primo piano (passo 407): Evoluzione, Storici, Impostazioni, Account. */
    val primaryEntries: List<AltroEntry> = entries.filter { it.label in ALTRO_PRIMARY_LABELS },
    /** Tutte le altre voci, sotto l'unica voce contenitore [ALTRO_GROUP_LABEL]. */
    val groupedEntries: List<AltroEntry> = entries.filter { it.label !in ALTRO_PRIMARY_LABELS },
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
