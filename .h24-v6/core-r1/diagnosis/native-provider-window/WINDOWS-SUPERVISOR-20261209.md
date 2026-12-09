# PC Nicola: continuità del servizio, candidato isolato

Verifica in sola lettura del servizio R7 già presente. Hash client osservato A1A28CF3BF1980AFFC911618D97E5B119D8A0274726B9028A70E097909CB48EE, wrapper EXE 9C9C5484E5DCCBAF209D06A675608A64A39EDF923D386C629A8FEB157346B26C. Il wrapper sorgente apre un solo processo in OnStart e attende al massimo 45 secondi, senza riaprire in seguito; il client consuma una sola lease TEST e il provisioning cifrato scade entro 30 minuti. Il servizio può quindi risultare Running senza ricevere altri lavori. Non è lecito rendere permanente il vecchio provisioning togliendone la scadenza.

Il supervisore candidato affida riconciliazione e claim allo stesso ledger autorevole; dopo riavvio può prendere un lavoro solo dopo lettura autenticata idle. Il confine di esecuzione richiede esatta lease, autorizzazione, policy, budget e fence registrati; ricontrollo prima della ricetta locale, mai comandi arrivati in coda. Risultato utile solo se il broker attesta lo stesso ID, fence, SHA e riferimento. Su timeout, stop o risultato incerto, nessun reinvio cieco. `wait` sarà un'attesa limitata del trasporto o backoff interno del servizio, non un nuovo timer per i progetti.

10 test eseguiti da Node su PC Nicola, senza file o impostazioni cambiati, rete, installazione o servizio nuovo. I port del broker sono fixture; non costituiscono un avvio dal CORE né un riavvio Windows. Prima di armarlo occorrono adapter broker stampati a schema R1, approvazione/configurazione separata e ruotabile per account servizio, arresto verificato e ricette locali ristrette. Non cambiare servizio, chiavi o progetto stabile in base al solo esito di questi test.

```text
✔ distinct turns rediscover idle and process a new lease without recycling the supervisor (1.8948ms)
✔ unknown after crash is reconciliation only, never takes the next job (0.5573ms)
✔ lost lease reply is uncertain; a non-authoritative idle never permits a new receive (0.341ms)
✔ paused, stale or mismatched authorization never crosses the effect boundary (0.5005ms)
✔ pause during barrier and lost enter reply never invoke the recipe (1.3823ms)
✔ only an exact verified close returns verified (0.7189ms)
✔ supervisor survives an empty queue, processes a later job, then stops without a new receive (0.3904ms)
✔ stopped broker or cancellation never acquires work (0.1218ms)
✔ broker control data cannot pass arbitrary fields into local recipes (0.2732ms)
✔ a different artifact locator cannot acknowledge a result (0.3264ms)
ℹ tests 10
ℹ suites 0
ℹ pass 10
ℹ fail 0
ℹ cancelled 0
ℹ skipped 0
ℹ todo 0
ℹ duration_ms 14.3178
```

## Guardie R1 aggiuntive, provate sul PC

Quattro regressioni riprodotte sulla base d6051d7 e corrette: lease non autorevole, decisione discordante, cancellazione intervenuta alla barriera, campi del risultato non ammessi oltre il confine del broker. Ora fonte, chiave richiesta e decisione sono correlate prima e dopo l'ingresso; lo stop evita nuove chiamate dopo l'ingresso e il ritorno espone soltanto riferimento e digest. Lo stato incerto resta da riconciliare: non si ripete la ricetta.

Node su PC Nicola: 14/14 PASS dopo 4 FAIL attesi sulla base. Nessuna modifica al servizio Windows o al broker. Il client storico usa `/next` e `/result` e non ha un endpoint R1 di ingresso distinto: collegarlo a questa interfaccia sarebbe un falso collaudo.

## Interruzione di processo reale su Windows

`node --test windows-supervisor-crash.test.cjs` provato su PC Nicola, Node 24.23.0: PASS. Il test usa tre distinti processi Node e IPC su stdin/stdout, SQLite del broker mantenuto nel processo padre. Il primo figlio viene realmente terminato dopo la registrazione di un effetto e prima di ricevere il risultato; il riavvio può soltanto riconciliare. Dopo conferma del digest da parte del broker fixture, il terzo processo esegue il secondo lavoro; esattamente un effetto per ciascuna chiave. Non prova riavvio del PC, persistenza D1 o operatività del servizio installato e non conta come lavoro reale. Nessuna scrittura locale, porta esposta, installazione o modifica Windows.

Readback D1: TEST contiene il broker R7 storico e non le tabelle R1 con i loro nomi standard. In produzione esistono `h24_ready_step_v1` e `h24_step_dispatch_v1` senza fence Windows, ma nessuna riga della vista ready rispetta policy attiva e revisione corrente al controllo. Non usare il database di produzione per questa prova. Collegamento necessario: inbox autorevole R1, adapter minimo con fence/test e route privata autenticata; mantenere distinti reserved, entered, provider receipt e verified.
