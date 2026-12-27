package it.evoluzione.evo4.ui.prove

/**
 * Logica pura del PIANO DI COLLAUDI AUTOMATICI SU EMULATORE IN CI
 * (passo 349, fronte 6 approvato da Nicola il 2026-12-23).
 * - PREPARAZIONE soltanto: questo piano dichiara scenari, passi,
 *   asserzioni e artefatti attesi dei test strumentati su emulatore;
 *   NON esegue nulla e NON attiva nessun workflow (l'attivazione del
 *   workflow CI la fa la chat principale via web, perche' i file
 *   .github/workflows non sono scrivibili via git);
 * - scenari ancorati alle prove che servono davvero: installazione
 *   sopra la versione precedente (stessa firma fissa), avvio,
 *   schermate chiave raggiungibili, provider widget registrato;
 * - lo stato di preparazione e' onesto: "attivazione_workflow" non
 *   puo' mai risultare dichiarato da questa preparazione.
 */

data class EmulatorScenario(
    val id: String,
    val title: String,
    val steps: List<String>,
    val assertions: List<String>,
    val artifactIds: List<String>,
)

val EmulatorTestPlan: List<EmulatorScenario> = listOf(
    EmulatorScenario(
        id = "install_over",
        title = "Installazione sopra la versione precedente",
        steps = listOf(
            "Installare sull'emulatore l'APK della release precedente",
            "Eseguire EmulatorMarkerWriteTest: scrive il marcatore di sessione",
            "Installare sopra l'APK della build corrente (adb install -r, senza disinstallare)",
            "Eseguire EmulatorMarkerVerifyTest: il marcatore deve esserci ancora",
        ),
        assertions = listOf(
            "Installazione sopra riuscita (firma identica)",
            "Marcatore di sessione ancora presente dopo l'aggiornamento",
            "Nessun crash all'avvio dopo l'aggiornamento",
        ),
        artifactIds = listOf("logcat", "screenshot_post_update"),
    ),
    EmulatorScenario(
        id = "avvio",
        title = "Avvio e schermata Oggi",
        steps = listOf(
            "Avviare MainActivity sull'emulatore",
            "Attendere la fine del caricamento dati locali",
        ),
        assertions = listOf(
            "Attivita' principale in primo piano",
            "Pacchetto it.evoluzione.evo4",
            "Nessun crash ne' ANR all'avvio",
        ),
        artifactIds = listOf("logcat", "screenshot_oggi"),
    ),
    EmulatorScenario(
        id = "schermate_chiave",
        title = "Schermate chiave raggiungibili",
        steps = listOf(
            "Dalla barra principale aprire Allenamento",
            "Tornare e aprire Diario",
            "Tornare e aprire Altro",
            "Da Altro aprire Evoluzione",
            "In Evoluzione, se lo storico fallimenti grezzi dichiara un ripristino (passo 399), forzare la chiusura del processo, riaprire l'app e tornare in Evoluzione",
        ),
        assertions = listOf(
            "Ogni schermata chiave si apre senza crash",
            "Il ritorno alla schermata Oggi funziona",
            "Dopo il riavvio del processo lo storico fallimenti grezzi persiste con la provenienza «ripristinato da sessioni precedenti» dichiarata (passo 399); storico vuoto o mai persistito = nessuna provenienza dichiarata, mai conteggi inventati",
            "Con lo storico ripristinato, i testi di conteggio e diagnosi dichiarano l'ambito «storico persistito (sessione corrente e sessioni precedenti)», mai «in questa sessione» da solo (passo 402); uno storico nato nella sessione corrente dichiara invece «in questa sessione»",
            "La provenienza «ripristinato da sessioni precedenti» compare SOLO con uno storico davvero ripristinato dalla persistenza: uno storico nato nella sessione corrente, anche con fallimenti, non mostra mai una provenienza da ripristino (passo 403)",
            "L'eta' dell'ultimo fallimento grezzi si dichiara SOLO con un istante reale registrato (passo 404): storico persistito prima del passo 404 o senza istante = nessuna eta' dichiarata, mai inventata; con istante, la fascia dichiarata (meno di un'ora / N ore / N giorni fa) corrisponde all'istante reale",
            "Le fasce di eta' dell'ultimo fallimento usano il singolare corretto (passo 405): 60-119 minuti = «1 ora fa» e 24-47 ore = «1 giorno fa», mai «1 ore fa» o «1 giorni fa»",
            "Nella vista Rilevamenti ogni sessione (automatica e manuale) mostra l'analisi sforzo (passo 408): il respiro medio compare SOLO con campioni reali nella finestra (>= 3 campioni su >= 60 s), altrimenti «respiro n.d.» dichiarato, mai stimato; la FC a riposo di base compare solo se dichiarata",
            "La freschezza dei dati live si dichiara a colori con le soglie della sonda (passo 408): verde <= 10 s, giallo <= 30 s, rosso oltre 30 s; eta' non nota = «freschezza n.d.», mai un colore inventato",
            "Il respiro dei tick di monitoraggio persiste e sopravvive al riavvio del processo (passo 409): dopo il riavvio i tick riletti conservano il respiro reale e l'analisi sforzo lo usa; i tick salvati prima del passo 409 (righe a 4 campi) si rileggono con respiro n.d. dichiarato, mai inventato; una riga col respiro illeggibile e' scartata e conteggiata, mai corretta in silenzio",
            "Alla chiusura di una sessione manuale (passo 409) l'analisi sforzo usa i campioni respiro dei tick nella finestra manuale: respiro medio solo con campioni reali sufficienti, altrimenti «respiro n.d.» anche per la sessione manuale",
            "Il respiro nei tick arriva dal poll Health Connect del servizio di monitoraggio (passo 410): il permesso READ_RESPIRATORY_RATE e' tra quelli richiesti (11 in totale); senza permesso o senza campioni, i tick portano respiro n.d.; un campione piu' vecchio di 5 minuti o fuori banda 4-60 atti/min non entra mai nei tick come valore attuale",
            "L'analisi sforzo dichiara la base FC a riposo solo se reale (passo 411): calcolata dai valori giornalieri resting_hr_bpm dei 28 giorni prima del giorno della sessione, con almeno 7 giorni plausibili (30-120 bpm) e il giorno stesso escluso; con meno giorni o senza dati, le sessioni automatiche e manuali mostrano lo sforzo senza base, mai una base stimata o del giorno stesso",
            "La sessione di accesso si rinnova da sola (passo 412): con una sessione salvata scaduta ma col refresh token, all'avvio o aprendo Account l'app la rinnova e la persiste senza nuovo login; se il server rifiuta il rinnovo, Account lo dichiara e chiede un nuovo accesso; un errore di rete non cancella la sessione e il fallimento e' dichiarato, mai un rinnovo presunto",
            "Il rinnovo su rifiuto autenticato segue la regola del passo 413: un 401 da una lettura autenticata fa tentare il rinnovo col refresh token salvato, un solo tentativo per giro e mai un secondo rinnovo dopo un nuovo 401; un 403 (policy/RLS) non fa tentare nessun rinnovo; senza refresh token salvato nessun rinnovo e' tentato ne' presunto",
            "Il giro grezzi applica il rinnovo nel punto del rifiuto (passo 414): un 401 durante la lettura grezzi in Evoluzione rinnova la sessione e ripete il giro una sola volta col token nuovo, mai un secondo rinnovo dentro lo stesso giro; un 403 nel giro grezzi non rinnova; se il rinnovo fallisce, il giro grezzi dichiara il fallimento originale, mai un rinnovo presunto",
            "La lettura grezzi ritenta la pagina fallita (passo 415): un esito transitorio (rete senza risposta o 5xx) viene ritentato sulla stessa pagina fino a 3 tentativi con attese crescenti, senza rileggere le pagine gia' arrivate; un 403 o un 404 non viene mai ritentato; esauriti i tentativi, il giro dichiara il fallimento alla pagina raggiunta, mai un successo presunto",
            "Lo stato della fonte Google Health in Evoluzione riflette i fatti verificati (passo 415): fetcher server attivo e consenso OAuth concesso (verificati il 2026-12-22), mai un intervento gia' avvenuto dichiarato come mancante; l'azione di import diretto dichiara che i dati arrivano dall'archivio sul server, senza spacciare un import avvenuto",
            "Un giro grezzi interrotto dopo pagine valide conserva il progresso (passo 416): le pagine lette sono persistite e la schermata dichiara «PARZIALE» con pagine conservate e pagina del fallimento, mai un giro completo; un fallimento alla prima pagina non persiste nulla e dichiara il fallimento come prima; il giro successivo completa senza duplicati (persistenza idempotente)",
            "Il giro grezzi successivo a un parziale RIPRENDE dalla pagina del fallimento (passo 417): le pagine gia' lette e conservate non vengono rilette e il riepilogo dichiara la ripresa con la pagina di partenza; da un esito non parziale o da un fallimento alla prima pagina nessuna ripresa e' tentata ne' presunta e il giro riparte da zero; un nuovo fallimento nella ripresa dichiara le pagine assolute (conservate + nuove), mai un completamento presunto",
            "La ripresa grezzi e' cablata in Evoluzione (passo 418): il ViewModel conserva l'ultimo parziale nel custode di ripresa, separato per giro breve e storico, e il giro successivo sulla STESSA finestra parte dalla pagina del fallimento tramite il lettore con ripresa; su una finestra diversa, dopo un giro completo o dopo un fallimento alla prima pagina il custode e' vuoto e il giro riparte da zero, mai una ripresa su dati di un'altra finestra",
            "La ripresa grezzi sopravvive al riavvio dell'app (passo 419): dopo un giro parziale, forzando la chiusura del processo e riaprendo l'app, il giro successivo sulla stessa finestra riprende dalla pagina del fallimento grazie al record persistito, senza rileggere le pagine conservate; un giro completo o un fallimento alla prima pagina cancellano il record (nessuna ripresa stantia al riavvio successivo) e un record persistito guasto o di un'altra finestra non riprende nulla, mai una ripresa presunta",
            "Il record di ripresa grezzi ha un'eta' dichiarata e una scadenza onesta (passo 420): il record salvato dopo il passo 420 porta l'istante di salvataggio e la sua eta' si dichiara solo da quell'istante reale (record pre-420 = eta' non nota, mai inventata); un record vecchio oltre 7 giorni e' STANTIO dichiarato: non viene ripreso ne' al ripristino ne' come candidato, il custode si svuota e il giro riparte da zero, mai una ripresa vecchia spacciata per fresca",
            "La decisione di ripresa grezzi e' DICHIARATA in Evoluzione (passo 421): a ogni giro la schermata mostra l'avviso di ripresa — parziale usato con pagine conservate, pagina di ripresa ed eta' del record (o «eta' non nota» per i record in sessione o pre-420); un parziale scartato per stantio o perche' di un'altra finestra e' dichiarato in schermata, mai una ripresa saltata in silenzio ne' un avviso senza un parziale reale conservato",
            "L'esito della ripresa grezzi PERSISTE tra i riavvii (passo 423): l'esito dichiarato (COMPLETATA, PARZIALE o FALLITA) e' salvato per slot e torna visibile al riavvio; un giro senza ripresa cancella il record, mai un esito stantio mostrato; un record guasto o incoerente non mostra nessun esito, mai uno inventato",
            "L'ESITO della ripresa grezzi e' DICHIARATO in Evoluzione (passo 422): dopo un giro ripreso la schermata dichiara l'esito reale — COMPLETATA con pagine totali, di nuovo PARZIALE alla nuova pagina assoluta del fallimento, o FALLITA senza progresso nuovo con le pagine gia' conservate intatte; senza una ripresa tentata nessun esito di ripresa compare, mai un completamento dedotto dal solo avviso pre-giro",
            "L'esito della ripresa grezzi ha una SCADENZA onesta (passo 425): il record dell'esito porta l'istante di salvataggio (record pre-425 = istante ignoto, mai STANTIO inventato); un esito salvato oltre 7 giorni fa e' STANTIO dichiarato all'apertura e non viene mostrato come attuale ne' ripristinato dentro un giro; uno slot fresco vince su uno stantio; la sessione corrente vince sempre sul persistito",
            "L'esito della ripresa grezzi e' VISIBILE ALL'APERTURA di Evoluzione (passo 424): dopo un riavvio dell'app, aprendo Evoluzione SENZA lanciare nessun giro, l'ultimo esito persistito (passo 423) compare gia' nella schermata; con esiti su entrambi gli slot vince quello dello slot storico; se nella sessione corrente un giro ha gia' fissato o cancellato l'esito, il record persistito non lo resuscita mai; record guasti su entrambi gli slot = nessun esito mostrato, mai uno inventato",
            "L'esito della ripresa grezzi mostrato porta l'ETA' dichiarata (passo 426): con istante di salvataggio noto e fresco, l'esito compare con «esito salvato N ore/giorni fa» (singolari corretti), sia all'apertura sia al ripristino dentro un giro; istante ignoto (record pre-425) o orologio incoerente = nessuna eta', mai inventata; un esito STANTIO incontrato dentro un giro e' dichiarato in schermata, mai scartato in silenzio; l'esito della sessione corrente non porta mai un'eta'",
            "La cronologia dei fallimenti grezzi ha una SCADENZA onesta (passo 427): se l'ultimo fallimento salvato ha oltre 7 giorni, la schermata dichiara la cronologia STANTIA — i conteggi restano un fatto storico ma NON descrivono un blocco in corso e la diagnosi di ricorrenza non parla di «blocco ricorrente» attuale; istante ignoto (storici pre-404) o orologio incoerente = mai stantio inventato; una cronologia fresca mostra la diagnosi di ricorrenza ordinaria",
            "Una cronologia STANTIA ma RISOLTA si dichiara come tale (passo 428): se l'ultimo fallimento ha oltre 7 giorni e dopo di esso un giro grezzi e' riuscito (0 fallimenti consecutivi), la schermata dichiara «STANTIA e RISOLTA» — fallimenti alle spalle e stanti, nessun blocco in corso; il testo STANTIA semplice resta solo per una sequenza ancora aperta (consecutivi > 0); una cronologia fresca con 0 consecutivi mostra la diagnosi ordinaria «fallimenti alle spalle»",
            "Anche il TESTO DEI CONTEGGI dei fallimenti grezzi porta la scadenza (passo 429): con ultimo fallimento oltre 7 giorni i conteggi si dichiarano «STANTI» (sequenza aperta) o «STANTI e RISOLTI» (0 consecutivi) dentro lo stesso testo conteggi, mai conteggi vecchi presentati come attuali; cronologia fresca o istante ignoto = testo conteggi ordinario, mai uno stantio inventato",
            "Anche il testo dell'ETA' dell'ultimo fallimento grezzi porta la scadenza (passo 430): con ultimo fallimento oltre 7 giorni l'eta' si dichiara «STANTIA» (sequenza aperta) o «STANTIA e RISOLTA» (0 consecutivi) dentro lo stesso testo eta', mai un fallimento vecchio leggibile come recente; cronologia fresca, istante ignoto o orologio incoerente = testo eta' ordinario o assente, mai uno stantio inventato",
            "Anche il testo di PROVENIENZA da ripristino dello storico fallimenti grezzi porta la scadenza (passo 431): con ultimo fallimento oltre 7 giorni la provenienza si dichiara «STANTIA» (sequenza aperta) o «STANTIA e RISOLTA» (0 consecutivi) dentro lo stesso testo di provenienza, mai un ripristino vecchio leggibile come recente; cronologia fresca, istante ignoto, orologio incoerente o storico non ripristinato = testo di provenienza ordinario o assente, mai uno stantio inventato",
            "L'AVVISO di ripresa grezzi persistito e' visibile gia' ALL'APERTURA di Evoluzione (passo 432): dopo un riavvio dell'app, senza lanciare nessun giro, la schermata dichiara il parziale in attesa di ripresa (pagine conservate, pagina di ripresa ed eta' del record) o il suo scarto dichiarato (altra finestra o record STANTIO); con avvisi su entrambi gli slot vince lo STORICO; un giro gia' partito in sessione vale piu' del persistito, che non resuscita mai un avviso superato; nessun record valido = nessun avviso, mai uno inventato",
            "L'avviso dello SLOT BREVE non sparisce quando vince lo storico (passo 433): con avvisi di ripresa su entrambi gli slot all'APERTURA, la schermata dichiara ANCHE l'avviso secondario etichettato «Avviso slot breve» (ripresa azionabile o scarto dichiarato dello slot breve); con un solo slot che porta un avviso, o con la sessione gia' toccata da un giro, nessun avviso secondario compare, mai un duplicato o un avviso inventato",
            "L'ESITO dello SLOT BREVE non sparisce quando vince lo storico (passo 434): con esiti di ripresa su entrambi gli slot all'APERTURA, la schermata dichiara ANCHE l'esito secondario etichettato «Esito slot breve» con la sua eta' se nota; un esito breve STANTIO (oltre 7 giorni) e' dichiarato stantio per lo slot breve, mai mostrato come attuale; con un solo slot che porta un esito, o con la sessione gia' toccata da un giro, nessun esito secondario compare, mai un duplicato o un esito inventato",
            "Lo STANTIO dello SLOT STORICO e' dichiarato quando vince il breve fresco (passo 435): con esito breve fresco ed esito storico STANTIO (oltre 7 giorni) all'APERTURA, la schermata dichiara la nota «Esito slot storico: STANTIO dichiarato» e mostra solo l'esito breve, mai l'esito storico vecchio come attuale; con entrambi gli slot stanti o con il solo storico stantio lo stantio e' gia' dichiarato dal testo primario, e con storico fresco, istante ignoto o sessione gia' toccata da un giro nessuna nota compare, mai uno stantio inventato",
            "Il RIPRISTINO DENTRO IL GIRO segue le stesse regole dell'apertura (passo 436): al primo giro, l'esito persistito ripristinato si sceglie su ENTRAMBI gli slot con precedenza allo storico tra freschi e fresco che vince sullo STANTIO anche se lo stantio e' dello slot del giro; un giro il cui slot non ha record mostra l'esito fresco dell'altro slot; entrambi stanti o un solo stantio senza freschi = STANTIO dichiarato; l'eta' si dichiara solo da istante noto, mai un esito inventato",
            "Anche DENTRO IL GIRO si dichiarano l'esito secondario e lo stantio dello storico (passo 437): se il primo contatto con i record persistiti avviene dentro un giro, l'esito dello SLOT BREVE non vincitore compare etichettato «Esito slot breve» con la sua eta' se nota (o STANTIO dichiarato se oltre 7 giorni), e con breve fresco e storico STANTIO compare la nota «Esito slot storico: STANTIO dichiarato»; con un solo slot, entrambi freschi vinti dal primario o entrambi stanti nessuna dichiarazione secondaria compare, mai un duplicato o uno stantio inventato",
            "Anche DENTRO IL GIRO gli AVVISI di ripresa seguono le regole dell'apertura (passo 438): se il custode dello slot del giro non dichiara nulla, l'avviso persistito dell'ALTRO slot (parziale in attesa di ripresa o scarto dichiarato per altra finestra o record STANTIO) compare come avviso primario, mai perso durante il giro; nei giri dello slot storico, con avvisi su entrambi gli slot, compare ANCHE l'avviso secondario etichettato «Avviso slot breve»; l'avviso di sessione del custode resta primario quando presente, e con nessun record valido nessun avviso compare, mai un avviso inventato o duplicato",
            "Nei giri dello slot breve, con avvisi su entrambi gli slot, compare ANCHE DENTRO IL GIRO l'avviso dello slot storico etichettato «Avviso slot storico» (passo 439): ripresa dichiarata con pagine, scarto per altra finestra dichiarato, record stantio = STANTIO dichiarato mai mostrato come attuale; con un solo slot con avviso o nessun record valido non compare nessun avviso storico, mai un avviso duplicato o inventato",
            "Nei giri dello slot breve, quando il custode breve non dichiara nulla e l'avviso primario DENTRO IL GIRO viene dal ripiego cross-slot che sceglie lo storico, compare ANCHE l'avviso secondario etichettato «Avviso slot breve» (passo 440): ripresa azionabile o scarto dichiarato dello slot breve, record stantio = STANTIO dichiarato; se il custode breve dichiara, il suo avviso e' gia' il primario e nessun secondario breve compare, mai un avviso duplicato o inventato",
            "Nei giri dello slot breve, l'avviso dello slot storico NON viene mai duplicato (passo 441): quando il custode breve non dichiara nulla e l'avviso primario DENTRO IL GIRO e' gia' quello storico dal ripiego cross-slot, nessun «Avviso slot storico» aggiuntivo compare nella stessa riga; l'avviso storico etichettato «Avviso slot storico» compare solo quando il primario del giro e' l'avviso del custode breve, mai un avviso duplicato o inventato",
            "Il RIPRISTINO DENTRO IL GIRO rispetta la GUARDIA DI SESSIONE (passo 442): se un giro ha gia' toccato la sessione — anche fissando un esito null — il primo giro dell'altro slot NON ripristina dai record persistiti ne' l'esito primario, ne' l'esito secondario, ne' la nota di stantio dello storico; il persistito non resuscita mai un esito superato dalla sessione corrente, come all'apertura; con la sessione non toccata valgono le regole dei passi 436/437, mai un esito inventato",
            "Anche gli AVVISI DENTRO IL GIRO rispettano la GUARDIA DI SESSIONE (passo 443): se un giro ha gia' toccato la sessione, un giro successivo NON ricalcola dai record persistiti ne' l'avviso primario dal ripiego cross-slot, ne' l'avviso secondario «Avviso slot breve», ne' l'avviso «Avviso slot storico»; il persistito non resuscita mai un avviso superato dalla sessione corrente, come all'apertura; con la sessione non toccata valgono le regole dei passi 438-441, dedup dello storico inclusa, mai un avviso inventato o duplicato",
            "Il FASCIO AVVISI DENTRO IL GIRO e' CONSAPEVOLE DELLO SLOT (passo 444): per il giro dello slot storico restituisce primario solo col custode storico vuoto e secondario breve etichettato, mai lo storico etichettato; per il giro dello slot breve restituisce primario solo col custode breve vuoto, secondario breve solo col custode vuoto (passo 440) e storico etichettato solo col primario del custode breve (passi 439/441); nessun valore restituito va ignorato dal chiamante, mai un avviso duplicato o inventato",
            "I COMPAGNI PERSISTITI DOPO IL GIRO seguono lo slot del giro (passo 445): a fine giro, i compagni ripristinati dai record persistiti che appartengono allo slot del giro (esito secondario breve e avviso secondario breve nei giri brevi; nota di stantio dello storico e avviso storico etichettato nei giri storici) NON restano in riga, perche' il giro li ha superati; i compagni dell'altro slot restano validi perche' il giro non li tocca; mai un compagno superato mostrato come attuale, mai un compagno inventato",
            "L'AVVISO PRIMARIO DOPO IL GIRO e' superato dall'esito del giro quando la ripresa e' stata tentata (passo 446): a fine giro, se il giro ha tentato la ripresa, l'avviso pre-giro «in attesa di ripresa alla pagina N» NON resta in riga accanto all'esito del giro (ripresa completata, di nuovo parziale o fallita), perche' la sua pagina e' quella vecchia; se nessuna ripresa e' stata tentata, l'avviso del custode (scarto o STANTIO dichiarati) resta; mai un avviso pre-giro mostrato come attuale dopo una ripresa tentata, mai un avviso inventato",
            "L'AVVISO PRIMARIO DOPO IL GIRO segue lo slot del giro (passo 447): a fine giro, la ripresa tentata azzera SOLO l'avviso primario dello slot del giro (custode che dichiara, superato dall'esito del giro); se il custode del giro non dichiara nulla e l'avviso primario viene dal RIPIEGO CROSS-SLOT (avviso persistito dell'altro slot), la ripresa tentata in questo giro NON lo azzera: l'avviso dell'altro slot resta in riga perche' il giro non lo ha toccato; mai un avviso cross-slot fatto sparire in silenzio, mai un avviso inventato",
            "I COMPAGNI AVVISI DOPO IL GIRO rispettano l'ORIGINE IN-GIRO (passo 448): a fine giro, un compagno assegnato DENTRO QUESTO GIRO dal fascio avvisi (avviso secondario breve del passo 440 nei giri brevi col custode vuoto) RESTA in riga perche' e' una dichiarazione di questo giro; solo i compagni PREESISTENTI dello slot del giro sono superati (passo 445), quelli dell'altro slot restano; mai un compagno assegnato in-giro fatto sparire in silenzio, mai un compagno inventato",
            "I COMPAGNI ESITO DOPO IL GIRO rispettano l'ORIGINE IN-GIRO (passo 449): a fine giro, un compagno assegnato DENTRO QUESTO GIRO dal ripristino in-giro (esito secondario breve e nota di stantio dello storico del passo 437) RESTA in riga perche' e' una dichiarazione di questo giro; solo i compagni PREESISTENTI dello slot del giro sono superati (passo 445), quelli dell'altro slot restano; mai un compagno assegnato in-giro fatto sparire in silenzio, mai un compagno inventato",
            "Il FASCIO AVVISI DENTRO IL GIRO distingue ENTRAMBI I CUSTODI (passo 450): la soppressione dell'avviso primario dal ripiego dipende dal custode DEL GIRO, mentre la dedup dell'avviso storico etichettato e l'avviso secondario breve dipendono dal custode BREVE interrogato sulla sua finestra anche nei giri dello slot storico; mai i due custodi confusi in un unico flag, mai un avviso duplicato o inventato",
            "Il FASCIO AVVISI DEL GIRO STORICO non chiede il FLAG DEL CUSTODE BREVE (passo 451): nei giri dello slot storico l'esito del fascio e' identico con flag breve vero o falso (secondario breve sempre con le regole del passo 433, storico etichettato mai, primario dal solo custode del giro), quindi il custode breve live — ripristinato solo se un giro breve e' gia' partito in questa sessione — NON viene interrogato per un valore che non decide nulla; mai un flag calcolato e ignorato, mai un avviso duplicato o inventato",
            "L'AVVISO PRIMARIO DENTRO IL GIRO non viene CANCELLATO IN SILENZIO (passo 452): se il custode del giro e' muto e il fascio avvisi non viene calcolato perche' i compagni sono gia' completi, il primario presente prima del giro RESTA in riga accanto ai suoi compagni; il primario cambia solo se il custode dichiara o se il fascio calcolato lo sostituisce (anche con un'assenza dichiarata sulle finestre del giro); mai compagni mostrati senza il loro primario, mai un avviso inventato",
            "I COMPAGNI ESITO DENTRO IL GIRO sono INDIPENDENTI DAL PRIMARIO (passo 453): il ripristino dentro il giro calcola l'esito secondario breve e la nota di stantio dello storico con la loro funzione anche quando l'esito primario e' GIA' PRESENTE, con guardie separate per ogni compagno come all'apertura; mai compagni tenuti in ostaggio dalla guardia sul primario, mai compagni inventati, e con sessione gia' toccata da un giro nessun compagno persistito resuscita",
            "I COMPAGNI AVVISO ALL'APERTURA sono INDIPENDENTI DAL PRIMARIO (passo 454): il ripristino avvisi all'apertura calcola l'avviso secondario dello slot breve con la sua funzione anche quando l'avviso primario e' GIA' PRESENTE, senza ritorno anticipato sul primario e con guardie separate per primario e compagno come nel ripristino esiti all'apertura; mai compagni tenuti in ostaggio dalla guardia sul primario, mai avvisi duplicati o inventati, e con sessione gia' toccata da un giro nessun avviso persistito resuscita",
            "I COMPAGNI ESITO ALL'APERTURA passano da UN'UNICA SCELTA PURA (passo 455): il ripristino esiti all'apertura calcola l'esito secondario breve e la nota di stantio dello storico con la funzione compagni unica outcomeCompanionsAtOpen, speculare a quella degli avvisi del passo 454, con guardie separate per ogni compagno e primario assegnato solo se assente; mai due chiamate slegate che possono divergere, mai compagni duplicati o inventati, e con sessione gia' toccata da un giro nessun compagno persistito resuscita",
            "IL FASCIO ESITO ALL'APERTURA passa da UN'UNICA SCELTA PURA CON UN UNICO ISTANTE (passo 456): il ripristino esiti all'apertura calcola primario, esito secondario breve e nota di stantio dello storico con la funzione fascio unica outcomeBundleAtOpen, che campiona un solo istante per tutte e tre le scelte; mai primario e compagni calcolati con due istanti diversi che sul confine di stantio (7 giorni) possono divergere, mai esiti duplicati o inventati, e con sessione gia' toccata da un giro nessun esito persistito resuscita",
            "IL FASCIO AVVISO ALL'APERTURA passa da UN'UNICA SCELTA PURA CON UN UNICO ISTANTE (passo 457): il ripristino avvisi all'apertura calcola primario e avviso secondario dello slot breve con la funzione fascio unica noticeBundleAtOpen, che campiona un solo istante per entrambe le scelte; mai primario e compagno calcolati con due istanti diversi che sul confine di stantio del record possono divergere, mai avvisi duplicati o inventati, e con sessione gia' toccata da un giro nessun avviso persistito resuscita",
            "IL FASCIO ESITO DENTRO IL GIRO passa da UN'UNICA SCELTA PURA CON UN UNICO ISTANTE (passo 458): il ripristino esiti dentro il giro calcola primario, esito secondario breve e nota di stantio dello storico con la funzione fascio unica outcomeRestoreBundleInRound, che campiona un solo istante per tutte e tre le scelte; mai primario e compagni calcolati con due istanti diversi che sul confine di stantio (7 giorni) possono divergere, mai esiti duplicati o inventati, e con sessione gia' toccata da un giro nessun esito persistito resuscita",
            "IL FASCIO AVVISI DENTRO IL GIRO passa da UN'UNICA SCELTA PURA CON UN UNICO ISTANTE (passo 459): il fascio avvisi dentro il giro calcola primario, avviso secondario breve e avviso storico etichettato con la funzione fascio unica noticeRestoreBundleInRound, che sceglie lo slot DENTRO la funzione pura e campiona un solo istante per tutte e tre le scelte; mai due chiamate separate scelte dal ViewModel con istanti campionati in rami diversi, mai avvisi duplicati o inventati, e con sessione gia' toccata da un giro nessun avviso persistito resuscita",
            "IL FASCIO TESTI FALLIMENTI passa da UN'UNICA SCELTA PURA CON UN UNICO ISTANTE (passo 460): la riga grezzi calcola conteggi, diagnosi di ricorrenza, eta' dell'ultimo fallimento e testo di provenienza con la funzione fascio unica failureTextsFresh, che campiona un solo istante per tutte e quattro le scelte; mai quattro chiamate con istanti diversi che sul confine di stantio (7 giorni) possono divergere nella stessa riga, mai testi duplicati o inventati, e il testo di provenienza entra nel fascio solo per uno storico ripristinato",
            "AVVISO E CANDIDATO DI RIPRESA passano da UN'UNICA SCELTA CON UN UNICO ISTANTE (passo 461): il giro grezzi calcola avviso di ripresa e candidato di ripresa dello stesso parziale conservato con la funzione fascio unica noticeAndCandidateFor, che campiona un solo istante per entrambe le decisioni e calcola l'avviso prima del candidato; mai avviso e candidato con due istanti diversi che sul confine di stantio (7 giorni) possono divergere (avviso riprendibile con candidato scartato, o avviso di scarto con candidato valido), mai valori duplicati o inventati",
            "TUTTE LE DECISIONI DI RIPRESA DEL GIRO condividono UN UNICO ISTANTE DEL GIRO (passo 462): il giro grezzi campiona un solo istante (roundNowEpochMillis) e lo passa sia al fascio custode noticeAndCandidateFor (passo 461) sia al fascio avvisi dentro il giro noticeRestoreBundleInRound (passo 459); mai due istanti campionati in punti diversi dello stesso giro che sul confine di stantio (7 giorni) possono divergere sullo stesso parziale nella stessa riga (candidato valido con avvisi dichiarati stantii, o candidato scartato con avvisi freschi), mai valori duplicati o inventati",
            "IL RIPRISTINO DENTRO IL GIRO usa LO STESSO ISTANTE UNICO DEL GIRO (passo 463): il giro grezzi campiona roundNowEpochMillis in testa, prima di ensureRawResumeRestored, e lo passa al ripristino in-giro, che lo usa sia per il fascio esiti outcomeRestoreBundleInRound (passo 458) sia per restoreFrom del custode; mai istanti propri campionati dal ripristino prima dell'istante del giro che sul confine di stantio (7 giorni) possono divergere dalle altre decisioni di ripresa dello stesso giro (custode ripristinato fresco con esito dichiarato stantio, o custode rifiutato con esito mostrato fresco), mai valori duplicati o inventati",
            "I RIPRISTINI ALL'APERTURA usano LO STESSO ISTANTE UNICO DELL'APERTURA (passo 464): refresh campiona openNowEpochMillis una sola volta e lo passa sia a ensureRawResumeOutcomeRestoredAtOpen per il fascio esiti outcomeBundleAtOpen (passo 456) sia a ensureRawResumeNoticeRestoredAtOpen per il fascio avvisi noticeBundleAtOpen (passo 457); mai istanti propri campionati separatamente dai due ripristini che sul confine di stantio (7 giorni) possono divergere nella stessa schermata (esito mostrato fresco con avviso dichiarato stantio, o esito dichiarato STANTIO con avviso mostrato fresco), mai valori duplicati o inventati",
            "ANCHE IL FASCIO TESTI FALLIMENTI ALL'APERTURA usa LO STESSO ISTANTE UNICO DELL'APERTURA (passo 465): refresh passa openNowEpochMillis anche a failureTextsFresh (passo 460) nella composizione di ghRawText, lo stesso istante unico passato a ensureRawResumeOutcomeRestoredAtOpen e a ensureRawResumeNoticeRestoredAtOpen; mai una terza campionatura propria del fascio fallimenti che sul confine di stantio (7 giorni) puo' divergere nella stessa riga (esito e avviso di ripresa dichiarati stantii con testi fallimenti mostrati freschi, o viceversa), mai valori duplicati o inventati",
            "I RECORD PERSISTITI DEL GIRO portano LO STESSO ISTANTE UNICO DEL GIRO (passo 466): il chiamante campiona roundNowEpochMillis una sola volta prima del giro e lo passa a runRawRound (decisioni in-giro e record esito via serializeOutcome), a recordRawResume (record di ripresa via exportRecord) e a recordRawRoundTrip (storico fallimenti via recordFailure); mai tre campionature separate per i tre record dello stesso giro che sul confine di stantio (7 giorni) possono divergere al ripristino (record di ripresa giudicato fresco con record esito dichiarato stantio, o viceversa), mai valori duplicati o inventati",
            "La HOME e' una DASHBOARD a sezioni stile EVO 2.0 (passo 467): CORPO, ATTIVITA', SALUTE, SONNO e DIARIO OGGI divise da linee, con titolo di sezione e fonte; valori grandi e righe secondarie come nel disegno 03-Home-dashboard-EVO4; in Home nessun paragrafo tecnico dell'analisi del mattino o dei trend, mai zeri finti presentati come dati di oggi",
            "In Home la freschezza e' SOLO A LED (passo 468): accanto a ogni dato un LED piccolino verde (aggiornato) o rosso (fermo/mai arrivato), nessuna scritta di freschezza e nessun testo colorato; un dato mai arrivato e' una riga breve con LED rosso; il selettore di data con frecce e scelta del giorno mostra la stessa dashboard del giorno scelto, con valori e LED di quel giorno, mai i valori di oggi su un altro giorno",
            "La BARRA INFERIORE e' FLUTTUANTE stile EVO 2.0 (passo 469): sollevata dal bordo inferiore e mai coperta dalla barra di navigazione di sistema, angoli arrotondati, resta nella sua posizione mentre la pagina scorre sotto di lei, ed e' scorrevole in orizzontale se le 5 voci (Oggi, Allenamento, +, Diario, Altro) non entrano nella larghezza, con etichette intere su una riga",
            "Lo STATO FETCHER in Evoluzione porta l'ULTIMA LETTURA GREZZI REALE (passo 470): con fetcher e consenso verificati lo stato dichiara «ultimo aggiornamento dati: <istante>» solo da un giro reale di questa sessione (latestFetchedAtIso); senza nessun giro, dichiara che l'ora dell'ultimo dato non e' nota, mai un istante inventato ne' un semplice «Collegata» spacciato per freschezza",
            "Il WIDGET si alimenta anche dalla HOME DASHBOARD (passo 472): i passi arrivano al widget solo dalla dashboard di oggi con LED verde (dato aggiornato); con LED rosso (dato fermo o mai arrivato) o guardando la dashboard di un altro giorno il widget NON viene alimentato da questa via, mai un dato fermo o di un altro giorno presentato come attuale; lo split cardio/quotidiani arriva solo se le due righe sommano al totale, mai corretto",
            "La BARRA FLUTTUANTE e' GLOBALE e RIFINITA (passo 473): visibile e funzionante in OGNI schermata (non solo in Home), un po' piu' bassa (spazio sotto 6dp oltre gli insets di sistema), un pelo trasparente (sfondo alpha 0,90) e un po' piu' stretta (margini laterali 28dp); la ricerca Open Food Facts parte in automatico per un cibo non presente nel database integrato/storico e mostra una lista di risultati reali selezionabili (nome, marca, kcal e macro per 100 g) ordinati per completezza e pertinenza, applicati alla quantita' gia' scritta; un fallimento di rete si dichiara come ricerca non riuscita, mai come «non trovato»",
            "L'ULTIMA RIGA di OGNI schermata resta RAGGIUNGIBILE sopra la barra fluttuante (passo 474): il contenitore dell'app riserva in basso la distanza dichiarata (floatingBarContainerClearanceDp, 96dp) per tutte le schermate, non solo per la Home; la barra resta in sovrapposizione fuori da quella distanza, nella sua posizione; mai l'ultima riga coperta dalla barra in nessuna schermata",
            "La CHECKLIST DI VERIFICA REMOTA delle novita' 784-964 e' preparata (passi 475+478+480+481+482+483+484+485+492 e lotti 509, 512, 529, 530, 537, 538, 541, 548 e 552 e lotti 555, 559, 561 e 588 e lotto 603 e lotti 604/605, RemoteNoveltiesChecklist): 70 voci con release, cosa guardare a vista sul dispositivo e risultato atteso (LED e data 784, barra 785, stato fetcher 786, analisi in Evoluzione 787, widget da dashboard 788, barra globale e lista Open Food Facts 790, ultima riga 791, checklist in app 793, barra allungata/risollevata e ricerca nel Diario 794, tasto Aggiorna entrambi i canali 797, riga Aggiorna in Home 798, estensione checklist 799, chat alimenti nel Diario subito visibile 801, nuovo layout Diario a 6 pasti 802, ingressi chat a un tap e scanner barcode 804, permessi Health Connect con schermata di sistema 812, scheda da PDF e pesi precedenti 816, Aggiorna con invio workout verificato 819, cancellazioni propagate 822, misure CORPO dallo storico completo, Aggiorna in Home con scarico storico e ricarica automatica 825, apertura Home con scarico storico automatico 825, rinnovo sessione su Aggiorna e ripartenza monitoraggio e LED coerente col valore 826, Home che torna a oggi e import PDF veri e scheda teorica con cambio giornata 835, nome scheda dal file PDF e ripartenza monitoraggio senza crash con registro a catena cause 838, elimina scheda con conteggi per scheda e reset data Diario alla ripresa 839, avvio PESI con scelta unica manuale/giornata e apertura scheda con pausa in riga e storico per esercizio 840, eliminazione seduta con propagazione, eliminazione giornata esplicita ed elimina scheda anche dalla lista e peso diretto numerico in seduta 841, ripartenza monitoraggio senza crash con guardia permesso FGS 846, re-import PDF nuova.pdf senza raddoppio, motore dispendio con riscontro Katch e vita opzionale e Home dal motore con obiettivo Diario automatico 848, profilo con altezza 169 cm precompilata e confermata da Nicola 850, campi Profilo e Impostazioni con bozza locale che non cancella mai il testo non salvato al cambio di campo 853, CORPO che si aggiorna da Neon con la sessione risolta e rinnovata a ogni lettura 856, Home con solo il giorno in vista fuori da CORPO 857, selettore data con pulsante Torna a oggi 858, CORPO in vista passata con l'ultimo set fino al giorno in vista 859, pagina Dashboard dal tasto centrale con bilancio e macro 872, foto etichetta nutrizionale in chat con proposta pulita e legame quantita' 873, celle Peso/Passi/Distanza della Dashboard toccabili verso il dettaglio 873, Dashboard dinamica MIX2 con anello Bilancio e macro dentro il riquadro e sparkline peso 876, battito live da connessione diretta al Fitbit Air associato 878, seduta in corso ripresa dalle card in testa con annullamento a 0 serie e niente doppie attive e aggiornamento all'apertura con attesa attiva del tasto Aggiorna 879, kcal totali del giorno lette da Health Connect sul telefono 880, barra a scomparsa con maniglia e richiamo 883, Dashboard armoniosa ad altezze uguali 884); una voce risulta verificata solo se dichiarata esplicitamente dopo la vista reale, mai presunta dalla preparazione",
            "La CHECKLIST DI VERIFICA REMOTA copre anche le novita' 846/848/850/853/856/858/859/872/873 (lotti 553, 555, 559, 564 e 588 e lotto 603, RemoteNoveltiesChecklist): la schermata in app elenca 70 voci 784-964 con le voci NOV-846-FGS-GUARDIA, NOV-848-PDF-DEDUP, NOV-848-KATCH-VITA, NOV-848-HOME-MOTORE, NOV-850-ALTEZZA-169, NOV-853-PROFILO-BOZZA e NOV-856-CORPO-NEON e NOV-857-HOME-GIORNO e NOV-858-DATA-TORNA e NOV-859-CORPO-VISTA e NOV-872-DASHBOARD e NOV-873-ETICHETTA e NOV-873-DASHBOARD-TAP e NOV-876-DASHBOARD-DINAMICA e NOV-878-BLE-DIRETTO e NOV-879-SESSIONE e NOV-879-AGGIORNAMENTO e NOV-880-KCAL-TOTALI-HC e NOV-883-BARRA-SCOMPARSA e NOV-884-DASHBOARD-ARMONIOSA e NOV-885-ALLENAMENTO-PALESTRA e NOV-886-SEDUTA-PALESTRA e NOV-964-DIARIO-FASCIA e NOV-964-GEMINI-TESTO e NOV-964-DASHBOARD-ESSENZIALE e NOV-964-DIARIO-ESSENZIALE e NOV-964-ALLENAMENTO-ALTRO e NOV-964-FGS-RINVIO e NOV-964-MOTORE-OBIETTIVO e NOV-964-FCMAX-TANAKA (guardia permesso FGS e rinvio restart_pending, re-import nuova.pdf a 4 giornate/30 esercizi senza raddoppio, riscontro Katch-McArdle e vita opzionale mai precompilata, Home dal motore in tempo reale con obiettivo Diario automatico, altezza 169 cm precompilata nel profilo e mai sovrascritta su un valore salvato, bozza locale dei campi Profilo/Impostazioni che conserva il testo non salvato al cambio di focus e lo applica solo a Salva, lettura daily_values da Neon con sessione risolta e rinnovata a ogni giro invece della config fotografata all'avvio, Home che fuori da CORPO/BIA mostra solo i dati del giorno in vista senza ereditare valori da altri giorni, ritorno a oggi come pulsante «Torna a oggi» mai leggibile come etichetta del giorno in vista, CORPO in vista passata con l'ultimo set reale fino al giorno in vista e mai set futuri, pagina Dashboard a facciata unica dal tasto centrale verde con delta atteso e macro a confronto e inserimento solo come ultima voce della barra scorrevole, foto di etichetta in chat con soli valori per 100 g e mai testo grezzo e fusione confezione+tabella in un prodotto, celle Peso/Passi/Distanza della Dashboard che aprono Misura e Oggi, battito live in sessione dalla connessione diretta al dispositivo associato con «non trovato» dichiarato allo scadere dei tentativi, seduta in corso ripresa toccando le card in testa ad Allenamento, pulsante «Annulla seduta» a 0 serie con lista aggiornata a cancellazione completata, «Seduta non trovata» dichiarata invece del caricamento infinito, mai due sedute attive sulla stessa giornata, aggiornamento all'apertura con soglia dichiarata e attesa attiva del tasto Aggiorna che aggiorna i valori sul posto senza riapertura, kcal totali del giorno da Health Connect sul telefono preferite all'archivio server che resta riserva per i giorni senza lettura Health Connect, barra inferiore a scomparsa automatica dopo circa 3 secondi sulle pagine a facciata unica con sola maniglia di richiamo e nascondimento allo scorrimento in basso sulle pagine con scroll, Dashboard con griglia 2x2 ad altezze uguali per riga, tessera Minuti attivi con tre righe nominate Cardio/Pesi/Ore attive e tessera Sonno-Salute con quattro righe separate Sonno/FC riposo/HRV/SpO2 su una riga sola senza accavallamenti, pagina Allenamento ridisegnata con tre quadrati in cima, proposta unica a rotazione senza etichetta Oggi, altre giornate compatte e monitoraggio in una riga con LED, seduta palestra con esercizio corrente in card evidenziata, serie compatte con stepper kg e reps, precarico dall'ultima volta, conto alla rovescia della pausa e fondo pagina libero dalla barra) e le dichiarazioni salvate per le voci 784-859 restano valide dopo l'estensione (parse canonico in ordine checklist, le nuove voci partono NON verificate, mai presunte)",
            "La CHECKLIST DI VERIFICA REMOTA e' CONSULTABILE IN APP (passo 476, RemoteNoveltiesScreen da Altro): le voci si aprono in una schermata propria con stato onesto (0 verificate senza dichiarazioni) e le dichiarazioni di vista reale si salvano in locale e sopravvivono al riavvio dell'app (serialize/parse degli id verificati, ignoti e duplicati scartati); mai una voce verificata dalla sola apertura della schermata",
            "La CHECKLIST DI VERIFICA REMOTA copre anche le novita' 793-794 (passo 478): la schermata in app elenca le voci della checklist (12 al passo 478, 13 dal passo 480, 14 dal passo 481, 15 dal passo 482, 16 dal passo 483, 17 dal passo 484, 18 dal passo 485) e le dichiarazioni salvate per le voci 784-791 restano valide dopo l'estensione (parse canonico in ordine checklist, le nuove voci partono NON verificate, mai presunte)",
            "La BARRA FLUTTUANTE e' ALLUNGATA e RISOLLEVATA (passo 477): margini laterali ~14dp (le 5 voci entrano intere senza scorrimento alle larghezze reali, mai «Altro» tagliata) e spazio sotto ~12dp oltre gli insets di sistema; invariati trasparenza alpha 0,90, presenza globale in tutti i menu' ed etichette intere su una riga",
            "Nel DIARIO la RICERCA ALIMENTI e' nel modulo «Aggiungi voce al pasto» (passo 477): dal campo Alimento parte la stessa ricerca della chat alimenti (prima database integrato/storico, poi Open Food Facts in automatico con lista selezionabile di risultati reali); il risultato scelto compila i campi del modulo (valori per 100 g scalati sulla quantita' scritta se presente) e i valori restano modificabili a mano; «nessun risultato» distinto da «ricerca non riuscita (rete)», mai confusi",
            "In Evoluzione c'e' il TASTO «AGGIORNA» PER ENTRAMBI I CANALI (passo 479, ManualRefreshLogic): un solo comando che rilegge subito Health Connect sul telefono e dichiara lo stato del segnalino server per Google Health e Zepp; finche' il segnalino lato backend non e' attivo lo stato dichiara che la richiesta server NON e' stata registrata (mai il contrario); «aggiornato» compare solo se un giro grezzi reale con istante posteriore alla richiesta viene letto in app, mai alla sola pressione del tasto; la cadenza automatica esistente (webhook Google, giro Zepp del mattino) resta invariata",
            "In HOME la RIGA «AGGIORNA» sta al posto della vecchia striscia sync (passo 480, HomeRefreshBarLogic): una riga a tutta larghezza piu' stretta in verticale, TUTTA la riga e' il tasto di aggiornamento manuale di entrambi i canali (stesso comando del passo 479); dentro, «Zepp» da una parte e «Health» dall'altra separate da una barra verticale CORTA (meta' altezza, mai intera); il CONTORNO e' VERDE se entrambi i canali sono aggiornati, GIALLO se uno solo, ROSSO se nessuno, dagli stessi LED di freschezza delle sezioni dashboard (Zepp = CORPO, Health = ATTIVITA'/SALUTE/SONNO); mai un contorno verde senza un LED verde reale",
            "La CHECKLIST DI VERIFICA REMOTA copre anche la novita' 797 (passo 480): la schermata in app elenca 13 voci al passo 480 (14 dal passo 481, 15 dal passo 482, 16 dal passo 483, 17 dal passo 484, 18 dal passo 485) e le dichiarazioni salvate per le voci 784-794 restano valide dopo l'estensione (parse canonico in ordine checklist, la nuova voce parte NON verificata, mai presunta)",
            "La CHECKLIST DI VERIFICA REMOTA copre anche la novita' 798 (passo 481): la schermata in app elenca 14 voci e le dichiarazioni salvate per le voci 784-797 restano valide dopo l'estensione (parse canonico in ordine checklist, la nuova voce NOV-798-AGGIORNA-HOME parte NON verificata, mai presunta)",
            "La CHECKLIST DI VERIFICA REMOTA copre anche l'estensione 799 (passo 482): la schermata in app elenca 15 voci 784-799 e le dichiarazioni salvate per le voci 784-798 restano valide dopo l'estensione (parse canonico in ordine checklist, la nuova voce NOV-799-ESTENSIONE parte NON verificata, mai presunta)",
            "La CHAT ALIMENTI nel DIARIO compare SUBITO all'apertura (passo 483, FoodChatLoadLogic): lo stato iniziale del ViewModel si pubblica dai soli dati gia' sul telefono PRIMA della sync storica paginata, cosi' la card e' sempre visibile sopra i pasti anche con la rete appesa; la sync continua in parallelo e aggiorna la card senza nasconderla ne' azzerarla, e un suo errore lascia lo stato pubblicato con dichiarazione onesta (rete), mai lo stato a null",
            "La CHECKLIST DI VERIFICA REMOTA copre anche la novita' 801 (passo 483): la schermata in app elenca 16 voci 784-801 e le dichiarazioni salvate per le voci 784-799 restano valide dopo l'estensione (parse canonico in ordine checklist, la nuova voce NOV-801-CHAT-DIARIO parte NON verificata, mai presunta)",
            "Il DIARIO ha il NUOVO LAYOUT a 6 pasti (passo 484): intestazione con totali giornata, UNA sola azione in alto («+ Aggiungi pasto»), pagina centrale RIEPILOGO PASTI con i sei pasti in ordine fisso (Colazione, Postworkout, Pranzo, Spuntino, Cena, Prenanna), somme per pasto dalle sole voci reali e TOTALE GIORNATA; «Aggiungi pasto» apre Chat (testo/fotocamera/foto-screen via OCR, pasto riconosciuto dal testo come «postworkout 50g farina avena» con la quantita' scritta mai richiesta una seconda volta, nessun blocco informativo iniziale: le fonti stanno sotto «Database e fonti ›») e Lista pasti (per pasto: Manuale con ricerca 477, Codice a barre, Chat col pasto fissato)",
            "La CHECKLIST DI VERIFICA REMOTA copre anche la novita' 802 (passo 484): la schermata in app elenca 17 voci 784-802 e le dichiarazioni salvate per le voci 784-801 restano valide dopo l'estensione (parse canonico in ordine checklist, la nuova voce NOV-802-DIARIO6 parte NON verificata, mai presunta)",
            "Gli INGRESSI DELLA CHAT ALIMENTI partono a UN TAP (passo 485, correzione collaudo 802): Fotocamera apre subito l'intent di cattura di sistema e il testo OCR della foto entra da solo nell'analisi della chat; Foto / screen apre subito il selettore immagini con lo stesso passaggio OCR-chat; Microfono avvia la dettatura vocale di sistema in italiano e il testo va nel campo modificabile prima di Analizza (indisponibilita' dichiarata in modo onesto, mai un pulsante finto); nessuno stato di selezione o conferma intermedia tra il tap e l'apertura dello strumento (ChatInputLogic: tap -> azione immediata, zero passaggi)",
            "Lo SCANNER BARCODE si apre al primo tap (passo 485): Google Code Scanner di sistema dalla schermata Barcode (e dalla voce Codice a barre della Lista pasti nel Diario), il codice letto compila il campo e parte subito la ricerca nel catalogo locale; la digitazione manuale resta come riserva e un fallimento dello scanner viene dichiarato, mai nascosto",
            "La CHECKLIST DI VERIFICA REMOTA copre anche la novita' 804 (passo 485): la schermata in app elenca 18 voci 784-804 e le dichiarazioni salvate per le voci 784-802 restano valide dopo l'estensione (parse canonico in ordine checklist, la nuova voce NOV-804-DIARIO-INPUT parte NON verificata, mai presunta)",
            "Nel RIEPILOGO PASTI del Diario (passo 486, nota verifica remota 2026-12-24 10:26) la scritta «rimuovi pasto» compare SOLO per i pasti con almeno una voce (MealSlotSummary.canRemoveMeal): un pasto esistente ma vuoto e uno slot mai creato non mostrano l'azione di rimozione; la rimozione della singola voce resta invariata",
        ),
        artifactIds = listOf("logcat", "screenshot_allenamento", "screenshot_diario", "screenshot_altro", "screenshot_evoluzione"),
    ),
    EmulatorScenario(
        id = "screenshot_schermate",
        title = "Screenshot delle schermate chiave",
        steps = listOf(
            "Sulla build corrente, aprire Oggi e catturare screenshot_oggi con adb screencap",
            "Aprire Allenamento, Diario, Altro ed Evoluzione catturando uno screenshot per schermata",
            "Raccogliere i PNG come artefatti della run (confronto visivo umano, mai un collaudo automatico di grafica)",
        ),
        assertions = listOf(
            "Uno screenshot PNG non vuoto per ogni schermata chiave",
            "Gli screenshot corrispondono alle schermate dichiarate (verifica visiva a posteriori)",
        ),
        artifactIds = listOf("screenshot_oggi", "screenshot_allenamento", "screenshot_diario", "screenshot_altro", "screenshot_evoluzione"),
    ),
    EmulatorScenario(
        id = "etichette_barra",
        title = "Etichette della barra di navigazione intere su una riga",
        steps = listOf(
            "Sulla build corrente, catturare screenshot_navbar della schermata Oggi con la barra visibile",
            "Controllare a vista le 5 etichette della barra: Oggi, Allenamento, +, Diario, Altro",
        ),
        assertions = listOf(
            "Ogni etichetta sta su UNA riga sola, parola mai spezzata (recidiva provata sul campo il 2026-12-23: «Allenam/ento»)",
            "«Allenamento» e' leggibile intera, anche a dimensione ridotta",
        ),
        artifactIds = listOf("screenshot_navbar"),
    ),
    EmulatorScenario(
        id = "versione_visibile",
        title = "Versione reale visibile in Aggiornamenti",
        steps = listOf(
            "Aprire Altro e poi Aggiornamenti sulla build corrente",
            "Leggere la riga «Release installata» mostrata in schermata",
        ),
        assertions = listOf(
            "La schermata mostra la release reale della build installata (EVO4-<numero run>), mai «0.1.0 (build 1)» (difetto provato sul campo il 2026-12-23)",
            "Il numero letto coincide col tag della release installata sull'emulatore",
        ),
        artifactIds = listOf("screenshot_aggiornamenti"),
    ),
    EmulatorScenario(
        id = "impostazioni_riorganizzate",
        title = "Impostazioni riorganizzate: quotidiane in primo piano e Altre impostazioni",
        steps = listOf(
            "Aprire Altro e poi Impostazioni sulla build corrente",
            "Controllare a vista che le impostazioni quotidiane (Obiettivi e calcoli, Notifiche, Aspetto e accessibilita') siano visibili in primo piano",
            "Aprire «Altre impostazioni» e controllare che contenga le restanti voci (Account e sicurezza, Fonti e autorizzazioni, Dati e storici, Backup/export/offline, App e aggiornamenti), nessuna voce eliminata",
            "Catturare screenshot_impostazioni con la pagina Impostazioni visibile",
        ),
        assertions = listOf(
            "Le voci quotidiane sono visibili senza aprire «Altre impostazioni» (correzione chiesta da Nicola il 2026-12-23 dal collaudo reale)",
            "«Altre impostazioni» si apre e contiene tutte le voci restanti: nessuna voce ne' funzione eliminata",
            "Nessuna parola spezzata a meta' riga nei testi della pagina",
        ),
        artifactIds = listOf("screenshot_impostazioni"),
    ),
    EmulatorScenario(
        id = "analisi_mattino",
        title = "Analisi tecnica consultabile in Evoluzione, fuori dalla Home dashboard",
        steps = listOf(
            "Aprire la schermata Oggi sulla build corrente con dati locali presenti e controllare che la dashboard a sezioni NON mostri paragrafi di analisi del mattino (passo 467)",
            "Aprire Evoluzione e controllare a vista la card «ANALISI TECNICA»: verdetto e righe carico, energia, peso, passi, trend sonno, trend FC a riposo, trend HRV, trend SpO2 e trend distanza (passo 471)",
            "Catturare screenshot_analisi_mattino con la card in Evoluzione visibile",
        ),
        assertions = listOf(
            "La card in Evoluzione mostra le letture di trend (peso, passi, sonno, FC a riposo, HRV, SpO2, distanza) come medie di 7 giorni contro baseline personale, mai il singolo giorno giudicato da solo (fronte 5, passi 390-396)",
            "Le letture non calcolabili sono dichiarate NON calcolabile col motivo, mai stimate",
            "Senza dati locali la card dichiara in una riga breve che l'analisi non e' calcolabile, mai un verdetto inventato (passo 471)",
            "La Home dashboard non contiene i paragrafi dell'analisi: al massimo una riga breve per sezione (correzione Home dashboard, Nicola 2026-12-24)",
        ),
        artifactIds = listOf("screenshot_analisi_mattino"),
    ),
    EmulatorScenario(
        id = "ocr_import",
        title = "Import OCR: revisione consumata dopo l'import riuscito",
        steps = listOf(
            "Aprire la schermata OCR schede e interpretare le righe di una scheda cartacea di prova",
            "Confermare in revisione almeno un esercizio e importare la scheda col nome proposto",
            "Tornare alla schermata OCR e controllare che la revisione risulti chiusa (nessun candidato attivo)",
            "Provare una seconda importazione dalla stessa lettura e controllare il rifiuto dichiarato",
        ),
        assertions = listOf(
            "Dopo l'import riuscito la revisione e' chiusa: nessun candidato resta attivo ne' re-importabile, neppure cambiando il nome della scheda (passo 400)",
            "La seconda importazione dalla stessa lettura e' rifiutata con motivo dichiarato, nessuna scheda doppia creata",
            "Un'importazione rifiutata NON consuma la revisione: i candidati restano correggibili e ritentabili",
        ),
        artifactIds = listOf("logcat", "screenshot_ocr"),
    ),
    EmulatorScenario(
        id = "ocr_etichetta_import",
        title = "Import OCR etichetta: revisione consumata dopo l'import riuscito",
        steps = listOf(
            "Aprire la schermata OCR etichette e interpretare le righe di un'etichetta alimentare di prova",
            "Confermare in revisione l'alimento e importarlo nel diario con data, tipo pasto e quantita' proposti",
            "Tornare alla schermata OCR etichette e controllare che la revisione risulti chiusa (nessun candidato attivo)",
            "Provare una seconda importazione dalla stessa lettura e controllare il rifiuto dichiarato",
        ),
        assertions = listOf(
            "Dopo l'import riuscito la revisione e' chiusa: nessun candidato resta attivo ne' re-importabile, neppure cambiando quantita' o tipo pasto (passo 401)",
            "La seconda importazione dalla stessa lettura e' rifiutata con motivo dichiarato, nessun pasto doppio creato",
            "Un'importazione rifiutata NON consuma la revisione: il candidato resta correggibile e ritentabile",
            "L'alimento importato entra nel database alimenti della chat solo se ha la kcal scritta in etichetta (passo 363), letto prima del consumo della revisione",
        ),
        artifactIds = listOf("logcat", "screenshot_ocr_etichetta"),
    ),
    EmulatorScenario(
        id = "widget",
        title = "Provider widget registrato",
        steps = listOf(
            "Interrogare i provider AppWidget installati del pacchetto",
            "Cercare EvoWidgetProvider tra i provider dichiarati",
            "Aggiungere il widget alla home screen dell'emulatore e controllare la riga «Mattino» (passo 397): presente solo se in Home esiste un'analisi del mattino con verdetto reale calcolato",
        ),
        assertions = listOf(
            "EvoWidgetProvider presente tra i provider del pacchetto",
            "La riga «Mattino» del widget mostra il verdetto SOLO se alimentato da un'analisi reale con verdetto calcolato; analisi assente o DATI_INSUFFICIENTI = riga dichiarata non alimentata, mai un verdetto inventato (passo 397)",
        ),
        artifactIds = listOf("appwidget_dump"),
    ),
)

