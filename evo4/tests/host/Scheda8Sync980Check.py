#!/usr/bin/env python3
# Guardia sorgente lotto 980: il payload workout_sessions deve portare le
# colonne punto C e il pull deve ripristinarle. Rossa se una delle due
# sedi perde i campi (regressione silenziosa del canale).
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
sync = (root / "app/src/main/java/it/evoluzione/evo4/data/sync/WorkoutSyncLogic.kt").read_text()
pull = (root / "app/src/main/java/it/evoluzione/evo4/data/sync/WorkoutPullLogic.kt").read_text()
ok = True
for field in ["presunte_kcal", "presunte_testo", "presunte_metodo", "copertura_fc", "trimp_au", "volume_kg", "densita_kg_min"]:
    if f'"{field}"' not in sync:
        print(f"MANCA nel payload sync: {field}"); ok = False
for field in ["presunte_kcal", "presunte_testo"]:
    if f'row["{field}"]' not in pull:
        print(f"MANCA nel pull: {field}"); ok = False
print("Scheda8Sync980Check.py OK" if ok else "Scheda8Sync980Check.py FAIL")
sys.exit(0 if ok else 1)
