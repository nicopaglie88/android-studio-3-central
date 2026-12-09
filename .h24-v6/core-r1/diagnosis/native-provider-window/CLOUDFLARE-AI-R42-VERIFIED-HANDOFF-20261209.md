# R42 · Passaggio AI → verifica → successore nativo in TEST

Un unico seed manuale ha avviato un vero incarico tecnico di audit: estrarre e attestare gli orari reali di accettazione e di esito provider di R40. Il Batch privato si è concluso con un artefatto verificato sul contenuto e riletto dal provider. Il D1 TEST ha chiuso il claim e scritto il segnale durevole nella stessa transazione. Una seconda Workflow è stata riservata e avviata dal callback autentico, non dall'operatore o dal timer, e ha prodotto un secondo artefatto dopo aver ricalcolato il digest e verificato il divario storico di 13.947 ms.

## Prove

- Evento terminale provider: 04:08:27.866 UTC. Ingresso nello step successivo: 04:08:47.721 UTC. **19.855 ms** tra evento e secondo step; nessuna attesa della supervisione a 30 minuti. Due lavori tecnici, un passaggio automatico, una sola inferenza, un segnale ACK, nessun duplicato osservato.
- SHA-256 Byte Batch: `538739f7d4ff5ca502dccee800c77b38fb331ac02d33bf0841b8d35d43ce0192`. SHA-256 secondo prodotto: `72e140430cd7ed95c60ba3535af836a1e46a894c333b4c3c3e54181caf1a5eb9`. Script indipendente ricalcola entrambi e incrocia riferimenti, grafi, attempt e campi del registro; il readback REST del provider coincide col primo hash. SHA-256 JSON delle prove: `994d1a328e52796119843296f456fe8253880f71180b969f7e63089512640441`.
- Grafi e release fissati prima del seed e letti sulle istanze concluse; evento di coda correlato all'ID nativo; l'orario d'inizio attesta il wrapper, non l'inferenza. Due Workflow, nessun endpoint pubblico, associati a D1 TEST EU e a un solo consumer. La risposta di questo run aveva la variante testuale; il confronto fra oggetto e testo R41 è stato verificato localmente col vero artefatto R40, senza replay. Il Batch ha consumato 8,006364 neuroni sul Free (131 input, 62 output); nessun acquisto o piano cambiato.

Rollback/test: subscription disarmata, consumer scollegato, D1, due Workflow, Worker, coda e subscription rimossi e riletti 404. Il sorgente archiviato del laboratorio ha il nonce redatto; non lo si deve ridistribuire né ripetere lo stesso incarico. Il pacchetto facilita verifica e ricostruzione delle prove, non deploy.

**Perimetro:** è una prova end-to-end del ritorno cloud AI e di un successore tecnico, indipendente da PC Nicola. Non è la catena produttiva di quattro incarichi Chat Madre, né una prova di spegnimento fisico del PC, né installazione o riavvio del servizio Windows permanente. Non muta mandati, revisioni, spese, URL applicativi o la supervisione esistente.
