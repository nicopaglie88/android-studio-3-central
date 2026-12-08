# R6.3 — collegamento privato Windows → CORE TEST

8 dicembre 2026. Mandato: ripetere la verifica del collegamento risolvendo il blocco, senza avviare incarichi, coda disarmata per tutta la prova. Il servizio permanente di Windows non è stato toccato.

- R6.2: il Worker TEST fu effettivamente raggiunto; due risposte 403 recavano il marcatore della revisione e lo stadio `parse-or-fetch` del validatore JWT. I log Access del tentativo precedente includevano eventi consentiti. Non è stato identificato con certezza quale chiamata interna generasse l'errore.
- R6.3: riprovato con un insieme temporaneo di chiavi **pubbliche** del JWKS, acquisito dalla fonte Cloudflare autorizzata, senza fetch JWKS dal Worker nel percorso critico; nessuna rinuncia a firma RSA, issuer, audience, scadenza, firma Ed25519 o deduplicazione nonce. Questa configurazione a scadenza breve non è la strategia di rotazione stabile.
- Worker candidato `1572eb57-ddc6-4684-8105-67084992026e`; processo Node su PC Nicola PID `20748`. Richiesta anonima HTTP 403, Ray a66ec590aab8415f-MXP. Due richieste firmate HTTP 200, Ray a66ec5918c6b415f-MXP e a66ec592ce91415f-MXP, marcatore `candidate-r6-3-link`, stadio `signed`, D1 dedicato con gate disarmato. Nel registro D1: due nonce unici, nessuna route di assegnazione o risultato nel binario di verifica.
- Ripristino confermato: Worker TEST al 100% sulla versione `78af4800-2273-4a15-be11-47dbcf2998ae`, route e preview spente, identità temporanee inattive, app e token temporanei rimossi; CORE produzione resta alla revisione `845e859e-d681-40e2-9063-dd57d37cf10f`.

PASS per collegamento nativo autenticato in isolamento. Non dimostra riavvio nativo del servizio, continuità applicativa o operatività della coda reale. Passo successivo: integrare un recupero affidabile delle chiavi pubbliche per la configurazione stabile e preparare il collaudo del solo servizio Windows con backup.
