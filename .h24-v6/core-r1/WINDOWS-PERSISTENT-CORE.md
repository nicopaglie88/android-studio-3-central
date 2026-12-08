# H24 V6 · collegamento stabile PC Nicola–CORE
Stato: adattatore candidato, non installato nel servizio, non esposto in produzione. Su PC Nicola i tre test del trasporto hanno dato PASS (PID 20004); il pilota in servizio ha portato 13 richieste firmate al CORE di collaudo alle 11:03 CET, ed è tornato isolato dopo la revoca. Non è un'esecuzione di progetto.

## Collegamento stabile
- Stesso servizio Windows ad avvio automatico ritardato e identità virtuale senza privilegi amministrativi. Una sola installazione/bootstrap con UAC; nessuna sessione Chrome Remote Desktop necessaria al funzionamento.
- Origine HTTPS esatta e configurazione protetta mediante DPAPI e ACL. La firma per macchina è distinta dal token Access. Nessuna rotta pubblica non autenticata, credenziale applicativa o shell remota. L'adattatore rifiuta origine diversa, redirect, metodo o path imprevisto, identità negata e non ritenta un esito incerto.
- Token Access dedicato e revocabile, con rinnovo lato Cloudflare prima della scadenza. La funzione refresh mantiene Client ID e Client Secret (https://developers.cloudflare.com/cloudflare-one/access-controls/service-credentials/service-tokens/#renew-service-tokens); non confondere rinnovo e rotazione. Chiave macchina registrata e revocabile nel CORE, con validità gestibile lato server. Nessuna chiave Cloudflare amministrativa sul PC. Nessun nuovo timer.
- CORE unico, stessa coda e stesse guardie atomiche. Un risultato non costituisce attestazione senza lettura indipendente. MG3 resta in pausa; CONTROLLO_H24 fuori da dispatch automatico; EVOLUZIONE solo se consegna e decisione puntuale valide.

## Passaggi mancanti
1. Preparare l'ingresso privato stabile con binding D1 verificato, senza collegarlo alla coda reale. Integrare l'adattatore nel modulo di avvio e verificare recovery, semantica dei claim ed evidenze nel servizio.
2. Informare Nico prima di modificare servizio o ambiente live; predisporre differenza, rollback e conferma UAC una sola volta. Usare il percorso di sostituzione con backup nominato già verificato nel collaudo, mantenendo l'identità di servizio. Non dipendere dal PIN Chrome.
3. Verificare l'avvio senza desktop, il rientro dopo interruzione rete, la revoca e il ritorno allo stabile. Per produzione: separare apertura della connessione da abilitazione dei lavori; nessuna prima partenza senza mandato puntuale, capacità e prova disponibile. Concordare il perimetro del collaudo operativo senza aggirare le pause.
