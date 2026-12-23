package it.evoluzione.evo4.ui.altro

/**
 * Logica pura della sezione «Altro» (SPEC-HOME §2.8): contiene Evoluzione
 * (fonti e dati), Storici, Impostazioni, Backup/Export, Aggiornamenti,
 * piu' Account (area checklist Account/Auth), Allegati (checklist
 * P0-27/P0-28), Notifiche (checklist P1-31/P1-32/P2-03), Sicurezza
 * (checklist P0-36/P1-06/P1-36), Cancellazione guidata (checklist
 * P1-08), Diagnostica (checklist P1-33/P1-34/P0-47) e Registro modifiche
 * (checklist P1-07), Misure personalizzate (checklist P1-09) e
 * Pianificazione settimanale (checklist P1-10) e Sostituzioni
 * esercizi e storico 1RM/volume (checklist P1-11) e Cardio con
 * FC/zona e kcal seduta separate (checklist P1-12) e OCR schede
 * allenamento con revisione obbligatoria (checklist P1-13) e OCR
 * etichette pasti/misure con revisione obbligatoria (checklist
 * P1-14) e Barcode da camera e lookup locale (checklist
 * P1-15) e Copia pasto/giornata e template pasti (checklist
 * P1-16) e Ricerca alimenti con recenti e preferiti (checklist
 * P1-17) e Dimagrimento con ritmo, delta medio, traguardo e
 * foto progressi private (checklist P1-18) e Grafici con giorni
 * vuoti, anomalie marcate e periodi estesi (checklist P1-19)
 * e Granularita' Health Connect con permessi propri per tipo
 * (checklist P1-20) e Storico e sync Health Connect con finestra
 * 7 giorni, sync idempotente e piano WorkManager dichiarato
 * (checklist P1-21) e Freschezza globale per fonte con ora
 * misura e giorno provvisorio (checklist P1-22) e Accessibilita'
 * con tema/icona, contrasto AA, font 130% e target 48 dp
 * (checklist P1-27) e Personalizzazione con haptics, densita',
 * tema/chiaro-scuro e riordino Home (checklist P1-29) e
 * Carico percepito con skeleton, animazioni brevi e layout
 * stabile (checklist P1-30) e Formule e coefficienti modificabili
 * con anteprima effetto delta (checklist P1-44) e Stato sync
 * unico con ultimo successo e diagnostica di errore (checklist
 * P1-45) e Guida diario da chat e inserimento accessibile
 * (checklist P1-46) e Porte di accettazione finale con esiti
 * dichiarati in sequenza (checklist P1-49) e Widget Android e
 * scorciatoie con contenuti solo dichiarati (checklist P2-02) e
 * Tracciabilita' prove checklist con soli riferimenti dichiarati
 * (parte trattabile di INC-12),
 * aggiunte dopo le 5 SPEC.
 * Tutte e 37 le voci hanno una schermata reale (route non nulla).
 * Il riepilogo in testata usa solo fatti locali (giorni con dati, schede).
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

val AltroCatalog: List<AltroEntry> = listOf(
    AltroEntry("Evoluzione", "Fonti collegate, stato sync e laboratorio dati", "evoluzione"),
    AltroEntry("Storici", "Storico misure, pasti e allenamenti", "storici"),
    AltroEntry("Impostazioni", "Obiettivi, calcoli e preferenze dell'app", "impostazioni"),
    AltroEntry("Backup / Export", "Backup completo ed export/import dei dati", "backup"),
    AltroEntry("Aggiornamenti", "Versione installata e stato del canale di aggiornamento", "aggiornamenti"),
    AltroEntry("Account", "Accesso, sessione persistente e sicurezza dell'account", "account"),
    AltroEntry("Allegati", "Foto e documenti collegati ai record, coda su questo dispositivo", "allegati"),
    AltroEntry("Notifiche", "Categorie opt-in, orari silenziosi, anteprima e centro notifiche", "notifiche"),
    AltroEntry("Sicurezza", "Blocco app con PIN o biometria, distinto dal logout", "sicurezza"),
    AltroEntry("Cancellazione guidata", "Anteprima dei dati locali, conferma scritta e annullamento entro 30 giorni", "cancellazione"),
    AltroEntry("Diagnostica", "Anteprima tecnica senza dati di salute, copia controllata e segnalazioni opt-in", "diagnostica"),
    AltroEntry("Registro modifiche", "Traccia locale delle modifiche, correzioni collegate e anomalie segnalate", "registro"),
    AltroEntry("Misure personalizzate", "Misure tue con nome, codice, categoria, unita' e tipo; disattivazione senza cancellazione", "misurepers"),
    AltroEntry("Pianificazione settimanale", "Ciclo con settimana di scarico, carichi e progressione solo da esiti dichiarati", "pianificazione"),
    AltroEntry("Sostituzioni e storico", "Sostituti solo dallo stesso gruppo muscolare e storico con 1RM stimata dichiarata", "sostituzioni"),
    AltroEntry("Cardio", "Sedute con FC e zona solo da FCmax dichiarata, kcal e passi di seduta separati dai quotidiani", "cardio"),
    AltroEntry("OCR schede", "Righe lette da una scheda interpretate solo per cio' che e' scritto, importazione solo dopo revisione", "ocr"),
    AltroEntry("OCR etichette", "Valori per 100 g letti da un'etichetta interpretati solo per cio' che e' scritto, importazione solo dopo revisione", "ocrlabel"),
    AltroEntry("Barcode", "Codice validato GTIN e cercato solo nel catalogo locale, associazione solo con valori dichiarati dall'etichetta", "barcode"),
    AltroEntry("Copia pasti e template", "Copia esatta di un pasto con gli stessi valori e template salvati da pasti reali, senza valori inventati", "copiapasti"),
    AltroEntry("Ricerca alimenti", "Ricerca solo nel catalogo locale con recenti e preferiti salvati, nessuna ricerca in rete e nessun alimento inventato", "foodsearch"),
    AltroEntry("Dimagrimento", "Ritmo e traguardo solo dai pesi dichiarati, nessun obiettivo di default e foto progressi sempre private su questo dispositivo", "dimagrimento"),
    AltroEntry("Grafici", "Giorni vuoti dichiarati e mai riempiti, anomalie marcate con recinti IQR e mai rimosse, periodi estesi solo 7/30/90/365 giorni", "grafici"),
    AltroEntry("Granularita' Health Connect", "Sonno, FC, HRV, SpO2, peso, kcal ed esercizio ognuno con i propri permessi dichiarati, concessione mai estesa ad altri tipi e nessun dato inventato", "hcgranularita"),
    AltroEntry("Storico e sync Health Connect", "Storico su finestra di 7 giorni dichiarata con giorni senza dati mai riempiti, sync idempotente del lotto dichiarato senza duplicati e piano WorkManager dichiarato mai presunto attivo", "hcsync"),
    AltroEntry("Freschezza globale", "Una riga per ogni fonte dichiarata con ora di misura ed eta' dichiarate, fonte senza dati mai nascosta e giorno in corso dichiarato provvisorio mai definitivo", "freschezza"),
    AltroEntry("Accessibilita'", "Tema/icona solo dichiarati, contrasto AA WCAG dai soli colori dichiarati, font 130% solo da scala dichiarata e target >= 48 dp su entrambi i lati, lettura sistema dichiarata non collegata", "accessibilita"),
    AltroEntry("Personalizzazione", "Tema, densita' e haptics solo dichiarati con applicazioni reali dichiarate non collegate, riordino Home efficace solo come permutazione esatta delle 6 sezioni SPEC-HOME", "personalizzazione"),
    AltroEntry("Carico percepito", "Skeleton stabile solo se uguale alle dimensioni finali dichiarate, animazioni brevi solo entro 300 ms dichiarati e mai accorciate, caricamento mai presunto e rendering reale dichiarato non collegato", "carico"),
    AltroEntry("Formule", "Coefficienti base e modificati solo dichiarati entro gli intervalli della struttura, anteprima effetto delta solo con tutti i coefficienti e i dati del giorno dichiarati e applicazione reale dichiarata non collegata", "formule"),
    AltroEntry("Stato sync unico", "Ultimo successo unico e diagnostica solo dagli eventi dichiarati per le 5 fonti sync, successi mai presunti da tentativi o errori e motore di sync reale dichiarato non collegato", "statosync"),
    AltroEntry("Guida diario da chat", "Proposta da chat dichiarata passo per passo con bozza solo dopo conferma esplicita di revisione, valori assenti mai inventati, requisiti di accessibilita' dichiarati e inserimento reale nel Diario dichiarato non collegato", "guidachat"),
    AltroEntry("Prove screenshot", "Copertura screenshot JVM solo dai risultati dichiarati per 5 casi x 2 font x 2 temi, strumento ammesso solo Paparazzi o Roborazzi, combinazioni mancanti mai presunte superate e runner reale dichiarato non collegato", "screenshotqa"),
    AltroEntry("Flussi maestro", "Esiti dei passi solo dichiarati per i 5 flussi maestro login/home/storici/pasto/seduta da 4 passi ciascuno, passi mancanti mai presunti superati ed esecuzione reale dei flussi dichiarata non collegata", "flussimaestro"),
    AltroEntry("Porte di accettazione", "Esiti solo dichiarati per le 5 porte di accettazione finale in sequenza (CI/release, flussi maestro, prove screenshot, collaudo Android LAB, cambio telefono), porte mancanti mai presunte superate e accettazione reale dichiarata NON eseguita e mai presunta", "accettazione"),
    AltroEntry("Widget e scorciatoie", "Contenuti widget solo dai dati dichiarati (delta con segno unico, passi con fonte e ora e split solo se dichiarato, prossima azione) e 4 scorciatoie su rotte reali solo se dichiarate presenti, provider widget Android reale collegato dal passo 343 (EvoWidgetProvider sui contenuti dichiarati)", "widget"),
    AltroEntry("Tracciabilita' prove", "Riferimenti-prova solo dichiarati per le 6 voci INC da collaudare (build/dispositivo/artefatto/dati reali), voci senza prova mai presunte collaudate, riferimenti fuori elenco/sconosciuti/duplicati rifiutati e backup delle prove dichiarato NON eseguito e mai presunto", "prove"),
    AltroEntry("Piano di collaudo", "Piano fisso dichiarato per le 6 voci INC da collaudare su dispositivo con prerequisiti, passi e criteri, prontezza solo dai prerequisiti dichiarati e mai un collaudo (voci collaudate sempre 0), nessuna voce eseguibile nei run automatici", "pianocollaudo"),
)

data class AltroUiState(
    val headerText: String,
    val entries: List<AltroEntry>,
)

/**
 * @param localDays giorni con dati presenti in locale (Room); 0 = archivio vuoto
 * @param planCount schede locali presenti; valori negativi trattati come 0
 */
fun buildAltroState(localDays: Int, planCount: Int): AltroUiState {
    val days = localDays.coerceAtLeast(0)
    val plans = planCount.coerceAtLeast(0)
    val headerText = when {
        days == 0 && plans == 0 ->
            "Nessun dato locale su questo dispositivo: le sezioni si popolano con la prima sync o il primo inserimento"
        days == 0 ->
            "Schede locali: $plans · nessun giorno di dati ancora presente"
        plans == 0 ->
            "Dati locali: $days giorni · nessuna scheda ancora creata"
        else ->
            "Dati locali: $days giorni · $plans schede"
    }
    return AltroUiState(headerText, AltroCatalog)
}

/** Rotta per una voce del menu: null se la voce non è disponibile (nessuna navigazione). */
fun routeFor(entry: AltroEntry): String? = entry.route
