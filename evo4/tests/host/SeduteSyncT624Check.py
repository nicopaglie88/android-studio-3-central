#!/usr/bin/env python3
# Lotto 817 (E74, T6-24): guardia del perimetro sedute — a differenza
# dei pasti (E70/D5-03: solo locali per disegno), le SEDUTE hanno la
# sync verso Neon per disegno e il cablaggio deve restare intero:
# push a ogni «Aggiorna» (499/500), ripristino (503), propagazione
# cancellazioni (505). Se uno di questi anelli sparisce, le sedute
# tornano «solo sul dispositivo» in silenzio: questa guardia lo
# intercetta. La prova sul campo resta dovuta (giro chat 6).
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
base = root / "app/src/main/java/it/evoluzione/evo4"
main = (base / "MainActivity.kt").read_text()
sync = (base / "data/sync/WorkoutSyncLogic.kt").read_text()
fails = []
if "workoutSyncPusher" not in main or "WorkoutSyncHttpClient" not in main \
        or "repository.allSessions()" not in main:
    fails.append("push sedute a «Aggiorna» non cablato in MainActivity")
if "workoutPuller" not in main or "WorkoutPullHttpClient" not in main \
        or "sessionsToApply" not in main:
    fails.append("ripristino sedute da Neon non cablato in MainActivity")
if "workoutDeleter" not in main or "WorkoutDeleteHttpClient" not in main:
    fails.append("propagazione cancellazioni sedute non cablata in MainActivity")
for table in ("workout_sessions", "workout_session_exercises", "workout_sets"):
    if f'"{table}"' not in sync:
        fails.append(f"tabella {table} assente da WorkoutSyncLogic")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("SeduteSyncT624Check.py OK: push/ripristino/cancellazioni sedute cablati, tabelle sync presenti")
