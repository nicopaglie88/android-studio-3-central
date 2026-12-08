# Collaudo nativo Windows R8 (isolato)

8 dicembre 2026, 23:42 CET. Nessun avvio dei progetti in produzione.

Il controllo PowerShell precedente usava $svc e $Svc, che in PowerShell indicano la stessa variabile. Il confronto interpolava l'oggetto CIM invece del nome fisso del servizio. Riproduzione su PC Nicola: OLD_FALSE_MISMATCH_REPRODUCED; verifica con $instance: CORRECTED_IDENTITY_MATCHES.

SCM PID 14604, primo lavoro già persistito nel CORE TEST alle 22:42:23.382 UTC mentre l'ACK era sospeso; Stop-Service verificato alle 22:42:23.710 UTC; nuovo SCM PID 7284 alle 22:42:24.629 UTC; secondo risultato alle 22:42:26.283 UTC, stesso journal. Console Node PID 19420 → 28928. Una sola approvazione locale per l'intero test; nessuna azione manuale tra arresto, ripartenza e secondo incarico. Servizio stabile PID 22788 rimasto Running/Auto: il test non ne prova la promozione. Canary fermato al termine.

|Incarico TEST|Claim|Request|SHA-256 ricalcolata|
|---|---|---|---|
|EV104-EXACT|a17c241f-e1d9-4c80-b4e0-2c041bd21e63|9831c839-27d3-4db1-bdfb-c925c2efe247|cbc72595d19c5a5e8ebc8b023ae703e232d7630ab692124d0de3b7fa42d5e3c9|
|EV104-ZEPP|de06e4c8-70f4-413a-8b3f-db3005243d61|011090ca-c701-4c4b-b7c5-bb482df1ac53|6e6b3c30d378ba02147e133ae3c747c9904e3b371099f0dbda9e4d379a211b71|

Due richieste, due claim, due prove accettate; nessun duplicato. Operazioni sulle sorgenti EV104 con fixture, non quattro incarichi di produzione. Worker TEST 04d68fcf-5690-4278-a502-184380a11a41 quindi disarmato, ripristinato alla versione precedente; route e anteprima disabilitate; token revocato; gate D1 a zero e copia locale temporanea rimossa. Ancora da fare: prova fisica cloud a PC spento, catena Chat Madri e messa in servizio definitiva nei limiti del mandato.
