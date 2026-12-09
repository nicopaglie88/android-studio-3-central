# Workflow → CORE: chiusura esatta e ACK unico TEST

Il watcher risolve dall'intent già autenticato il solo claim. Rilegge il provider e usa versione e istanza esatte, intervallo nativo, digest ricalcolato e prova di merito legata alla ricetta. Nella stessa transazione il writer associa la prova, chiude il dispatch storico e conferma il watch; proietta ready+segnale soltanto se policy, fonte, revisione, decisione, checkpoint, capacità e permessi rimangono validi. Un segnale non è l'avvio del successore. `return_before` è ora fissato nell'intent e non può essere esteso dal watcher. L'errore del provider non viene trattato come prova valida; serve riconciliazione separata. Il risultato storico dopo pausa non genera nuovi lavori.

Sei casi del coordinatore superati nell'harness JS. D1 effettivo TEST: chiusura esatta, pausa e supersessione retroattive mantengono lo storico senza segnale, versione discordante e oltre finestra fanno rollback, replay 0 righe; namespace temporaneo wf3p_ rimosso e rilettura zero. Le tabelle sorgenti di questa verifica sono fixture: non è un avvio provider o di progetto. I port di rilettura autenticata, versione, prova per ricetta e consumo del segnale non sono distribuiti. Integrazione e collaudo operativo restano intatti, production invariata.

| Caso | Dispatch | Ready | Segnale |
|---|---|---|---|
| good | completed | verified | pending |
| late | uncertain | candidate | assente |
| paused | completed | candidate | suppressed |
| superseded | completed | candidate | suppressed |
| wrongVersion | uncertain | candidate | assente |
