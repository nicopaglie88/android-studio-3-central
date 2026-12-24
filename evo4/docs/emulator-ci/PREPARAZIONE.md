# Collaudi automatici su emulatore in CI — preparazione (passo 349)

Fronte 6 approvato da Nicola il 2026-12-23. Questo lotto è **solo
preparazione**: nessun workflow è stato attivato e nessun test
strumentato è stato eseguito.

## Preparato

- Logica pura del piano: `ui/prove/EmulatorTestPlanLogic.kt`
  (scenari install-over, avvio, schermate chiave, widget; stato di
  preparazione onesto: l'attivazione non è mai dichiarabile qui).
- Test strumentati: `app/src/androidTest/java/it/evoluzione/evo4/EmulatorSmokeTest.kt`
  (avvio MainActivity + pacchetto; provider widget dichiarato).
- Dipendenze androidTest e instrumentation runner in `app/build.gradle`.
- Bozza workflow: `docs/emulator-ci/WORKFLOW-DRAFT-emulator.yml`
  (emulatore API 35, `connectedDebugAndroidTest`, artefatti).

## Aggiunto al passo 350

- Test marcatore: `app/src/androidTest/java/it/evoluzione/evo4/EmulatorMarkerTest.kt`
  (`EmulatorMarkerWriteTest` scrive il marcatore di sessione;
  `EmulatorMarkerVerifyTest` lo rilegge dopo l'aggiornamento, con
  JUnit Assume fuori sequenza: saltato, mai verde a vuoto).
- Bozza workflow aggiornata: sequenza a due APK in UNA sessione
  emulatore (release precedente da input `previous_tag` → marcatore
  → `adb install -r` della build corrente → verifica marcatore →
  smoke test). Sempre bozza fuori da `.github/workflows`, mai
  eseguita.

## Aggiunto al passo 351

- Scenario `screenshot_schermate` nel piano puro: uno screenshot
  PNG per schermata chiave (Oggi, Allenamento, Diario, Altro,
  Evoluzione) come artefatto di confronto visivo umano — dichiarato
  nel piano che NON è un collaudo automatico di grafica.
- Bozza workflow: passo `screencap` di Oggi dopo gli smoke test e
  cartella `/tmp/shots` tra gli artefatti caricati. Sempre bozza
  fuori da `.github/workflows`, mai eseguita.

## Aggiunto al passo 390

- Scenari di regressione dai difetti provati sul campo il 2026-12-23:
  `etichette_barra` (etichette della barra intere su una riga,
  artefatto `screenshot_navbar`) e `versione_visibile` (release reale
  EVO4-NNN in Aggiornamenti, artefatto `screenshot_aggiornamenti`).
- Derivazione di copertura `buildEmulatorPlanCoverage`: completa
  solo se ogni schermata chiave ha il suo artefatto screenshot e gli
  scenari di regressione sono presenti; i mancanti sono nominati.
  Copertura del PIANO, non esecuzione.

## Aggiunto al passo 391

- Scenario di regressione `impostazioni_riorganizzate` dal pacchetto
  Impostazioni+Leggibilità provato sul campo il 2026-12-23: quotidiane
  in primo piano, «Altre impostazioni» con tutte le voci restanti,
  nessuna parola spezzata; artefatto `screenshot_impostazioni`, ora
  tra gli artefatti delle schermate chiave e tra gli scenari di
  regressione da campo (3 in totale) coperti da
  `buildEmulatorPlanCoverage`.

## Resta da fare (NON in questo lotto)

- Attivazione del workflow: la chat principale via web copia la
  bozza in `.github/workflows/emulator-evo4.yml` (i file workflow
  non sono scrivibili via git da questi blocchi).
- Prima esecuzione reale in CI e lettura dei suoi artefatti.

## Aggiunto al passo 392

- Scenario `analisi_mattino` (fronte 5): la card «Analisi del mattino»
  in Home deve mostrare le letture di trend peso/passi/sonno come medie
  di 7 giorni contro baseline personale, con i NON calcolabile
  dichiarati; artefatto `screenshot_analisi_mattino`, ora tra gli
  artefatti delle schermate chiave (7 in totale). Gli scenari di
  regressione da campo restano 3.

## Aggiunto al passo 393

- Scenario `analisi_mattino` esteso (fronte 5): la card deve mostrare
  anche la riga «FC a riposo (trend)» come media di 7 giorni contro
  baseline personale, mai il singolo valore di oggi giudicato da solo
  come trend; i NON calcolabile restano dichiarati col motivo.
  Scenari (9), artefatti schermate chiave (7) e regressioni da campo
  (3) invariati.

## Aggiunto al passo 394

- Scenario `analisi_mattino` esteso (fronte 5): la card deve mostrare
  anche la riga «HRV (trend)» come media di 7 giorni contro baseline
  personale (bande relative ±10%), mai il singolo valore di oggi
  giudicato da solo come trend; i NON calcolabile restano dichiarati
  col motivo. Scenari (9), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 395

- Scenario `analisi_mattino` esteso (fronte 5): la card deve mostrare
  anche la riga «SpO2 (trend)» come media di 7 giorni contro baseline
  personale (bande assolute ±1,0 punti), mai il singolo valore di oggi
  giudicato da solo come trend; i NON calcolabile restano dichiarati
  col motivo. Scenari (9), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 396

- Scenario `analisi_mattino` esteso (fronte 5): la card deve mostrare
  anche la riga «Distanza (trend)» come media di 7 giorni contro
  baseline personale (bande relative ±10%), mai il singolo giorno di
  oggi giudicato da solo come trend; i NON calcolabile restano
  dichiarati col motivo. Con la distanza la famiglia dei trend
  dell'analisi del mattino è completa (7 letture: peso, passi,
  distanza, sonno, FC a riposo, HRV, SpO2). Scenari (9), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 398

- Scenario `widget` esteso (fronti 3+6): la riga «Mattino» del widget
  (passo 397) va controllata sulla home screen dell'emulatore —
  presente solo con verdetto reale calcolato in Home; analisi assente
  o DATI_INSUFFICIENTI = riga dichiarata non alimentata, mai un
  verdetto inventato. Scenari (9), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 399

- Scenario `schermate_chiave` esteso (fronti 1+6): in Evoluzione, se
  lo storico fallimenti grezzi dichiara un ripristino, forzare la
  chiusura del processo e riaprire: lo storico persiste con la
  provenienza «ripristinato da sessioni precedenti» dichiarata
  (persistenza sul dispositivo del passo 399); storico vuoto o mai
  persistito = nessuna provenienza dichiarata, mai conteggi inventati.
  Scenari (9), artefatti schermate chiave (7) e regressioni da campo
  (3) invariati.

## Aggiunto al passo 400

