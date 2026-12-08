# EVOLUZIONE · build 104 · R4 integrata in copia isolata
8 dicembre, turno programmato delle 13:30 italiane.
- Consegna [rev. 2](https://github.com/nicopaglie88/android-studio-3-central/issues/8#issuecomment-7516909158), [decisione](https://github.com/nicopaglie88/android-studio-3-central/issues/8#issuecomment-7517058701). La rev. 1 non è partita; non è stata rilanciata la diagnosi.
- Causa: `automation-prompt:6b11ccfd7684819198915b373305923f:2026-12-08T12:30:00+00:00`; claim `staffetta-ev104-r4:20261208T1230:7516909158`; esecutore `dot-cloud:session:1408:chunk:74e9cc:pid:2`, exit 0.
- R2 SHA-256 `d5c5cb6ff1a48145b54f0e9a61454b7b4c00a464081d1a53a07e8dd0d4c7a710`. [R4](https://chatgpt.com/library?file_id=libfile_061fd1915d888191a08bfaeac8ba2db3) SHA-256 `96cf035c24200ca828c4b3dd33f67cbf432b64b10e68276e6fe842a7b9b95d88`.
- Diff applicato su una nuova copia. Manifest iniziale e manifest dei sette file finali corrispondenti. Lavoro verificato: integrazione del diff fornito dalla Chat Madre, non correzione provata sul telefono.
- La patch comprende la selezione con provenienza e freschezza della pesata, la distinzione tra lettura riuscita e dato nuovo e la separazione Zepp/Fitbit. Il comportamento Android e dei servizi reali rimane da verificare su richiesta di Nico; non distribuire la PWA condivisa.
- Nessun test eseguito in questo turno, neppure i test allegati. Nessuna compilazione, APK, firma, installazione, pubblicazione o dato reale. Per annullare, scartare la copia; R2 e R3 restano intatti. Ricostruibile con R2 + diff R4 e manifest.
