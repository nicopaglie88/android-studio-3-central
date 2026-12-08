# H24 — Catena nativa Cloudflare Queue, 8 dicembre 2026

Esecuzione nativa su sorgenti reali EV104 R4 copiati e fissati a SHA-256, con input di collaudo non personali; nessuna coda di produzione, dispositivo o build. Una partenza manuale via API per pos.0; tre successori nativi. Nessun processo Windows o chat richiesti nel percorso di prova; PC non spento fisicamente nel test.

Run `H24-CLOUD-R4-20261208-FINAL-01`, Worker dedicato versione `892e0045-acb9-4f4d-a606-10c2bbc6280c`, coda dedicata `f8ed55b4252b404d97a4fa5625784254`. Quattro claim univoci e quattro ID Queue distinti; hash dei report ricalcolati dopo rilettura in D1.

- EV104-ZEPP — `c6bec08c-2d82-401d-8cdd-62e8e8f620dd`, evento `7d8943b31483736b2b6d7f90e33da0f5`, 2026-12-08T21:29:12.000Z → 2026-12-08T21:29:12.000Z, SHA-256 `fa7f583ff128a31ebb803b062ac8062e0fe2057e715eb55395ed964183dc63db`
- EV104-EXCLUSIONS — `d8c82286-a322-439f-8189-69d03abcff78`, evento `656eb584fb5c18a4f9562d6bb56f2b00`, 2026-12-08T21:29:12.000Z → 2026-12-08T21:29:12.000Z, SHA-256 `4ac542f24bd51093539507c0748be62f88b96f0067364beb64f68c69da9bdb7b`
- EV104-BIA — `b1325dcc-43e2-4250-9cbf-dbb3c75b0eb0`, evento `82566fb40bae08c8a25a08fbddbbdf7b`, 2026-12-08T21:29:13.000Z → 2026-12-08T21:29:13.000Z, SHA-256 `d9c4d2a8211506f51f29e78f084c055cb88e338d6465affa85dccd06b148f60c`
- EV104-ROLLOVER — `70eea2d2-4252-45b6-a14d-53fb8d7269cf`, evento `57ff0d0417a587e6918365cfe7671963`, 2026-12-08T21:29:13.000Z → 2026-12-08T21:29:13.000Z, SHA-256 `c5e81e2f568fbeba9172cb8bf2e111f4ec02ee6e0b00c0b53ebd2e8c6486362a`

Prova separata: input duplicato non ha creato nuovi claim. `H24-CLOUD-R4-20261208-FAULT-01`: prenotazione scaduta iniettata nel TEST → quarantena; un passo indipendente è stato verificato, l'altro dipendente non è partito. Dopo disarmo, evento di pausa riletto senza nuovo claim. Coda drenata, gate disarmati, route e anteprima disabilitate; nessuna promozione dei progetti.

Criterio A dimostrato per una catena di controlli reali isolati, non per i nuovi incarichi da Chat Madri nella coda canonica. Criterio C dimostrato come assenza di dipendenza da PC/Windows nella prova cloud deterministica, non come spegnimento fisico osservato né capacità cloud generica di sviluppo. Limiti Free già verificati. Nessun acquisto o cambio piano.
