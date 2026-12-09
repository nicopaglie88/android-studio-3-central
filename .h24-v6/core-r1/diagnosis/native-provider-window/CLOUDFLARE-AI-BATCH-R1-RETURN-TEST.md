# Ponte R1 per risultati di Workers AI Batch — candidato TEST non distribuito

## Confine verificato

Il binding sincrono di R33/R34 non ha fornito un prodotto accettabile. Non ripeterlo per supposizioni. Il precedente Batch asincrono ha invece restituito un artefatto via evento autentico e readback; il merito e l'aggancio alla catena di lavoro restano separati. La [documentazione del binding Batch](https://developers.cloudflare.com/workers-ai/features/batch-api/workers-binding/) descrive ricevuta request_id, lettura per quel riferimento e singoli risultati con external_reference. Non documenta che external_reference consenta di ripetere una submit incerta o di recuperarne il request_id. Non attribuirgli idempotenza.

## Nuova implementazione

1. Accetta solo una ricevuta già persistita dal percorso di avvio, non ricavata dall'evento. Valida ambiente TEST, account, coda, sottoscrizione, versione evento, modello, riferimento nativo e finestra; il path di lettura non contiene callback pubbliche né azioni di avvio.
2. Per l'esito finale rilegge dall'AI binding il request_id esatto. Confronta l'unica risposta, index 0 ed external_reference. Verifica merito con decisore deterministico esterno al modello, rifiuta strumenti o output ambigui e calcola hash dei byte. Fallimento confermato dal provider non produce artefatto e non può avviare un successore.
3. Un INSERT condizionato e atomico su chiave, progetto, passo, revisione, fence, provider e finestra del DB preserva la prima prova. Ricalcola il digest, distingue duplicato da conflitto; legge la riga anche dopo un conflitto da race. La fixture impedisce UPDATE sulle ricevute/prove. L'ACK va deciso nel relay dal risultato: duplicato verificato non rilancia; conflitto o errore non diventa completamento; un tentativo incerto richiede riconciliazione. Scadenza: nessun innesco tardivo; verificare il caso storico separatamente, senza riaprire automaticamente.
4. Non c'è outbox autonoma, nuovo timer, dispatch, token o modifica alla policy. La fixture rappresenta una proiezione TEST non sostitutiva delle tabelle H24. Nessuna integrazione D1 nativa o autorizzazione di scrittura in produzione da questo commit.

## Verifiche

Quindici test locali in tutto: cinque classificatore R34, sei normalizzazione Batch e quattro SQLite reale. Due ritorni concorrenti sullo stesso incarico producono una sola prova; risultato differente genera conflitto; digest manipolato, progetto diverso, fence superato, che sia un evento senza readback o un modello che non supera il controllo non promuovono il risultato. Le risposte provider di questi test sono fixture, non nuovi job AI.

## Prossimo gate

Collegare la ricevuta al claim/outbox R1 già esistente in TEST e consumare soltanto la prova ricontrollata dal verificatore comune. Prima del test nativo: quota Free attuale, unica ricetta tecnica reale e limitata con esito verificabile, ritorno autentico, stop, rollback, nessun invio incerto precedente. Dopo il terminale deve essere il CORE, non il testo del modello o questo adapter, a valutare eventuale successore. Non ripetere il Batch archiviato. Rollback: non integrare questi file; nessun processo o servizio aggiunto da questo commit.
