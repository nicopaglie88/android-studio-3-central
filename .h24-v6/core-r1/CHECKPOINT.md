# H24 V6 · seguito eab4da9
Ramo isolato; nessun invio GitHub Actions, rollout, cambio produzione, Work, timer o spesa. Gmail TEST, Slack sospeso, MG3 in pausa.

| Progetto e incarico proposto | Rev | Priorità | Workflow candidato / evidenza | Decisione |
|---|---:|---|---|---|
| EVOLUZIONE · EVO2-104-SYNC-DIAG-OFFLINE | 1 | principale (3), substep di SYNC-ROOT-CAUSE rev 3 | 444966903, ramo corrente, Diagnose Zepp and Fitbit build 104, sintesi JSON + commit/run | manca PROSEGUI con task/rev esatti |
| EVOLUZIONE · EVO2-104-UPDATE-COMPONENT-OFFLINE | 1 | riserva indipendente (20), substep di UPDATE-CHANNEL-QA rev 3 | 444966903, ramo corrente, Verify the offline update contract, fixture JVM + commit/run | manca PROSEGUI con task/rev esatti |
| CONTROLLO_H24 | — | invariato, solo offline | nessun mapping compatibile approvato su questo workflow | non prestare l’autorizzazione EV |
| MG3_DASHBOARD | — | pausa invariata | nessun dispatch | non rimuovere pausa |

La priorità è confermata dalla [Chat Madre](https://chatgpt.com/g/g-p-6b15673c452c8191b02b3b8011158a2c-progetti-automatizzati/c/6b13ba84-4714-83ed-a1a5-1de6f0f574a0) e dal [riscontro sul difetto](https://github.com/nicopaglie88/android-studio-3-central/issues/8#issuecomment-7490120260); non sono decisioni PROSEGUI sui due nuovi substep. Nessuna chiusura del lavoro principale sulla sola diagnosi o fixture. Il workflow su main copre la sola riserva precedente; il ramo propone la variante. Verificare ID, schema di input e versione effettivamente eseguita prima di autorizzare il ramo. 

## Diagnosi eseguibile
TZ=Europe/Rome node diagnosis/run.mjs <archivio-104-R2> controlla hash archivio, file ed estratto; CI usa lo stesso estratto byte-per-byte, fissato al commit. diagnosis/report-local.json: il refresh generico mostra «Dati aggiornati» con zero misure dopo una rilettura riuscita. Esito riprodotto sul sorgente PWA archiviato, non sul dispositivo. I controlli sintetici Zepp/Health Connect con risposta vuota non riproducono un guasto di trasporto; ipotesi e controlli WebView, permessi, orari e provenienza sono distinti nel rapporto. Nessuna nuova APK; la riserva non prova download/installazione Android.

## Collegamento privato e gates
1. Con mandato nominativo, salvare versioni deployate, settings di script, cron, schema D1, autorizzazioni e manifest, mai i valori segreti. Verificare assenza dello schema V6 candidato e di claim aperti. Riconciliare nuove differenze.
2. In isolamento installare il candidato con i gate giù, provare binding privato verso entrypoint nominato e la stessa D1; nessuna route o cron nuovo. Integrare fromExistingCoreCron dopo Sentinella e preservare il flusso vigente. Verificare rollback sulla copia. Prima promozione solo dopo il collaudo.
3. Verificare disponibilità Actions inclusa, blocco spesa zero, token, policy/revisioni/pausa/manual_only e PROSEGUI esatti nel registro. Approvare una sola finestra R1 limitata. Esecutore rilegge D1 alla partenza. Una pausa dopo il submit blocca nuove partenze; verificare o fermare sul provider un run già accettato secondo mandato, senza dichiararlo fermo prima della conferma.
4. Collaudo complessivo: chiusura e indicazione del successore per dipendenza nello stesso batch. Prova del passaggio = causa completion:<claim>, run nativo, revisione e timestamp dopo la chiusura. Per tutti gli avvii conservare URL run, tupla/revisione, commit, esito effettivo, sintesi e prova del passaggio, se avvenuto. Il gate H24 richiede tre passaggi consecutivi tra quattro incarichi reali, più parallelismo compatibile, stop, recupero, deduplica. Non inventare lavori o autorizzazioni.
5. Plafond default una esecuzione per progetto. Una seconda lettura sullo stesso progetto richiede cap esplicito 2 e due scope offline separati attualmente fissi. Mai con writer, doppio claim o revisione mutabile; il cap complessivo resta indipendente. La rimozione della concurrency globale sul ramo evita cancellazioni di job in attesa; l'esclusione è atomica in D1.

## Rollback
Disarmare runtime D1 e gate GitHub, disabilitare hook CORE; riconciliare incertezze senza replay. Consultare GitHub e, con mandato, arrestare soltanto i run del pilota. Poi ripristinare per primi CORE e poi esecutore alle versioni baseline osservate in connection-plan.json (o nuove baseline se preflight mutato); verificare versioni al 100%, binding effettivi, cron/route e assenza di nuovi run. rollback.sql resta bloccato se armed oppure con claim V6 aperti; ricrea il lock R1 conservando storia e metadati V6. Nessun downgrade distruttivo e nessun ripristino del database sovrascrivendo dati.
