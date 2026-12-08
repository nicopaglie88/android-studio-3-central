# H24 V6 · doppio collaudo isolato Windows–CORE

**PASS limitato ai due casi sintetici**, 8 dicembre 2026. Mandato: Sentinel_c863547a0f5c819187d8e45c0c444c9c. Worker di prova versione `b6ce9d79-7bb1-4621-82eb-830bd382593e`, marcatore h24-win-chain-repeat-r4. Lo stesso processo Windows nativo PID 32756 ha eseguito entrambi i cicli, con revisioni, fixture, identità effimere e claim distinti fra cicli. La seconda catena è stata predisposta soltanto dopo il PASS della prima. Nessun comando operatore fra A e B di ciascuna catena.

Prima di armare ciascuna finestra: due risposte 204 con versione attesa e coda disarmata; A pronto e B bloccato dalla dipendenza. Una richiesta senza credenziale ha ricevuto 403. In D1, quattro righe completed e quattro righe coda verified; quattro claim distinti, fence 1 e disposizione verified. Quattro richieste firmate accettate per ciclo. Le prove sono digest di fixture attesi dal CORE, confrontati con le emissioni native Windows, non artefatti applicativi.

| Fixture | Rev | Claim CORE | Calcolo Windows UTC | ACK CORE visto da Windows UTC | SHA-256 |
|---|---:|---|---|---|---|
| CHAIN-A | 2 | `windows-pilot:c376e5ac-606e-44d7-8f91-f6dadacab6ba` | 2026-12-08T18:22:05.247Z | 2026-12-08T18:22:05.707Z | `3a1345dbe2fbc29ec3e0330a32f0d08f34276e20d44200ec5f5b426905cfefa2` |
| CHAIN-B | 2 | `windows-pilot:d0b0b208-d6ae-404c-9489-293751d9276b` | 2026-12-08T18:22:06.081Z | 2026-12-08T18:22:06.464Z | `01f3ef1d42dbac344849b0bd4a945fed3842713227d0b558f782629484f656af` |
| REPEAT-A | 3 | `windows-pilot:6aa7629f-14e7-46d5-b903-401215775737` | 2026-12-08T18:22:48.989Z | 2026-12-08T18:22:49.435Z | `10fd440abf0e5a40f331d5e07d7d791f47052547d20130d61d8b015bbdf6d93c` |
| REPEAT-B | 3 | `windows-pilot:42776cec-1297-4dfa-9f80-73e9d66bfe99` | 2026-12-08T18:22:49.761Z | 2026-12-08T18:22:50.150Z | `c540c7123df597609959f839955a3f33ecd2436dc95eda25bb03bb27f6bccf00` |

B ha calcolato il risultato 374 ms e 326 ms rispettivamente dopo il ritorno verificato per A; questi intervalli includono il percorso lato runner, non misurano il solo tempo interno del CORE. Le righe D1 confermano che A ha chiuso prima del claim di B, entro la risoluzione di un secondo.

Chiusura riletta: gate disarmato, route e preview spente, versione precedente `78af4800-2273-4a15-be11-47dbcf2998ae` ripristinata; app Access e token di prova rimossi. Nessun avvio o prenotazione produttiva; EVOLUZIONE, MG3_DASHBOARD e CONTROLLO_H24 in pausa. Nessuna modifica al servizio Windows permanente. Non prova l'autonomia a PC spento, l'uso del servizio permanente, né un incarico reale.
