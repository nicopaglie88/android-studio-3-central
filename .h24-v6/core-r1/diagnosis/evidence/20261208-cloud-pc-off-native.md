# Collaudo cloud isolato a PC Nicola spento

L'8 dicembre 2026 Nico ha confermato lo spegnimento da Android alle 23:51 CET (Sentinel_e2323303f9a08191af05f8467f55aa39). PC Nicola risultava offline prima dell'invio e dopo il collaudo; la conferma fisica è dell'utente, non una deduzione dalla disconnessione.

Run H24-CLOUD-PCOFF-20261208-1796770315. Coda privata EU h24-v6-cloud-final-test, Worker v892e0045-acb9-4f4d-a606-10c2bbc6280c al 100%, nessuna route o anteprima pubblica. Un solo messaggio di innesco via API Cloudflare. Da lì lo stesso Worker ha verificato ogni risultato prima di generare il successore. Nessun intervento manuale tra i quattro, quattro claim e quattro ID di consegna distinti; tre dipendenze verificate. Tutte le SHA-256 ricalcolate dopo l'esecuzione e gate di test disarmato con rilettura. Il contatore account Queue riportava 53 operazioni prima del collaudo; infrastruttura Free esistente, nessuna nuova risorsa a pagamento.

|Incarico TEST|Claim|Consegna nativa Queue|Inizio UTC|SHA-256|
|---|---|---|---|---|
|EV104-ZEPP|b0ec0af2-5f4c-4cf2-afa2-26445f58eaea|d331f561b70446d95b3f1baca41a63a9|2026-12-08T22:51:58.000Z|a907f7ed173c34334f65fe701675a9990d5900c8d0461cd9e56fc6a9b32440ba|
|EV104-EXCLUSIONS|1b648ed7-5df4-49ea-8980-2ba529457d26|4500c58aeefa3dc0fd2012c4bcdb84ba|2026-12-08T22:51:58.000Z|644f3c8fbbed9d503baa2e98dca2dd925680d0052e789027a4127e522aa4def3|
|EV104-BIA|0c72f111-57ea-4a2c-a7d0-429b4b2718d0|5567f986654a68841160d12b4514f190|2026-12-08T22:51:58.000Z|38d796020f5d7edc04356795f5a62960bc378018af5672e61deb56ea267f321d|
|EV104-ROLLOVER|62ff0fc7-567c-4837-8724-a4f70ec8af6a|16dcce2608c992c00dcd02f5cff2e1c2|2026-12-08T22:51:59.000Z|ce1a6beb986e069697967a7e96a2c2e4145e32956b506af29d172c8cb8bf0b77|

Quattro operazioni su sorgenti reali con dati di prova, non incarichi produttivi delle Chat Madri. Nessun cambio alla produzione o alle pause, e nessuna promozione del servizio Windows. Per l'accettazione finale resta la catena operativa reale delle Chat Madri nel perimetro autorizzato.
