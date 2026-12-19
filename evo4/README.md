# EVO 4.0 — app Evoluzione definitiva

Kotlin / Jetpack Compose + Material 3, package `it.evoluzione.evo4`, minSdk 33, compileSdk/targetSdk 36.
Backend invariato: Supabase `evoluzione-database` (schema `evoluzione`), stessi dati e storico.

Stato (2026-12-19): Home in codice su disegno approvato da Nicola (SPEC-HOME), agganciata a Room con dati locali reali; sezioni Allenamento, Diario, Altro con Evoluzione, Storici, Backup/Export con merge import idempotente, Impostazioni con obiettivi collegati alla Home, Aggiornamenti; foglio rapido «+» completo; scritture Misura (peso) e Acqua. Trasporto sync verso Supabase non ancora collegato nell'app (stato dichiarato onestamente in UI); schede/sedute locali Room, sync server in attesa di approvazione delle tabelle backend proposte.

Verifiche host: `tests/host/*Check.kt` (compilatore Kotlin embeddable di Gradle) — tutte verdi al 2026-12-19.
Build APK: via GitHub Actions (ramo `evo4`, cartella `evo4/`) — serve il workflow `.github/workflows/build-evo4.yml`, file non scrivibile da Muse: va installato da Nicola (copia pronta fornita da Muse).
