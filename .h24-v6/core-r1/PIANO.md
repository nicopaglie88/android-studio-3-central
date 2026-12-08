1. Fissare schema R1 e leggere i binding, issue #8 e Chat Madre. Nessuna credenziale, scelta del principale distinta dalla riserva.
2. Collegare registro R1 e outbox 1:1: mandato/decisione per la tupla, budget con scadenza, claim unico, barriera prima della POST.
3. Adattatore GitHub a dominio e workflow autorizzati, con esito incerto riconciliato e prova sul commit effettivo.
4. Chiusura e checkpoint del successore in un batch D1; rivedere tutte le guardie prima di avviarlo. Nessun nuovo timer.
5. Prove offline di catena, due progetti, un solo writer, quote, pause, ripartenza e duplicati. Nessun rollout implicito.
