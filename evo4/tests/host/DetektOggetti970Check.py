#!/usr/bin/env python3
# Lotto 970 (detekt CI 1173, classe E28/analisi statica): guardia di
# regressione sulla soglia TooManyFunctions per gli object toccati —
# WorkoutSyncLogic deve restare a <=20 dichiarazioni fun (soglia
# oggetti in config/detekt/detekt.yml), le tre funzioni del conteggio
# manuale E107 devono vivere in WorkoutManualCountLogic e il client
# di verifica deve riferirsi al nuovo object.
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parents[2]
sync = root / "app/src/main/java/it/evoluzione/evo4/data/sync"
logic = (sync / "WorkoutSyncLogic.kt").read_text(encoding="utf-8")
manual_path = sync / "WorkoutManualCountLogic.kt"
client = (sync / "WorkoutSyncHttpClient.kt").read_text(encoding="utf-8")

errors = []

fun_count = len(re.findall(r"^\s+(?:private\s+)?fun\s", logic, flags=re.MULTILINE))
if fun_count > 20:
    errors.append(f"WorkoutSyncLogic ha {fun_count} dichiarazioni fun (> soglia oggetti detekt 20)")
for moved in ("fun expectedCounts(", "fun buildManualCountRequest(", "TABLE_MANUAL_COUNT"):
    if moved in logic:
        errors.append(f"{moved} ancora presente in WorkoutSyncLogic (spostamento 970 incompleto)")

if not manual_path.exists():
    errors.append("WorkoutManualCountLogic.kt assente")
    manual = ""
else:
    manual = manual_path.read_text(encoding="utf-8")
if "object WorkoutManualCountLogic" not in manual:
    errors.append("object WorkoutManualCountLogic non dichiarato")
if manual.count("fun expectedCounts(") != 2:
    errors.append("WorkoutManualCountLogic deve contenere i 2 overload expectedCounts")
if "fun buildManualCountRequest(" not in manual:
    errors.append("buildManualCountRequest assente in WorkoutManualCountLogic")
if "WorkoutSyncLogic.rowCounts" not in manual:
    errors.append("expectedCounts deve chiamare WorkoutSyncLogic.rowCounts (pubblica)")

if "WorkoutManualCountLogic.buildManualCountRequest" not in client:
    errors.append("WorkoutSyncHttpClient non riferisce WorkoutManualCountLogic.buildManualCountRequest")
if "WorkoutManualCountLogic.expectedCounts" not in client:
    errors.append("WorkoutSyncHttpClient non riferisce WorkoutManualCountLogic.expectedCounts")
for stale in ("WorkoutSyncLogic.expectedCounts", "WorkoutSyncLogic.buildManualCountRequest"):
    if stale in client:
        errors.append(f"call site vecchio ancora presente in WorkoutSyncHttpClient: {stale}")

if errors:
    for e in errors:
        print("FAIL970", e)
    sys.exit(1)
print(f"OK970 DetektOggetti (WorkoutSyncLogic fun={fun_count} <= 20)")
