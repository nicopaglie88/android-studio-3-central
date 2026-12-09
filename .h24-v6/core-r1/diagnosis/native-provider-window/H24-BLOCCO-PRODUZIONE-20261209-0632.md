# H24 · punto di blocco in produzione · 9 dicembre, ore 06:32 CET
Verifica in sola lettura su mandato Nico Sentinel_0d74e44c01e481919030e209550a7544. Nessuna chiamata di avvio, modifica di policy, timer, code, Worker o credenziali.

| Confine | Riscontro live |
|---|---|
| Chat Madre → inbox CORE | Il cron tecnico ogni 5 minuti aggiorna il registro e legge GitHub. Scansione delle 06:30: EVOLUZIONE e MG3 ok_200; CONTROLLO_H24 ok_304 e manual_only. Le revisioni attuali di R6, isolamento R7 e MG3 rev23 sono entrate e hanno decisione verificata. |
| CORE → partenza autonoma | CORE `8d718471-12d5-4fb7-b097-a7150f146b6a` (100%). Binding privato presente, `V6_PROD_START_MODE=disabled`. Il cron esegue scansione e acquisizione, non assegna il successore. Il binding punta solo all'entrypoint di collegamento. |
| Esecutore produttivo | Release `eeeb74fb-88c7-4f9d-bf54-71972a237bb0` (100%). Nel codice distribuito, modulo production-link, `dispatchStatus()` restituisce sempre `accepted:false, code:'disabled'`; l'entrypoint `dispatch()` chiama questa funzione senza un ramo di esecuzione. Impostare una variabile su enabled non creerebbe un esecutore. |
| Ritorno → incarico successivo | Coda eventi di produzione: 0 producer e 0 consumer; la coda collegata 1/1 è TEST. Vecchia subscription AI lab disarmata, vecchio outbox supervisione in modalità test. Non c'è un ritorno nativo collegato alla coda reale. |
| Esecuzioni attestate | R6 EVOLUZIONE e MG3 rev23 concluse con origine manuale; isolamento R7 EVOLUZIONE concluso tramite turno schedulato. Nessun evento terminale ha avviato queste tre lavorazioni. Zero claim aperti; nessun candidato pronto in quel momento. La vecchia voce MG3 H24-WAKE-05 è un test storico, non un incarico nuovo. |

## Secondo difetto: vista di audit parziale
La vista `h24_handoff_audit_v1` segnala NO_REGISTERED_DISPATCH sugli stessi tre casi perché legge soltanto `h24_handoff_dispatch`. Le tre esecuzioni concluse e le loro prove sono in `h24_step_dispatch_v1`. Non copiare le righe nel registro storico: la vista va conciliata con R1, senza rendere una scansione o un claim prova di esecuzione. Questo difetto di visibilità non è la causa del rifiuto all'avvio.

## Prossimo intervento, non eseguito
1. Preparare una sola corsia privata end-to-end con un esecutore autorizzato reale e un ritorno nativo. Verificare quota inclusa e capacità per il lavoro scelto, con prove, rollback, gestione di pausa e risposte incerte.
2. Integrare prima quella corsia con il contratto R1 su versione isolata, non attivando quella produttiva oggi. Il proof [R42](https://github.com/nicopaglie88/android-studio-3-central/commit/dfad05a4b66568c7f1a3cdd8fe85b318ad3836b2) attesta un solo passaggio AI tra due incarichi tecnici in TEST. Il proof [R32](https://github.com/nicopaglie88/android-studio-3-central/commit/bd0a944ed6bbb20261b441fc9338047a44533b2b) attesta tre passaggi deterministici in TEST. Non si sommano e non dimostrano l'esecuzione di quattro incarichi Chat Madre nella coda reale. Un runner Windows permanente è un gate separato.
3. Solo dopo esiti positivi e autorizzazioni pertinenti, verificare quattro incarichi canonici effettivi e tre passaggi consecutivi in automatico. Non cambiare frequenza del timer per mascherare l'assenza del dispatch e del ritorno. Correggere la vista di audit separatamente, distinguendo origini.