/** Preparazioni richieste prima che i collaudi possano girare in CI. */
val EmulatorPreparationIds: List<String> = listOf(
    "logica_piano",
    "test_strumentati",
    "bozza_workflow",
    "attivazione_workflow",
)

/**
 * Stato onesto della preparazione: [declaredIds] sono le sole
 * preparazioni dichiarate da chi ha fatto il lavoro. L'attivazione
 * del workflow NON e' mai dichiarabile da questa preparazione:
 * se presente in [declaredIds] viene rifiutata e conteggiata.
 */
data class EmulatorPreparationState(
    val declaredIds: List<String>,
    val missingIds: List<String>,
    val rejectedCount: Int,
    /** I collaudi girano solo con TUTTE le preparazioni, attivazione inclusa. */
    val readyToRun: Boolean,
    /** Preparazione (questo fronte) completa, attivazione esclusa per costruzione. */
    val preparationComplete: Boolean,
)

fun buildEmulatorPreparationState(declaredIds: List<String>): EmulatorPreparationState {
    val known = EmulatorPreparationIds.toSet()
    val accepted = declaredIds.filter { it in known && it != "attivazione_workflow" }.distinct()
    // Rifiuti = duplicati + id sconosciuti + attivazione dichiarata dalla preparazione.
    val rejectedCount = declaredIds.count { it !in known } +
        declaredIds.count { it == "attivazione_workflow" } +
        (declaredIds.size - declaredIds.distinct().size)
    val missing = EmulatorPreparationIds.filter { it !in accepted }
    return EmulatorPreparationState(
        declaredIds = accepted,
        missingIds = missing,
        rejectedCount = rejectedCount,
        readyToRun = missing.isEmpty(),
        preparationComplete = EmulatorPreparationIds.filter { it != "attivazione_workflow" }.all { it in accepted },
    )
}

