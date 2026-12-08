# H24 V6 · collaudo Cloudflare privato da PC Nicola

Mandato: Sentinel_b6fc03c0c6488191bdfe3e1930f5f2e4. Piano Workers Free e Teams Free Base verificati. Solo Worker e D1 nuovi di collaudo; nessuna modifica a budget, piani, TEST preesistente, produzione o pause.

- Worker temporaneo `h24-v6-win-pilot-20261208`, versione identificata per tag `a915403a8d2742d29770b40f28173a4e`. D1 isolato `e0bf02b1-ba85-4dcf-a75d-e7a34fc4c617`.
- Richiesta non autenticata rifiutata con HTTP 403. Access ammetteva solo un token temporaneo e il Worker richiedeva inoltre una firma Ed25519 generata sul PC. Nessun segreto archiviato.
- Processo Node Windows `8792` su PC Nicola. Prima delle consegne ha ricevuto `claim 204`; dopo l'inserimento dei due fixture, `claim 200 → result 204 → claim 200 → result 204 → claim 204`. Esito server D1 e uscita processo 0 verificati.
- Fixture A: windows-pilot:baa2d0d1-a51b-41ba-865f-12aef68d7f8f, fence 1, registrazione terminale 2026-12-08T09:39:31.000Z, stato completed, prova fixture-proof:windows-pilot:baa2d0d1-a51b-41ba-865f-12aef68d7f8f.
- Fixture B: windows-pilot:a8d1058f-2637-4e5f-9af8-f30af9343a1b, fence 1, registrazione terminale 2026-12-08T09:39:32.000Z, stato completed, prova fixture-proof:windows-pilot:a8d1058f-2637-4e5f-9af8-f30af9343a1b.
- Chiusura: accesso disarmato, chiave runner inattiva, sottodominio e preview spenti, applicazione Access temporanea rimossa e token revocato. Conservati solo Worker e D1 isolati, disarmati, per evidenza. CORE produzione resta sulla versione `845e859e-d681-40e2-9063-dd57d37cf10f`; Access sul TEST preesistente invariato.
- Perimetro: prova trasporto da un processo Node su Windows, separato dal servizio permanente, non prova del servizio Windows connesso al cloud. Il servizio permanente `EufemioV6RunnerPilotSvc` resta in ascolto locale. Non prova lo smistamento di lavori EVOLUZIONE, né l'attività di MG3 o CONTROLLO_H24. Non contare i due fixture come incarichi applicativi.