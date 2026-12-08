# CONTROLLO_H24 · P2B rev. 3 · fonti di stato e copertura
Mandato Nico Sentinel_ca08411cd1448191af32239af372404b. Ricognizione documentale diretta: letture da viste e registro H24 già autorizzati. Non simulazione, collaudo, feed live o dispatch automatico.

| Ruolo | Evidenza ammessa riletta | Copertura e limite |
|---|---|---|
| Staffetta | Ledger `h24_step_dispatch_v1`: origine programmata, causa, ID comando, inizio/fine e prova coerenti per gli esempi storici sotto. | Attesta incarichi distinti conclusi, non un heartbeat dell'intero esecutore. Zero righe in esecuzione non equivale a fermo. |
| Eufemio | Decisioni H24/1 dove il registro conserva la chiave esatta e il commento; i risultati manuali sono distinguibili da quelli programmati. | Decisione ≠ esecuzione, manca una prova nativa continua del ruolo o della sua inattività. |
| CORE | Vista `h24_project_status_v1`: modalità, scansione, conteggio prenotati/incerti e attività registrate. | Una scansione riuscita prova la scansione, non attività applicativa né copertura completa degli esecutori. |
| Sentinella | La route issue #10 ha acquisito tre consegne (7516640703, 7516641094, 7516650583) nel registro esistente. | Attesta ricezione; non prova dispatch, nuovo turno o lavoro effettuato. |

Osservazioni storiche Staffetta, UTC:
- CONTROLLO-H24-R03-STORICO-CASES: 2026-12-07T19:01:23.000Z → 2026-12-07T19:01:36.000Z, `cloud-command:8dc2a4:20261207T1901Z`; [prova](https://drive.google.com/file/d/1yGKd32JYubo3Sxd7xrfIZ0rJ4FaHKzwe/view).
- CONTROLLO-H24-P2C-LETTORE-FIXTURE: 2026-12-07T18:04:02.000Z → 2026-12-07T18:04:21.000Z, `cloud-command:fbc4ff:20261207T1804Z`; [prova](https://drive.google.com/file/d/1SymEwnICacPL3mcubpORsSUfEYts2S0w/view).
- Il caso documentato di [EVOLUZIONE alle 13:00 italiane](https://github.com/nicopaglie88/android-studio-3-central/blob/9eb62cfcfa38bf91b00639ac343ae23c6e77b882/.h24-v6/core-r1/diagnosis/evidence/20261208T1200Z-EV104-diagnosis-checkpoint.md) aggiunge evidenza di un turno programmato reale, non trasferibile come stato corrente di CONTROLLO_H24.

Regola di pubblicazione: ammettere “in lavorazione” solo con avvio autorevole e recente, associato a progetto, incarico, revisione e ruolo; “fermo” solo da fonte che attesti inattività, freschezza e copertura dichiarata. Senza questi elementi mostrare NON_VERIFICABILE. Tenere separati coda, scansione, lavoro e risultato. Dati minimi; eventuale accesso futuro resta di sola lettura.
Conclusione: preflight documentale svolto; manca la fonte autorizzata e verificabile per stato live completo. Nessun avvio di test, feed o modifica di produzione.
