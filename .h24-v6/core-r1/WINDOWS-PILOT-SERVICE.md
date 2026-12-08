# H24 V6 · servizio pilota Windows separato

Decisione: servizio nativo Windows tramite Service Control Manager, con un host C# ServiceBase basato sullo schema R6 ma con un processo Node persistente. Nome nuovo: `EufemioV6RunnerPilotSvc`. Il servizio esistente `EufemioV6RunnerSvc` resta intatto. Non esiste un secondo CORE o una seconda coda canonica.

## Evidenze su PC Nicola
- Windows 64 bit, Node v24.23.0, compilatore del .NET Framework e sc.exe presenti. Il comando dotnet non ha elencato SDK installati: non si assume la toolchain moderna.
- Nel registro non compare il nome del pilota. La sessione corrente non è elevata e la lettura del servizio precedente con sc.exe dà errore 5, accesso negato. Non è stato installato o avviato nulla.
- Il candidato Node ha già passato le prove in primo piano e in memoria su questo PC; non è una prova SCM.

## Configurazione candidata e collaudo
- Account di servizio dedicato non amministratore, preferendo un account virtuale specifico del servizio se la prova dei permessi lo conferma. Nessun LocalSystem, nessuna password nei comandi o nei log. Binari e configurazione in directory separate: scrivibili solo dall'amministrazione, leggibili dal servizio. Directory journal separata, scrivibile solo dall'identità dedicata e dall'amministrazione.
- All'avvio il wrapper verifica ambiente pilota, identità, binario e configurazione, quindi avvia un solo figlio Node con argomenti fissi e arresto atteso esplicito. Non leggere un task dalla configurazione, non usare shell o comandi forniti dal broker. L'identità pilota è indipendente dai singoli incarichi; traffico privato solo in uscita. Serve un segnale di disponibilità distinto dall'avvio SCM.
- Il nuovo servizio si registra inizialmente con avvio manuale; niente autostart prima del collaudo. Se il figlio termina inaspettatamente, il wrapper segnala l'errore al SCM per il recupero con ritardi limitati. Lo stop volontario interrompe i nuovi claim, conserva le prove, prova un arresto cooperativo e non riavvia automaticamente il PC. Se l'esito è incerto, riconciliare il claim con il CORE; mai ripetere alla cieca.
- Gate: ingresso isolato autenticato collegato al ledger canonico di prova, con prove readback e interruttori verificati. In sessione amministrativa autorizzata, installare solo la nuova identità e il nuovo servizio; verificare due attività ricevute dopo l'avvio, un solo figlio attivo, un solo risultato per attività, stop e recupero dopo interruzione reale. Poi, e solo se autorizzato, provare avvio ritardato e ripresa dopo riaccensione.
- Rollback: disattivare la corsia pilota, riconciliare le assegnazioni aperte e preservare il journal; arrestare e rimuovere soltanto il servizio pilota e revocare la sua identità. Non intervenire sul servizio R6 o sul CORE live. MG3 resta in pausa, CONTROLLO_H24 manual_only.

## Alternative confrontate
- [Servizio SCM nativo](https://learn.microsoft.com/en-us/windows/win32/services/about-services): preferito per il processo residente; riusa la famiglia di strumenti già presente e non aggiunge una dipendenza esterna. Il nuovo host va compilato e verificato; l'amministratore serve per l'installazione, non per l'esecuzione ordinaria.
- [WinSW 2.x](https://winsw.github.io/v2/): alternativa se non si riesce a compilare l'host nativo; avvolge Node, non risolve il collegamento al CORE e richiede comunque accesso al SCM.
- [Windows Task Scheduler](https://learn.microsoft.com/en-us/windows/win32/taskschd/boottrigger): utile come fallback di avvio, non come secondo supervisore e non per introdurre un nuovo timer.
