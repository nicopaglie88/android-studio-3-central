# Riscontri nativi del primo incremento

## Cloudflare D1 TEST
Database privato **h24-v6-win-pilot-20261208**. Prova D1 nativa, su tabelle temporanee separate: quattro asserzioni verificate. Prima consegna: ricevuta accettata, chiusura eseguita, una sola riga outbox. Consegna duplicata: nessuna seconda chiusura. Con pausa e revisione cambiata: ricezione della prova storica ma nessuna riga per un successore. Ricevuta estranea: D1 ha rifiutato la chiusura e preservato `uncertain`. Rilettura prima di rimuovere le tabelle: C1 e C2 completate, C3 incerta, unico outbox C1. Rilettura dopo la pulizia: zero oggetti del prefisso di prova. Nessuna tabella di produzione o del pilota in uso modificata. Sono fixture di integrazione, non incarichi finali.

## PC Nicola e account Codex
- Il client ufficiale incluso nel pacchetto Codex Windows, CLI 0.174.0-alpha.17, risponde su PC Nicola. `login status` conferma ChatGPT; `cloud list --limit 4 --json` esce 0 e restituisce `tasks,cursor`, con nessun task corrente. Non è stato lanciato un incarico. Il broker di invio PC è tecnicamente raggiungibile; non prova ancora un ambiente cloud associato né un servizio autonomo sotto il suo account dedicato.
- `account/rateLimits/read` dall'App Server in modalità stdio, senza reset o generazione: Plus, quota breve 0% usata su 300 minuti (reset Unix 1796792151), quota settimanale 57% usata su 10080 minuti (reset Unix 1797261552), nessun credito aggiuntivo disponibile. Serve leggere nuovamente entrambe le finestre prima dell'invio; il contatore condiviso non identifica da solo il consumo attribuibile a H24.
- Cloud del Dot: CLI riconosciuta ma consultazione task HTTP 401. Non trasferire credenziali tra host per provare a correggerlo. Linear EUF-5 ancora non delegata. GitHub Actions non avviato.

## Punto di ripresa
Recuperare l'identificativo dell'ambiente privato corretto da client ufficiale già autenticato e verificare repository/ramo senza avviare. Verificare che un broker indipendente da PC possa usare l'integrazione ufficiale cloud; il PC con CLI autenticata non prova questa parte. Completare il collegamento al ledger/Queue isolati con prova dell'identità del trasporto e un consumer che rivalida policy e decisione al momento dell'avvio. Rifare il preflight live sulle nuove consegne, senza rilanciare MG3 80–83 o i task storici. CORE in produzione ancora disarmato; nessun costo pagato e nessuna nuova assegnazione da questo incremento.

Documentazione ufficiale: https://learn.chatgpt.com/docs/app-server#6-rate-limits-chatgpt · https://learn.chatgpt.com/docs/cli/reference · https://developers.cloudflare.com/d1/reference/faq/