- Nuovo scenario `ocr_import` (fronti 2+6): import OCR di una scheda
  revisionata sull'emulatore — dopo l'import riuscito la revisione
  risulta chiusa (nessun candidato attivo, passo 400), la seconda
  importazione dalla stessa lettura è rifiutata con motivo dichiarato
  anche cambiando il nome della scheda, e un'importazione rifiutata
  non consuma la revisione. Scenari ora 10; artefatti schermate chiave
  (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 401

- Nuovo scenario `ocr_etichetta_import` (fronti 2+6): import OCR di
  un'etichetta alimentare revisionata sull'emulatore — dopo l'import
  riuscito nel diario la revisione risulta chiusa (nessun candidato
  attivo, passo 401), la seconda importazione dalla stessa lettura è
  rifiutata con motivo dichiarato anche cambiando quantità o tipo
  pasto, un'importazione rifiutata non consuma la revisione, e la
  voce di catalogo chat è letta prima del consumo. Scenari ora 11;
  artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 402

- Scenario `schermate_chiave` esteso (fronti 1+6): dopo il riavvio
  del processo, con lo storico fallimenti grezzi ripristinato, i
  testi di conteggio e diagnosi devono dichiarare l'ambito «storico
  persistito (sessione corrente e sessioni precedenti)», mai «in
  questa sessione» da solo (passo 402); uno storico nato nella
  sessione corrente dichiara invece «in questa sessione». Scenari
  (11), artefatti schermate chiave (7) e regressioni da campo (3)
  invariati.

## Aggiunto al passo 403

- Scenario `schermate_chiave` esteso (fronti 1+6): la provenienza
  «ripristinato da sessioni precedenti» deve comparire SOLO con uno
  storico davvero ripristinato dalla persistenza; uno storico nato
  nella sessione corrente, anche con fallimenti, non mostra mai una
  provenienza da ripristino (passo 403). Scenari (11), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 404

- Scenario `schermate_chiave` esteso (fronti 1+6): l'eta' dell'ultimo
  fallimento grezzi si dichiara SOLO con un istante reale registrato
  (passo 404); storico persistito prima del passo 404 o senza istante
  = nessuna eta' dichiarata, mai inventata; con istante, la fascia
  dichiarata (meno di un'ora / N ore / N giorni fa) corrisponde
  all'istante reale. Scenari (11), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 405

- Scenario `schermate_chiave` esteso (fronti 1+6): le fasce di eta'
  dell'ultimo fallimento grezzi devono usare il singolare corretto —
  60-119 minuti = «1 ora fa» e 24-47 ore = «1 giorno fa», mai
  «1 ore fa» o «1 giorni fa» (passo 405; difetto presente nel testo
  introdotto al passo 404). Scenari (11), artefatti schermate chiave
  (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 408

- Scenario `schermate_chiave` esteso (fronte 7): nella vista
  Rilevamenti l'analisi sforzo dichiara il respiro medio SOLO da
  campioni reali nella finestra (>= 3 su >= 60 s), altrimenti
  «respiro n.d.»; la FC a riposo di base compare solo se dichiarata.
  La freschezza dei dati live usa le soglie a colori della sonda
  (verde <= 10 s, giallo <= 30 s, rosso oltre; eta' ignota = n.d.).
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 409

- Scenario `schermate_chiave` esteso (fronte 7): il respiro dei tick
  di monitoraggio persiste nel registro (5° campo) e sopravvive al
  riavvio; le righe legacy a 4 campi si rileggono con respiro n.d.
  dichiarato; una riga col respiro illeggibile e' scartata e
  conteggiata. Alla chiusura manuale l'analisi sforzo usa i campioni
  respiro dei tick nella finestra. Scenari (11), artefatti schermate
  chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 410

- Scenario `schermate_chiave` esteso (fronte 7): il respiro nei tick
  arriva dal poll Health Connect del servizio di monitoraggio —
  permesso READ_RESPIRATORY_RATE tra quelli richiesti (11 in
  totale); senza permesso o senza campioni i tick portano respiro
  n.d.; un campione piu' vecchio di 5 minuti o fuori banda
  4-60 atti/min non entra mai nei tick come valore attuale.
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 411

- Scenario `schermate_chiave` esteso (fronte 7): l'analisi sforzo
  dichiara la base FC a riposo solo se reale — calcolata dai valori
  giornalieri resting_hr_bpm dei 28 giorni prima del giorno della
  sessione, almeno 7 giorni plausibili (30-120 bpm), giorno stesso
  escluso; altrimenti sforzo senza base, mai stimata. Scenari (11),
  artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 412

- Scenario `schermate_chiave` esteso (guasto sessione scaduta senza
  rinnovo, provato sul campo il 2026-12-23 sulla EVO4-723): la
  sessione di accesso salvata scaduta ma col refresh token si rinnova
  da sola all'avvio o aprendo Account e viene persistita; rifiuto del
  server = dichiarato con invito al nuovo accesso; errore di rete =
  sessione conservata e fallimento dichiarato, mai un rinnovo
  presunto. Scenari (11), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 413

- Scenario `schermate_chiave` esteso (gestione login, requisito
  «rinnovo in risposta a una scadenza/401»): un 401 da una lettura
  autenticata fa tentare il rinnovo col refresh token salvato, un
  solo tentativo per giro; un 403 (policy/RLS) non fa tentare nessun
  rinnovo; senza refresh token nessun rinnovo tentato ne' presunto.
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 414

- Scenario `schermate_chiave` esteso (fronte 1 + gestione login): il
  giro di lettura grezzi in Evoluzione applica la regola del passo
  413 nel punto del rifiuto — un 401 a giro in corso rinnova la
  sessione col refresh token salvato e ripete il giro una sola volta
  col token nuovo; un secondo 401 e' un fallimento dichiarato, mai
  un ciclo; un 403 non rinnova; rinnovo fallito = fallimento
  originale dichiarato, mai un rinnovo presunto. Scenari (11),
  artefatti schermate chiave (7) e regressioni da campo (3)
  invariati.

## Aggiunto al passo 415

- Scenario `schermate_chiave` esteso (fronte 1 + stati onesti, dai
  rilievi della verifica remota sulla EVO4-723 del 2026-12-23):
  la lettura grezzi ritenta la pagina fallita sugli esiti transitori
  (rete/5xx, fino a 3 tentativi con attese crescenti, progresso
  conservato nel giro; mai ritentati 403/404); lo stato della fonte
  Google Health riflette fetcher server e consenso verificati il
  2026-12-22, mai un «intervento di Nicola» gia' avvenuto; l'azione
  di import diretto dichiara che i dati arrivano dall'archivio
  grezzi. Scenari (11), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 416

- Scenario `schermate_chiave` esteso (fronte 1): un giro grezzi
  interrotto dopo pagine valide conserva il progresso — le pagine
  lette sono persistite e la schermata dichiara «PARZIALE» con
  pagine conservate e pagina del fallimento, mai un giro completo;
  fallimento alla prima pagina = nulla persistito; il giro
  successivo completa senza duplicati (persistenza idempotente).
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 419

- Scenario `schermate_chiave` esteso (fronte 1): la ripresa
  grezzi del passo 418 e' PERSISTITA tra riavvii — record minimo
  serializzato (GoogleHealthRawResumeStore: pagine lette, pagina
  del fallimento, stato, riepilogo, finestra) con parse tollerante
  e rivalidazione col piano di ripresa; il ViewModel lo salva a
  ogni giro (record null = cancellato) e lo ripristina una sola
  volta al primo giro per slot (breve/storico separati);
  MainActivity lo cabela su SharedPreferences «evo4_ghraw».
  Un giro completo o un fallimento alla prima pagina cancellano
  il record: nessuna ripresa stantia dopo un riavvio.
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 418

- Scenario `schermate_chiave` esteso (fronte 1): la ripresa
  grezzi del passo 417 e' CABLATA in EvoluzioneViewModel —
  custode di ripresa puro (GoogleHealthRawResumeHolder) separato
  per giro breve e storico, lettore con ripresa in
  GoogleHealthRawWiring (stesso Dispatchers.IO e stesso rinnovo
  su 401 del lettore ordinario), provider di sessione in
  MainActivity. La ripresa vale solo sulla stessa finestra: una
  finestra diversa o un esito non parziale svuotano il custode.
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 417

- Scenario `schermate_chiave` esteso (fronte 1): il giro grezzi
  successivo a un parziale RIPRENDE dalla pagina del fallimento
  (piano puro GoogleHealthRawResumePlan + client con pagina di
  partenza): le pagine gia' lette e conservate non vengono rilette,
  il riepilogo dichiara la ripresa e le pagine restano assolute;
  senza un parziale coerente nessuna ripresa e' tentata ne'
  presunta. Scenari (11), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 420

- Scenario `schermate_chiave` esteso (fronte 1): il record di
  ripresa grezzi porta l'istante di salvataggio (campo finale
  opzionale, formato del passo 419 leggibile); l'eta' si dichiara
  solo da un istante reale (record pre-420 = eta' non nota); un
  record vecchio oltre 7 giorni e' STANTIO dichiarato — rifiutato
  al ripristino e come candidato, custode svuotato, giro da zero.
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 421

- Scenario `schermate_chiave` esteso (fronte 1): la decisione di
  ripresa grezzi e' dichiarata in Evoluzione — avviso con pagine
  conservate, pagina di ripresa ed eta' del record (o «eta' non
  nota»); scarto per stantio o per altra finestra dichiarato in
  schermata, mai silenzioso; nessun avviso senza parziale reale.
  Scenari (11), artefatti schermate chiave (7) e regressioni da
  campo (3) invariati.

## Aggiunto al passo 423

- Scenario `schermate_chiave` esteso (fronte 1): l'esito della
  ripresa grezzi dichiarato al passo 422 e' PERSISTITO per slot e
  torna visibile dopo un riavvio dell'app; un giro senza ripresa
  cancella il record (mai esiti stanti); un record guasto non
  mostra nessun esito. Scenari (11), artefatti schermate chiave
  (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 424

- Scenario `schermate_chiave` esteso (fronte 1): l'esito della
  ripresa grezzi persistito al passo 423 e' visibile gia'
  ALL'APERTURA di Evoluzione, senza lanciare nessun giro (prima
  si ripristinava solo dentro il primo giro della sessione);
  con esiti su entrambi gli slot vince lo slot storico; un giro
  della sessione corrente che ha fissato o cancellato l'esito
  non viene mai scavalcato dal record persistito; record guasti
  = nessun esito. Scenari (11), artefatti schermate chiave (7)
  e regressioni da campo (3) invariati.

## Aggiunto al passo 425

- Scenario `schermate_chiave` esteso (fronte 1): l'esito della
  ripresa grezzi persistito porta l'istante di salvataggio
  (campo finale opzionale, formato del passo 423 leggibile);
  un esito vecchio oltre 7 giorni e' STANTIO dichiarato
  all'apertura di Evoluzione e non viene mostrato come attuale
  ne' ripristinato dentro un giro; record pre-425 = istante
  ignoto, mai stantio inventato; uno slot fresco vince su uno
  stantio. Scenari (11), artefatti schermate chiave (7) e
  regressioni da campo (3) invariati.

## Aggiunto al passo 426

- Scenario `schermate_chiave` esteso (fronte 1): l'esito della
  ripresa grezzi mostrato in Evoluzione porta l'ETA' dichiarata
  («esito salvato N ore/giorni fa», singolari corretti) quando
  l'istante di salvataggio e' noto e fresco, sia all'apertura
  sia al ripristino dentro un giro; istante ignoto (pre-425) o
  orologio incoerente = nessuna eta', mai inventata; un esito
  STANTIO incontrato dentro un giro e' dichiarato in schermata
  (prima era scartato in silenzio); l'esito della sessione
  corrente non porta mai un'eta'. Scenari (11), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 427

- Scenario `schermate_chiave` esteso (fronte 1): la cronologia
  dei fallimenti grezzi ha una SCADENZA onesta — se l'ultimo
  fallimento salvato ha oltre 7 giorni (stessa soglia dei passi
  420/425), la schermata dichiara la cronologia STANTIA: i
  conteggi restano un fatto storico ma non descrivono un blocco
  in corso e la diagnosi di ricorrenza non parla di blocco
  ricorrente attuale; istante ignoto (pre-404) o orologio
  incoerente = mai stantio inventato. Scenari (11), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 428

- Scenario `schermate_chiave` esteso (fronte 1): una cronologia
  fallimenti grezzi STANTIA ma RISOLTA (ultimo fallimento oltre
  7 giorni e un giro OK dopo di esso, 0 consecutivi) si dichiara
  «STANTIA e RISOLTA» — fallimenti alle spalle e stanti, nessun
  blocco in corso; il testo STANTIA semplice del passo 427 resta
  solo per una sequenza ancora aperta. Scenari (11), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 429

- Scenario `schermate_chiave` esteso (fronte 1): anche il TESTO
  DEI CONTEGGI dei fallimenti grezzi porta la scadenza onesta —
  con ultimo fallimento oltre 7 giorni i conteggi si dichiarano
  «STANTI» (sequenza aperta) o «STANTI e RISOLTI» (0
  consecutivi) dentro lo stesso testo conteggi, mai conteggi
  vecchi presentati come attuali; cronologia fresca o istante
  ignoto = testo ordinario, mai uno stantio inventato. Scenari
  (11), artefatti schermate chiave (7) e regressioni da campo
  (3) invariati.

## Aggiunto al passo 430

- Scenario `schermate_chiave` esteso (fronte 1): anche il testo
  dell'ETA' dell'ultimo fallimento grezzi porta la scadenza
  onesta — con ultimo fallimento oltre 7 giorni l'eta' si
  dichiara «STANTIA» (sequenza aperta) o «STANTIA e RISOLTA»
  (0 consecutivi) dentro lo stesso testo eta', mai un
  fallimento vecchio leggibile come recente; cronologia fresca,
  istante ignoto o orologio incoerente = testo eta' ordinario
  o assente, mai uno stantio inventato. Scenari (11), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 431

- Scenario `schermate_chiave` esteso (fronte 1): anche il testo
  di PROVENIENZA da ripristino dello storico fallimenti grezzi
  porta la scadenza onesta — con ultimo fallimento oltre 7
  giorni la provenienza si dichiara «STANTIA» (sequenza aperta)
  o «STANTIA e RISOLTA» (0 consecutivi) dentro lo stesso testo
  di provenienza, mai un ripristino vecchio leggibile come
  recente; cronologia fresca, istante ignoto, orologio
  incoerente o storico non ripristinato = testo ordinario o
  assente, mai uno stantio inventato. Scenari (11), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 432

- Scenario `schermate_chiave` esteso (fronte 1): l'AVVISO di
  ripresa grezzi persistito e' visibile gia' ALL'APERTURA di
  Evoluzione — dopo un riavvio dell'app, senza lanciare nessun
  giro, la schermata dichiara il parziale in attesa di ripresa
  (pagine conservate, pagina di ripresa ed eta' del record) o
  il suo scarto dichiarato (altra finestra o record STANTIO);
  con avvisi su entrambi gli slot vince lo STORICO; un giro
  gia' partito in sessione vale piu' del persistito, che non
  resuscita mai un avviso superato; nessun record valido =
  nessun avviso, mai uno inventato. Scenari (11), artefatti
  schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 433

- Scenario `schermate_chiave` esteso (fronte 1): l'avviso dello
  SLOT BREVE non sparisce quando all'apertura vince lo storico
  (passo 432) — con avvisi di ripresa su entrambi gli slot la
  schermata dichiara ANCHE l'avviso secondario etichettato
  «Avviso slot breve» (ripresa azionabile o scarto dichiarato
  dello slot breve); con un solo slot che porta un avviso, o
  con la sessione gia' toccata da un giro, nessun avviso
  secondario compare, mai un duplicato o un avviso inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 434

- Scenario `schermate_chiave` esteso (fronte 1): l'ESITO dello
  SLOT BREVE non sparisce quando all'apertura vince lo storico
  (passi 424-426) — con esiti di ripresa su entrambi gli slot la
  schermata dichiara ANCHE l'esito secondario etichettato
  «Esito slot breve» con la sua eta' se nota; un esito breve
  STANTIO con storico fresco e' dichiarato stantio per lo slot
  breve, mai mostrato come attuale; breve fresco con storico
  stantio (il breve e' gia' il primario) o entrambi stanti =
  nessun secondario, mai un duplicato; con un solo slot che
  porta un esito, o con la sessione gia' toccata da un giro,
  nessun esito secondario compare, mai uno inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 435

- Scenario `schermate_chiave` esteso (fronte 1): lo STANTIO
  dello SLOT STORICO e' dichiarato quando all'apertura vince
  il breve fresco (passi 425/434) — con esito breve fresco ed
  esito storico STANTIO la schermata dichiara la nota «Esito
  slot storico: STANTIO dichiarato» e mostra solo l'esito
  breve, mai l'esito storico vecchio come attuale; entrambi
  stanti o solo storico stantio = lo dichiara gia' il testo
  primario; storico fresco, istante ignoto o sessione toccata
  = nessuna nota, mai uno stantio inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 436

- Scenario `schermate_chiave` esteso (fronte 1): il RIPRISTINO
  DENTRO IL GIRO segue le stesse regole dell'apertura
  (passi 425/426) — al primo giro l'esito persistito si sceglie
  su entrambi gli slot: precedenza allo storico tra freschi,
  fresco che vince sullo stantio anche se lo stantio e' dello
  slot del giro; un giro il cui slot non ha record mostra
  l'esito fresco dell'altro slot; entrambi stanti o un solo
  stantio senza freschi = STANTIO dichiarato; eta' solo da
  istante noto, mai un esito inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 437

- Scenario `schermate_chiave` esteso (fronte 1): anche DENTRO
  IL GIRO si dichiarano l'esito secondario dello slot breve
  (passo 434) e la nota di stantio dello slot storico (passo
  435), che finora si calcolavano solo all'apertura — se il
  primo contatto con i record persistiti avviene dentro un
  giro, l'esito breve non vincitore compare etichettato con
  eta' se nota (o STANTIO dichiarato) e con breve fresco e
  storico stantio compare la nota di stantio dello storico;
  mai duplicati o stanti inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 438

- Scenario `schermate_chiave` esteso (fronte 1): anche DENTRO
  IL GIRO gli AVVISI di ripresa seguono le regole dell'apertura
  (passi 432/433) — se il custode dello slot del giro non
  dichiara nulla, l'avviso persistito dell'altro slot (parziale
  in attesa, scarto per altra finestra o record STANTIO)
  compare come primario; nei giri dello slot storico, con
  avvisi su entrambi gli slot, compare anche l'avviso
  secondario «Avviso slot breve»; l'avviso di sessione del
  custode resta primario quando presente; mai avvisi inventati
  o duplicati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 439

- Scenario `schermate_chiave` esteso (fronte 1): nei giri
  dello slot BREVE, con avvisi di ripresa su entrambi gli
  slot, compare anche l'avviso dello slot storico
  etichettato «Avviso slot storico» (passo 439), simmetrico
  all'avviso secondario breve dei giri storici (passo 438):
  ripresa dichiarata con pagine, scarto per altra finestra
  dichiarato, record stantio = STANTIO dichiarato; con un
  solo slot con avviso nessun avviso storico, mai duplicati
  o avvisi inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 440

- Scenario `schermate_chiave` esteso (fronte 1): nei giri
  dello slot BREVE in cui il custode breve non dichiara
  nulla e l'avviso primario dentro il giro viene dal
  ripiego cross-slot del passo 438 (che con avvisi su
  entrambi gli slot sceglie lo storico), compare anche
  l'avviso secondario dello slot breve etichettato
  «Avviso slot breve» (passo 440), con le regole del
  passo 433: ripresa azionabile o scarto dichiarato,
  record stantio = STANTIO dichiarato; se il custode
  breve dichiara, il suo avviso e' gia' il primario e
  nessun secondario breve compare, mai duplicati o
  avvisi inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 441

- Scenario `schermate_chiave` esteso (fronte 1): nei giri
  dello slot BREVE l'avviso dello slot storico non viene
  mai duplicato (passo 441) — quando il custode breve non
  dichiara nulla e l'avviso primario dentro il giro e' gia'
  quello storico dal ripiego cross-slot del passo 438,
  nessun «Avviso slot storico» aggiuntivo compare nella
  stessa riga; l'avviso storico etichettato compare solo
  quando il primario del giro e' l'avviso del custode
  breve (passo 439), mai duplicati o avvisi inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 442

- Scenario `schermate_chiave` esteso (fronte 1): il
  ripristino degli esiti DENTRO IL GIRO rispetta la guardia
  di sessione (passo 442) — se un giro ha gia' toccato la
  sessione, anche fissando un esito null, il primo giro
  dell'altro slot non ripristina dai record persistiti ne'
  l'esito primario, ne' il secondario, ne' la nota di
  stantio dello storico; il persistito non resuscita un
  esito superato, come all'apertura (passo 424); con la
  sessione non toccata valgono le regole dei passi 436/437.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 443

- Scenario `schermate_chiave` esteso (fronte 1): anche gli
  avvisi di ripresa DENTRO IL GIRO rispettano la guardia
  di sessione (passo 443) — se un giro ha gia' toccato la
  sessione, un giro successivo non ricalcola dai record
  persistiti ne' l'avviso primario dal ripiego cross-slot,
  ne' l'avviso secondario «Avviso slot breve», ne'
  l'avviso «Avviso slot storico»; il persistito non
  resuscita un avviso superato, come all'apertura (passo
  432) e come gli esiti (passo 442); con la sessione non
  toccata valgono le regole dei passi 438-441, dedup
  dello storico inclusa.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 444

- Scenario `schermate_chiave` esteso (fronte 1): il
  fascio avvisi dentro il giro e' consapevole dello slot
  del giro (passo 444) — per il giro storico restituisce
  primario solo col custode storico vuoto e secondario
  breve etichettato, mai lo storico etichettato; per il
  giro breve restituisce primario solo col custode breve
  vuoto, secondario breve solo col custode vuoto (passo
  440) e storico etichettato solo col primario del
  custode breve (passi 439/441); nessun valore del fascio
  va ignorato dal chiamante, mai avvisi duplicati o
  inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 445

- Scenario `schermate_chiave` esteso (fronte 1): i
  compagni persistiti dopo il giro seguono lo slot del
  giro (passo 445) — a fine giro i compagni ripristinati
  dai record persistiti che appartengono allo slot del
  giro (esito secondario breve e avviso secondario breve
  nei giri brevi; nota di stantio dello storico e avviso
  storico etichettato nei giri storici) non restano in
  riga, perche' il giro li ha superati; i compagni
  dell'altro slot restano validi perche' il giro non li
  tocca; mai un compagno superato mostrato come attuale,
  mai un compagno inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 446

- Scenario `schermate_chiave` esteso (fronte 1): l'avviso
  primario di ripresa dopo il giro (passo 446) — se il giro
  ha tentato la ripresa, l'avviso pre-giro «in attesa di
  ripresa alla pagina N» non resta in riga accanto
  all'esito del giro (ripresa completata, di nuovo parziale
  o fallita), perche' la sua pagina e' quella vecchia e
  l'esito del giro (passo 422) lo ha superato; se nessuna
  ripresa e' stata tentata, l'avviso del custode (scarto o
  STANTIO dichiarati) resta; mai un avviso pre-giro
  mostrato come attuale dopo una ripresa tentata, mai un
  avviso inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 447

- Scenario `schermate_chiave` esteso (fronte 1): l'avviso
  primario di ripresa dopo il giro segue lo slot del giro
  (passo 447) — la ripresa tentata azzera solo l'avviso
  primario dello slot del giro (custode che dichiara,
  superato dall'esito del giro, passo 446); se il custode
  del giro non dichiara nulla e l'avviso primario viene
  dal ripiego cross-slot (passo 438, avviso persistito
  dell'altro slot), la ripresa tentata in questo giro non
  lo azzera: l'avviso dell'altro slot resta in riga
  perche' il giro non lo ha toccato; mai un avviso
  cross-slot fatto sparire in silenzio, mai un avviso
  inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 448

- Scenario `schermate_chiave` esteso (fronte 1): i compagni
  avvisi dopo il giro rispettano l'origine in-giro
  (passo 448) — un compagno assegnato dentro questo giro
  dal fascio avvisi (avviso secondario breve del passo 440
  nei giri brevi col custode vuoto) resta in riga a fine
  giro, perche' e' una dichiarazione di questo giro e non
  un persistito superato; solo i compagni preesistenti
  dello slot del giro sono superati (passo 445), quelli
  dell'altro slot restano; mai un compagno assegnato
  in-giro fatto sparire in silenzio, mai un compagno
  inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 449

- Scenario `schermate_chiave` esteso (fronte 1): i compagni
  esito dopo il giro rispettano l'origine in-giro
  (passo 449) — un compagno assegnato dentro questo giro
  dal ripristino in-giro (esito secondario breve e nota di
  stantio dello storico del passo 437) resta in riga a
  fine giro, perche' e' una dichiarazione di questo giro e
  non un persistito superato; solo i compagni preesistenti
  dello slot del giro sono superati (passo 445), quelli
  dell'altro slot restano; mai un compagno assegnato
  in-giro fatto sparire in silenzio, mai un compagno
  inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 450

- Scenario `schermate_chiave` esteso (fronte 1): il fascio
  avvisi dentro il giro distingue entrambi i custodi
  (passo 450) — la soppressione del primario dal ripiego
  dipende dal custode del giro, la dedup dello storico
  etichettato e il secondario breve dipendono dal custode
  breve interrogato sulla sua finestra anche nei giri
  dello slot storico; mai i due custodi confusi in un
  unico flag, mai un avviso duplicato o inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 451

- Scenario `schermate_chiave` esteso (fronte 1): il fascio
  avvisi del giro dello slot storico non chiede il flag
  del custode breve (passo 451) — nei giri storici l'esito
  del fascio e' identico con flag breve vero o falso
  (secondario breve sempre, regole del passo 433; storico
  etichettato mai; primario dal solo custode del giro),
  quindi il custode breve live, ripristinato solo se un
  giro breve e' gia' partito nella sessione, non viene
  interrogato per un valore che non decide nulla; mai un
  flag calcolato e ignorato, mai un avviso duplicato o
  inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 452

- Scenario `schermate_chiave` esteso (fronte 1): l'avviso
  primario dentro il giro non viene cancellato in
  silenzio (passo 452) — se il custode del giro e' muto e
  il fascio avvisi non viene calcolato perche' i compagni
  sono gia' completi, il primario presente prima del giro
  resta in riga accanto ai suoi compagni; il primario
  cambia solo se il custode dichiara o se il fascio
  calcolato lo sostituisce (anche con un'assenza
  dichiarata sulle finestre del giro); mai compagni
  mostrati senza il loro primario, mai un avviso
  inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 453

- Scenario `schermate_chiave` esteso (fronte 1): i
  compagni esito dentro il giro sono indipendenti dal
  primario (passo 453) — il ripristino dentro il giro
  calcola l'esito secondario breve e la nota di stantio
  dello storico con la loro funzione pura anche quando
  l'esito primario e' gia' presente (es. ripristinato
  all'apertura), con guardie separate per ogni compagno
  come all'apertura (passi 424/434/435); mai compagni
  tenuti in ostaggio dalla guardia sul primario, mai
  compagni inventati, e con sessione gia' toccata da un
  giro nessun compagno persistito resuscita (guardia 442).
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 454

- Scenario `schermate_chiave` esteso (fronte 1): i
  compagni avviso all'apertura sono indipendenti dal
  primario (passo 454) — il ripristino avvisi
  all'apertura calcola l'avviso secondario dello slot
  breve con la sua funzione pura anche quando l'avviso
  primario e' gia' presente, senza ritorno anticipato
  sul primario e con guardie separate per primario e
  compagno come nel ripristino esiti all'apertura
  (passi 434/435); mai compagni tenuti in ostaggio
  dalla guardia sul primario, mai avvisi duplicati o
  inventati, e con sessione gia' toccata da un giro
  nessun avviso persistito resuscita.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 455

- Scenario `schermate_chiave` esteso (fronte 1): i
  compagni esito all'apertura passano da un'unica
  scelta pura (passo 455) — il ripristino esiti
  all'apertura calcola l'esito secondario breve e la
  nota di stantio dello storico con la funzione
  compagni unica outcomeCompanionsAtOpen, speculare
  a quella degli avvisi del passo 454, con guardie
  separate per ogni compagno e primario assegnato
  solo se assente; mai due chiamate slegate che
  possono divergere, mai compagni duplicati o
  inventati, e con sessione gia' toccata da un giro
  nessun compagno persistito resuscita.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 456

- Scenario `schermate_chiave` esteso (fronte 1): il
  fascio esito all'apertura passa da un'unica scelta
  pura con un unico istante (passo 456) — il ripristino
  esiti all'apertura calcola primario, esito secondario
  breve e nota di stantio dello storico con la funzione
  fascio unica outcomeBundleAtOpen, che campiona un
  solo istante per tutte e tre le scelte; prima le due
  chiamate separate campionavano l'istante due volte e
  sul confine di stantio (7 giorni) potevano divergere;
  mai esiti duplicati o inventati, e con sessione gia'
  toccata da un giro nessun esito persistito resuscita.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 457

- Scenario `schermate_chiave` esteso (fronte 1): il
  fascio avviso all'apertura passa da un'unica scelta
  pura con un unico istante (passo 457) — il ripristino
  avvisi all'apertura calcola primario e avviso
  secondario dello slot breve con la funzione fascio
  unica noticeBundleAtOpen, che campiona un solo
  istante per entrambe le scelte; prima le due chiamate
  separate campionavano l'istante due volte e sul
  confine di stantio del record potevano divergere;
  mai avvisi duplicati o inventati, e con sessione gia'
  toccata da un giro nessun avviso persistito resuscita.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 458

- Scenario `schermate_chiave` esteso (fronte 1): il
  fascio esito dentro il giro passa da un'unica scelta
  pura con un unico istante (passo 458) — il ripristino
  esiti dentro il giro calcola primario, esito
  secondario breve e nota di stantio dello storico con
  la funzione fascio unica outcomeRestoreBundleInRound,
  che campiona un solo istante per tutte e tre le
  scelte; prima le due chiamate separate (fascio 442 e
  compagni 453) campionavano l'istante due volte e sul
  confine di stantio (7 giorni) potevano divergere;
  mai esiti duplicati o inventati, e con sessione gia'
  toccata da un giro nessun esito persistito resuscita.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 459

- Scenario `schermate_chiave` esteso (fronte 1): il
  fascio avvisi dentro il giro passa da un'unica scelta
  pura con un unico istante (passo 459) — il fascio
  avvisi dentro il giro calcola primario, avviso
  secondario breve e avviso storico etichettato con la
  funzione fascio unica noticeRestoreBundleInRound,
  che sceglie lo slot DENTRO la funzione pura e
  campiona un solo istante per tutte e tre le scelte;
  prima il ViewModel sceglieva tra due chiamate
  separate (451 nei giri storici, 450 nei giri brevi),
  ognuna col suo istante campionato nel ramo; mai
  avvisi duplicati o inventati, e con sessione gia'
  toccata da un giro nessun avviso persistito resuscita.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 460

- Scenario `schermate_chiave` esteso (fronte 1): il
  fascio testi fallimenti passa da un'unica scelta
  pura con un unico istante (passo 460) — la riga
  grezzi calcola conteggi, diagnosi di ricorrenza,
  eta' dell'ultimo fallimento e testo di provenienza
  con la funzione fascio unica failureTextsFresh,
  che campiona un solo istante per tutte e quattro
  le scelte; prima la composizione chiamava le
  quattro funzioni con quattro istanti campionati
  separatamente e sul confine di stantio (7 giorni)
  i testi potevano divergere nella stessa riga; mai
  testi duplicati o inventati, e il testo di
  provenienza entra nel fascio solo per uno storico
  ripristinato.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 461

- Scenario `schermate_chiave` esteso (fronte 1): avviso
  e candidato di ripresa dello stesso parziale passano
  da un'unica scelta con un unico istante (passo 461)
  — la funzione fascio unica noticeAndCandidateFor
  del custode calcola l'avviso (passo 421) prima del
  candidato (passo 420) campionando un solo istante;
  prima runRawRound chiamava le due funzioni con due
  istanti campionati in punti diversi del giro e sul
  confine di stantio (7 giorni) le due decisioni
  potevano divergere (avviso riprendibile con
  candidato scartato, o avviso di scarto con candidato
  valido); mai valori duplicati o inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 462

- Scenario `schermate_chiave` esteso (fronte 1): tutte
  le decisioni di ripresa del giro condividono un unico
  istante del giro (passo 462) — runRawRound campiona
  roundNowEpochMillis una sola volta e lo passa sia al
  fascio custode noticeAndCandidateFor (passo 461) sia
  al fascio avvisi dentro il giro
  noticeRestoreBundleInRound (passo 459); prima il
  fascio avvisi campionava un secondo
  System.currentTimeMillis() nel suo ramo e sul confine
  di stantio (7 giorni) le due decisioni potevano
  divergere sullo stesso parziale nella stessa riga
  (candidato valido con avvisi dichiarati stantii, o
  candidato scartato con avvisi freschi); mai valori
  duplicati o inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 463

- Scenario `schermate_chiave` esteso (fronte 1): il
  ripristino dentro il giro usa lo stesso istante unico
  del giro (passo 463) — runRawRound campiona
  roundNowEpochMillis in testa, prima di
  ensureRawResumeRestored, e lo passa al ripristino
  in-giro, che lo usa sia per il fascio esiti
  outcomeRestoreBundleInRound (passo 458) sia per
  restoreFrom del custode; prima il ripristino
  campionava due istanti propri, prima ancora
  dell'istante del giro del passo 462, e sul confine
  di stantio (7 giorni) poteva divergere dalle altre
  decisioni di ripresa dello stesso giro (custode
  ripristinato fresco con esito dichiarato stantio, o
  custode rifiutato con esito mostrato fresco); mai
  valori duplicati o inventati.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 464

- Scenario `schermate_chiave` esteso (fronte 1): i
  ripristini all'apertura usano lo stesso istante unico
  dell'apertura (passo 464) — refresh campiona
  openNowEpochMillis una sola volta e lo passa sia a
  ensureRawResumeOutcomeRestoredAtOpen (fascio esiti
  outcomeBundleAtOpen, passo 456) sia a
  ensureRawResumeNoticeRestoredAtOpen (fascio avvisi
  noticeBundleAtOpen, passo 457); prima i due ripristini
  campionavano due istanti propri e sul confine di
  stantio (7 giorni) potevano divergere nella stessa
  schermata (esito fresco con avviso stantio, o
  viceversa).
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 465

- Scenario `schermate_chiave` esteso (fronte 1): anche il
  fascio testi fallimenti all'apertura usa lo stesso
  istante unico dell'apertura (passo 465) — refresh passa
  openNowEpochMillis anche a failureTextsFresh (passo 460)
  nella composizione di ghRawText, lo stesso istante dei
  ripristini esiti (456) e avvisi (457) del passo 464;
  prima il fascio fallimenti campionava un terzo istante
  proprio e sul confine di stantio (7 giorni) la stessa
  riga poteva mostrare esito/avviso dichiarati stantii
  con testi fallimenti freschi, o viceversa.
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto al passo 466

- Scenario `schermate_chiave` esteso (fronte 1): i record
  persistiti del giro portano lo stesso istante unico del
  giro (passo 466) — il chiamante campiona
  roundNowEpochMillis una sola volta prima del giro e lo
  passa a runRawRound (decisioni in-giro e record esito
  via serializeOutcome), a recordRawResume (record di
  ripresa via exportRecord) e a recordRawRoundTrip
  (storico fallimenti via recordFailure); prima i tre
  record dello stesso giro portavano tre istanti
  campionati separatamente e sul confine di stantio
  (7 giorni) potevano divergere al ripristino (ripresa
  fresca con esito stantio, o viceversa).
  Scenari (11), artefatti schermate chiave (7) e regressioni
  da campo (3) invariati.

## Aggiunto ai passi 467-470

- Scenario `schermate_chiave` esteso: dashboard Home a sezioni (467), freschezza solo a LED e navigazione per data (468), barra inferiore fluttuante stile EVO 2.0 (469) — tre chiusure da collaudo reale che non avevano asserzioni nel piano — e stato fetcher in Evoluzione con l'ultima lettura grezzi reale o freschezza dichiarata non presunta (470, `statusTextWithLastRaw` da `latestFetchedAtIso`).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 471

- Scenario `analisi_mattino` aggiornato alla realta' dopo la Home dashboard (467): l'analisi tecnica NON e' piu' una card in Home (la dashboard non mostra paragrafi di analisi) ma il dettaglio consultabile in Evoluzione, card «ANALISI TECNICA» (passo 471, MorningDetailLogic su buildMorningAnalysis); senza dati locali il dettaglio dichiara in una riga breve che l'analisi non e' calcolabile, mai un verdetto inventato.
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 472

- Scenario `schermate_chiave` esteso (fronte 3): alimentazione del widget anche dalla Home dashboard (passo 472, WidgetDashboardFeedLogic) — passi solo dalla dashboard di oggi con LED verde; LED rosso (dato fermo o mai arrivato) o dashboard di un altro giorno = widget non alimentato da questa via; split cardio/quotidiani solo se le due righe sommano al totale.
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto ai passi 473-474

- Passo 473 (rifinitura da collaudo): barra fluttuante globale in ogni schermata, piu' bassa (6dp), alpha 0,90, margini 28dp; ricerca Open Food Facts automatica con lista selezionabile ordinata e stati onesti (rete != non trovato).
- Passo 474: scenario `schermate_chiave` esteso con le asserzioni 473 (barra globale rifinita + lista OFF) e 474 (distanza inferiore del contenitore, floatingBarContainerClearanceDp 96dp: ultima riga raggiungibile in ogni schermata, barra overlay fuori dalla distanza).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 475

- Checklist di verifica remota delle novita' 784-791 (RemoteNoveltiesChecklistLogic, ui/prove): 9 voci preparate per la prossima sessione remota concordata sul S25 — per ciascuna release, cosa guardare a vista e risultato atteso. Stato onesto per costruzione: una voce risulta verificata solo se il suo id viene dichiarato esplicitamente dopo la vista reale (ignoti e duplicati rifiutati conteggiati); con zero dichiarazioni, verificate = 0 e tutte le voci restano NON provate.
- Scenario `schermate_chiave` esteso con l'asserzione 475 (checklist remota preparata, mai presunta verificata).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 476

- Checklist di verifica remota ora CONSULTABILE IN APP (RemoteNoveltiesScreen + RemoteNoveltiesViewModel, voce «Checklist verifica remota» in Altro): prima del passo 476 la checklist del passo 475 era solo logica pura senza schermata. Le dichiarazioni di vista reale si salvano in locale (SharedPreferences evo4_prove, chiave remote_novelties) con serialize/parse canonici in ordine checklist: id ignoti e duplicati scartati, roundtrip stabile provato su host; senza dichiarazioni lo stato resta 0 verificate, tutte NON provate.
- Scenario `schermate_chiave` esteso con l'asserzione 476 (checklist remota in app, dichiarazioni persistite, mai verificate dalla sola apertura).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 477

- Rifinitura barra 2 da collaudo (la 473 era troppo stretta e bassa): margini laterali 14dp, spazio sotto 12dp, alpha 0,90 invariata; a 390dp le 5 voci entrano intere senza scorrimento.
- Ricerca alimenti nel modulo «Aggiungi voce al pasto» del Diario (DiarioFoodSearchLogic + DiarioViewModel.searchItemFood): stessa ricerca della chat alimenti (database integrato/storico prima, Open Food Facts automatico poi, stesso fetcher condiviso in MainActivity), lista selezionabile, compilazione campi scalata sulla quantita' scritta, stati onesti (rete != non trovato).
- Scenario `schermate_chiave` esteso con le asserzioni 477 (barra allungata/risollevata; ricerca nel Diario).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 478

- Checklist di verifica remota ESTESA alle novita' 793-794 (RemoteNoveltiesChecklistLogic): da 9 a 12 voci — NOV-793-CHECKLIST (checklist consultabile in app, dichiarazioni persistite), NOV-794-BARRA2 (barra allungata/risollevata, 5 voci intere senza scorrimento), NOV-794-DIARIO (ricerca alimenti nel modulo del Diario). Le dichiarazioni gia' salvate per le voci 784-791 restano valide (parse canonico in ordine checklist); le nuove voci partono NON verificate, mai presunte.
- Scenario `schermate_chiave` esteso con l'asserzione 478 (checklist 784-794, 12 voci, dichiarazioni legacy valide).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 479

- Tasto «Aggiorna» per entrambi i canali in Evoluzione (ManualRefreshLogic, decisione Nicola 2026-12-24 08:01): un solo comando — rilettura immediata Health Connect sul telefono + stato onesto del segnalino server on-demand per Google Health e Zepp (contratto payload in ManualRefreshLogic.signalPayload). Finche' il segnalino lato backend non e' attivo (lavoro delle linee fetcher Google e ponte Zepp), lo stato dichiara NOT_CONFIGURED: richiesta server NON registrata, mai il contrario. «Aggiornato» solo con prova: giro grezzi reale con istante posteriore alla richiesta letto in app (isUpdated). Cadenza automatica esistente invariata.
- Scenario `schermate_chiave` esteso con l'asserzione 479 (tasto Aggiorna, stati onesti, mai «aggiornato» alla sola pressione).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 480

- Riga «Aggiorna» in Home (HomeRefreshBarLogic, forma dettata da Nicola il 2026-12-24 08:07-08:08): sostituisce la vecchia striscia «Sync non collegata · dati locali sul telefono» nella stessa posizione in alto; riga a tutta larghezza alta 44dp, tutta cliccabile, stesso comando manuale per entrambi i canali del passo 479; dentro «Zepp» e «Health» separate da una barra verticale corta (meta' altezza); contorno VERDE/GIALLO/ROSSO dalla sintesi dei due stati canale, derivati dai LED delle sezioni dashboard (Zepp = CORPO, Health = ATTIVITA'/SALUTE/SONNO). Distintivi con colori e scritte dei due servizi: le icone originali delle app non sono asset del progetto.
- Checklist di verifica remota estesa alla novita' 797 (NOV-797-AGGIORNA): 13 voci, intervallo 784-797; le dichiarazioni salvate per le voci precedenti restano valide (parse canonico in ordine checklist), la nuova voce parte NON verificata.
- Scenario `schermate_chiave` esteso con le asserzioni 480 (riga Aggiorna in Home; checklist 797).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 481

- Checklist di verifica remota estesa alla novita' 798 (NOV-798-AGGIORNA-HOME: riga Aggiorna in Home al posto della striscia sync, Zepp | Health con barretta corta, contorno verde/giallo/rosso dai LED dei canali, tocco = aggiornamento manuale di entrambi i canali; distintivi testuali, icone originali non asset del progetto): 14 voci, intervallo 784-798; le dichiarazioni salvate per le voci precedenti restano valide (parse canonico in ordine checklist), la nuova voce parte NON verificata.
- Scenario `schermate_chiave` esteso con l'asserzione 481 (checklist 798, dichiarazioni legacy valide).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 482

- Checklist di verifica remota estesa alla novita' 799 (NOV-799-ESTENSIONE: la checklist stessa raggiunge 15 voci, intervallo 784-799, cosi' la prossima sessione remota concordata copre anche la release 799): le dichiarazioni salvate per le voci precedenti restano valide (parse canonico in ordine checklist), la nuova voce parte NON verificata.
- Scenario `schermate_chiave` esteso con l'asserzione 482 (checklist 799, dichiarazioni legacy valide).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 483

- Correzione chat alimenti nel Diario (collaudo reale 2026-12-24 08:39): FoodChatLoadLogic — lo stato iniziale del FoodChatViewModel si pubblica SUBITO dai dati gia' sul telefono, prima della sync storica paginata; la sync aggiorna la card senza nasconderla, un suo errore lascia lo stato pubblicato con dichiarazione onesta. La card chat compare sempre all'apertura del Diario.
- Checklist di verifica remota estesa alla novita' 801 (NOV-801-CHAT-DIARIO): 16 voci, intervallo 784-801; le dichiarazioni salvate per le voci precedenti restano valide (parse canonico in ordine checklist), la nuova voce parte NON verificata.
- Scenario `schermate_chiave` esteso con le asserzioni 483 (chat Diario subito visibile; checklist 801, dichiarazioni legacy valide).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 484

- Nuovo layout Diario (mockup approvato «04-Diario-EVO4.png»): riepilogo pasti a SEI slot in ordine fisso (Colazione, Postworkout, Pranzo, Spuntino, Cena, Prenanna) con somme per pasto e TOTALE GIORNATA; una sola azione in alto («+ Aggiungi pasto») che apre Chat (pasto riconosciuto dal testo, es. «postworkout 50g farina avena», quantita' scritta mai richiesta una seconda volta, nessun blocco informativo iniziale — fonti sotto «Database e fonti ›», ingressi Testo/Fotocamera/Foto-screen via OCR) e Lista pasti (per pasto: Manuale con ricerca 477, Codice a barre, Chat col pasto fissato).
- Checklist di verifica remota estesa alla novita' 802 (NOV-802-DIARIO6): 17 voci, intervallo 784-802; le dichiarazioni salvate per le voci precedenti restano valide (parse canonico in ordine checklist), la nuova voce parte NON verificata.
- Scenario `schermate_chiave` esteso con le asserzioni 484 (layout Diario 6 pasti; checklist 802, dichiarazioni legacy valide).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 485

- Correzioni Diario da collaudo 802: ingressi della chat alimenti a UN TAP (Fotocamera = cattura di sistema immediata con OCR che entra da solo nell'analisi chat; Foto / screen = selettore immagini immediato con lo stesso passaggio; Microfono = dettatura vocale di sistema in italiano, testo nel campo modificabile, indisponibilita' dichiarata onestamente); scanner barcode reale (Google Code Scanner) che si apre al primo tap e avvia subito la ricerca locale col codice letto.
- Checklist di verifica remota estesa alla novita' 804 (NOV-804-DIARIO-INPUT): 18 voci, intervallo 784-804; le dichiarazioni salvate per le voci precedenti restano valide (parse canonico in ordine checklist), la nuova voce parte NON verificata.
- Scenario `schermate_chiave` esteso con le asserzioni 485 (ingressi chat a un tap + OCR in analisi; scanner barcode a un tap; checklist 804, dichiarazioni legacy valide).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.

## Aggiunto al passo 486

- Micro-correzione da verifica remota (2026-12-24 10:26, build 802): nel riepilogo pasti del Diario la scritta «rimuovi pasto» compare solo per i pasti con almeno una voce (MealSlotSummary.canRemoveMeal); pasti esistenti ma vuoti e slot mai creati non la mostrano.
- Scenario `schermate_chiave` esteso con l'asserzione 486 (rimuovi pasto solo con voci).
  Scenari (11), artefatti schermate chiave (7) e regressioni da campo (3) invariati.
