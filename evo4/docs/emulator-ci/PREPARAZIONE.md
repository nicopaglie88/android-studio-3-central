# Collaudi automatici su emulatore in CI — preparazione (passo 349)

Fronte 6 approvato da Nicola il 2026-12-23. Questo lotto è **solo
preparazione**: nessun workflow è stato attivato e nessun test
strumentato è stato eseguito.

## Preparato

- Logica pura del piano: `ui/prove/EmulatorTestPlanLogic.kt`
  (scenari install-over, avvio, schermate chiave, widget; stato di
  preparazione onesto: l'attivazione non è mai dichiarabile qui).
- Test strumentati: `app/src/androidTest/java/it/evoluzione/evo4/EmulatorSmokeTest.kt`
  (avvio MainActivity + pacchetto; provider widget dichiarato).
- Dipendenze androidTest e instrumentation runner in `app/build.gradle`.
- Bozza workflow: `docs/emulator-ci/WORKFLOW-DRAFT-emulator.yml`
  (emulatore API 35, `connectedDebugAndroidTest`, artefatti).

## Resta da fare (NON in questo lotto)

- Attivazione del workflow: la chat principale via web copia la
  bozza in `.github/workflows/emulator-evo4.yml` (i file workflow
  non sono scrivibili via git da questi blocchi).
- Prima esecuzione reale in CI e lettura dei suoi artefatti.
- Scenario install-over completo in CI (due APK in sequenza):
  descritto nel piano, da cucire nel workflow all'attivazione.