/** Artefatti screenshot attesi per le schermate chiave (passo 390). */
val EmulatorKeyScreenArtifacts: List<String> = listOf(
    "screenshot_oggi", "screenshot_allenamento", "screenshot_diario", "screenshot_altro", "screenshot_evoluzione", "screenshot_impostazioni", "screenshot_analisi_mattino",
)

/** Scenari di regressione dai difetti provati sul campo (passi 390-391): mai rimovibili dal piano in silenzio. */
val EmulatorFieldRegressionScenarioIds: List<String> = listOf("etichette_barra", "versione_visibile", "impostazioni_riorganizzate")

data class EmulatorPlanCoverage(
    val missingArtifacts: List<String>,
    val missingRegressionScenarios: List<String>,
    val complete: Boolean,
    val detail: String,
)

/**
 * Copertura del piano (passo 390): completa SOLO se ogni schermata
 * chiave ha il suo artefatto screenshot in almeno uno scenario e gli
 * scenari di regressione dai difetti di campo sono presenti; cio'
 * che manca e' NOMINATO, mai presunto coperto.
 */
fun buildEmulatorPlanCoverage(plan: List<EmulatorScenario> = EmulatorTestPlan): EmulatorPlanCoverage {
    val artifacts = plan.flatMap { it.artifactIds }.toSet()
    val missingArtifacts = EmulatorKeyScreenArtifacts.filter { it !in artifacts }
    val ids = plan.map { it.id }.toSet()
    val missingRegression = EmulatorFieldRegressionScenarioIds.filter { it !in ids }
    val complete = missingArtifacts.isEmpty() && missingRegression.isEmpty()
    val detail = if (complete) {
        "copertura piano completa: ${EmulatorKeyScreenArtifacts.size} screenshot di schermate chiave e ${EmulatorFieldRegressionScenarioIds.size} scenari di regressione da campo presenti (copertura del PIANO, non esecuzione: i collaudi girano solo col workflow attivo)"
    } else {
        "copertura piano INCOMPLETA: artefatti mancanti=${missingArtifacts.joinToString()} scenari regressione mancanti=${missingRegression.joinToString()}"
    }
    return EmulatorPlanCoverage(missingArtifacts, missingRegression, complete, detail)
}

fun emulatorTestPlanText(): String {
    val sb = StringBuilder()
    sb.append("COLLAUDI AUTOMATICI SU EMULATORE (CI) — SOLO PREPARAZIONE\n")
    sb.append("Attivazione workflow: NON fatta in questo fronte (chat principale via web).\n")
    for (s in EmulatorTestPlan) {
        sb.append("- [").append(s.id).append("] ").append(s.title).append('\n')
        for (a in s.assertions) sb.append("  atteso: ").append(a).append('\n')
        for (a in s.artifactIds) sb.append("  artefatto: ").append(a).append('\n')
    }
    return sb.toString().trimEnd()
}
