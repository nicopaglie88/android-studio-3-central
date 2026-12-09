# Proiezione R1 su D1 nativo TEST

Readback in sola lettura: lo schema operativo ha guardie di ammissione/transizione, ma non una proiezione ready al completamento dispatch. Il cambiamento è solo candidato. Le prove sono eseguite nel database eufemio-core-h24-test con namespace effimero e soli dati fittizi, nessuna scrittura sul database operativo. Baseline: riproduzione senza proiettore, copia delle tabelle R1 e della transizione nativa, vista supervisione simulata; la guardia di ammissione e gli altri writer non sono inclusi in questa prova.

Baseline (D1 nativo): avvio attestato e proof corretta chiudono lo storico senza segnale; assenza di attestazione preserva prova senza chiusura; riferimento esecutore discordante fa abort della transizione e annulla anche la prova; replay 0 righe. Nessuno degli oggetti provvisori rimasto.

Il proiettore candidato agisce solo a conclusione già attestata, sullo stesso incarico, revisione, fonte, policy, mandato, specifica, onboarding, decisione e prova. Non inoltra l'evento e non lancia un successore. Il consumer deve rivalidare in seguito il proprio incarico con tutte le guardie. L'evidenza storica resta quando il registro vieta la proiezione.

Riscontro nativo, 9/9 attesi confrontati; nessun oggetto temporaneo rimasto:

| Caso | Dispatch | Ready | Segnale |
|---|---|---|---|
| denyWrite | completed | candidate | suppressed |
| good | completed | verified | pending |
| manual | completed | candidate | suppressed |
| newPlan | completed | candidate | suppressed |
| newRevision | completed | candidate | suppressed |
| pause | completed | candidate | suppressed |
| withoutStart | uncertain | candidate | suppressed |
| wrongDecision | completed | candidate | suppressed |
| wrongSource | completed | candidate | suppressed |

Replay baseline: 0. Rollback baseline: true. Il batch reale del laboratorio Workers AI prova la consegna nativa, non espone l'istante di avvio e non è stato riavviato. Queste prove D1 non sono incarichi reali, non sono il servizio Windows permanente e non dimostrano l'autonomia in produzione.
