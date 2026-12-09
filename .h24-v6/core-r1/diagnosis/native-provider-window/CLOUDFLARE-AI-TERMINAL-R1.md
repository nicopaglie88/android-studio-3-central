# Workers AI → R1: adattatore di verifica TEST, non distribuito

Il ricevitore originale del laboratorio verificava una sola richiesta già nota. Il nuovo adattatore TEST separa autenticità della consegna, rilettura nativa, merito e chiusura:
- Solo coda privata delimitata, account, subscription, schema e modello attesi; nessun handler HTTP, invio AI o dispatch nel modulo.
- Dal messaggio usa l'ID nativo esclusivamente per la rilettura privata. Accetta una sola risposta coerente e recupera un eventuale ACK perso solo con una correlazione opaca esatta, univoca, già entrata e non attribuita a un ID diverso. external_reference non è idempotency key e non autorizza un nuovo invio.
- Verificatore di merito separato, registro con chiusura atomica su identità, riferimento, hash e outbox. Per ogni conflitto, duplicato o scrittura incerta si guarda il ledger, non si rilancia. La finestra terminale non è un'autorizzazione di avvio e può essere diversa dalla lease.
- Il port finish non è ancora collegato a D1 R1; dovrà produrre output atomico con un'unica evidenza immutabile e non autorizzare il successore senza guardie attuali. I sette test Node su PC Nicola sono isolati. Nessun aggiornamento al Worker live, zero batch, zero nuove sottoscrizioni.

Fonti: https://developers.cloudflare.com/workers-ai/features/batch-api/rest-api/ · https://developers.cloudflare.com/workers-ai/features/batch-api/workers-binding/ · https://developers.cloudflare.com/workers-ai/platform/event-subscriptions/
