# Registro collaudi CORE H24

## 6 dicembre 2026 — verifica di ammissibilità E2E indipendente
**BLOCCATO, prova non avviata**. ID documentale: H24-E2E-20261206-01 (non è una richiesta D1, un evento o un ID di esecuzione). Controllo live: 2026-12-06 00:40:43 UTC. Mandato: collaudo indipendente, una sola prova nuova se consentita, nessun cambio di timer, permessi, filtri, app o progetti.

### Evidenze
- [H24-U1](H24_UNIVERSALE.md) blob 409b313c376e851cdcd7acbbde873ad5bca074fd e [Audit V1](H24_AUDIT_V1.md) blob 5f25cc3df094a2b6e050b3be74a21f1cfb4a7366 riletti. In D1 operativo la modalità rimane TEST, l'osservazione passiva è già consumata (1), 0 dispatch H24 confermati.
- La vecchia prova ha ricevuta accepted del 5 dicembre alle 18:51:31 UTC, senza decisione o avvio registrato; non è stata riarmata o cancellata. Il ricevitore Gmail risulta attivo; il suo ultimo timestamp nativo disponibile è 5 dicembre 19:31:21 UTC. L'ispezione del ricevitore non restituisce un record di esecuzione con ID e causa/inattività antecedente. La precedente ricezione non prova un risveglio a riposo.
- Il relay e il ricevitore esistenti sono collegati al D1 operativo. Nessuna route isolata di collaudo è registrata lì: soltanto le due route applicative, rispettivamente attiva e sospesa. Il D1 di test separato ha tabelle per le prove precedenti ma non è una fonte del ricevitore configurato. La corsia canary già presente esclude esplicitamente la delega. Sostituire il solo identificativo del test non risolve questi limiti.
- Nessuna consegna sintetica in una issue reale, nessuna email inviata, nessuna prova simulata manualmente, nessun cambio D1 o avvio. Il controllo periodico esistente resta attivo.

### Condizioni minime per sbloccare
1. Rendere disponibile al supervisore una traccia nativa consultabile che correli ID evento Gmail, ID/inizio del nuovo turno, e chiusura del turno precedente, distinguendo eventi da turno programmato o manuale.
2. Autorizzare e registrare una sola route fittizia isolata visibile al medesimo relay/ricevitore, con decisione e un incarico innocuo eseguibile e verificabile senza toccare app. Il registro deve conservare il riferimento nativo e il ritorno verificato; riusare i timer e il filtro attuali, deduplicare, lasciare invariata la prova precedente. Nessuna promozione del ponte se manca anche una di queste prove.
