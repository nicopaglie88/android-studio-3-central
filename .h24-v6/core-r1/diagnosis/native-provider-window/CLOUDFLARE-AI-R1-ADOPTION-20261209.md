# Adozione atomica del ritorno AI nel ledger R1 TEST

## Riscontro e correzione

R35 teneva prova e avvio successivo separati: una caduta tra commit e segnale poteva lasciare il prodotto verificato senza un segnale recuperabile. Nel candidato R37 una sola transazione D1 collega l'artefatto già convalidato al **claim esistente** e inserisce un segnale durevole, senza una nuova coda di lavoro. Il segnale contiene soltanto un riferimento verificato. Il readback del DDL di produzione, in sola lettura, ha mostrato una guardia su started_at/exec_ref: la fixture finale usa il DDL reale di quella tabella e il ritorno terminale non inventa un avvio. Il pin è immutabile e da risolvere nel catalogo/registro, mai dal messaggio o dal modello.

Il trigger preserva l'avvio e il riferimento nativo già registrati; prova equivoca, fence errato e riferimento di altro esecutore annullano l'intera scrittura. Il terminale negativo autenticato marca failed e non verified, non innesca un dipendente. Una pausa o revisione nuova permette chiusura storica del lavoro già partito ma non un segnale di avvio. Se la pausa arriva tra chiusura e controllo, il segnale durevole rimane, la vista non lo rende candidabile. A valle, lo stesso dispatcher CORE deve ripetere tutte le guardie e confermare la presa in carico con fencing atomico. La vista è informativa, non autorizza e non attiva alcun esecutore.

## Avvio comprovabile: non confondere i due livelli

La [specifica degli eventi Workers AI](https://developers.cloudflare.com/queues/event-subscriptions/events-schemas/#workers-ai) elenca coda, successo e fallimento; l'evento terminale non fornisce qui un orario di inizio dell'inferenza. R38 confronta il readback indipendente dell'istanza Workflow, la release, la singola attempt e la ricevuta Batch persistita; può attestare soltanto l'avvio **del wrapper**, seguito dall'accettazione del provider. Non scrive automaticamente started_at e non misura quando partono i token. Prima dell'integrazione definire e registrare separatamente il tentativo nativo del wrapper, quello ammesso dalla barriera e lo stato provider queued/running. Un callback senza ricevuta conosciuta né prova di avvio resta da riconciliare, non da rilanciare.

## Verifica

Nove test Node/SQLite locali, compresa la rilettura della prova nativa R35 archiviata; questa rilettura non riesegue il lavoro né ne promuove il merito. Sette scenari D1 TEST in UE con schema R1 esatto del dispatch: prova unica, replay identico, prova diversa in conflitto, pausa, revisione superata, errore terminale, fence sbagliato, altro esecutore, riferimento/avvio mancante. Il readback è stato ripetuto in una chiamata indipendente: il segnale resta 1 anche dopo la pausa, vista di recupero passa da 1 a 0 e zero dispatch da callback. Nessun servizio, inferenza o coda creato da questa prova. Il DB temporaneo è stato rimosso e riletto 404. I dati D1 sono fixture, non incarichi produttivi.

Rollback: non adottare questi file nella configurazione; nessuna modifica in main o in produzione. Prossimo gate: portare un wrapper TEST nominato e versionato a una ricevuta reale e usare il dispatcher comune solo dopo prova apprezzabile e guardie esatte. Non riaprire i piloti R33–R35.
