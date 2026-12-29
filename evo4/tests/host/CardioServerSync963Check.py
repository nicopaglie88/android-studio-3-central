#!/usr/bin/env python3
"""Lotto 963 (E107): guardia sorgente sul cablaggio server delle sessioni manuali.

- ManualSessionViewModel: hook onSessionClosed invocato a chiusura riuscita
  e metodo applyPulled per la riconciliazione;
- MainActivity: push alla chiusura (IO, best-effort) e pull all'avvio del
  registro, entrambi via ManualSessionSyncHttpClient col config assicurato;
- il client riusa il canale Pesi (buildUpsertRequest/buildFetchRequest su
  workout_sessions), nessun canale nuovo.
"""
import pathlib, sys

root = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
vm = (root / "ui/sessioni/ManualSessionViewModel.kt").read_text()
main = (root / "MainActivity.kt").read_text()
client_path = root / "data/sync/ManualSessionSyncHttpClient.kt"
fails = []

if "var onSessionClosed" not in vm or "onSessionClosed" not in vm.split("fun stop")[0]:
    fails.append("hook onSessionClosed assente o non invocato prima dello stop")
if "fun applyPulled" not in vm or "applyReconciled" not in vm:
    fails.append("applyPulled/applyReconciled assenti nel ViewModel")
if "manualSessionViewModel.onSessionClosed" not in main:
    fails.append("MainActivity non cablal'hook di chiusura")
if "ManualSessionSyncHttpClient" not in main or ".push(session)" not in main:
    fails.append("MainActivity non pusha la sessione chiusa via il client E107")
if ".fetch()" not in main or "applyPulled" not in main:
    fails.append("MainActivity non fa il pull di riconciliazione all'avvio")
if not client_path.exists():
    fails.append("ManualSessionSyncHttpClient assente")
else:
    client = client_path.read_text()
    if "WorkoutSyncLogic.buildUpsertRequest" not in client:
        fails.append("il client non riusa buildUpsertRequest del canale Pesi")
    if "WorkoutPullLogic.buildFetchRequest" not in client:
        fails.append("il client non riusa buildFetchRequest del canale Pesi")
    if "ManualSessionSyncLogic.TABLE" not in client and '"workout_sessions"' not in client:
        fails.append("il client non punta a workout_sessions")

if fails:
    print("FAIL963:", "; ".join(fails)); sys.exit(1)
print("OK963 CardioServerSyncCablaggio")
