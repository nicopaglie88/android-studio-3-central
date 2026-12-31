#!/usr/bin/env python3
"""Guardia lotto 987 (metodo N): soglia detekt TooManyFunctions su DiarioLogic.

La CI dei lotti 984-986 e' rossa perche' il lotto 984 ha portato
DiarioLogic.kt a 31 funzioni (soglia detekt 30). Questa guardia conta
le dichiarazioni top-level 'fun ' nei file Diario della cartella e
fallisce se DiarioLogic supera la soglia o se le funzioni spostate
non stanno nella loro sede (DiarioItemRemovalLogic.kt).
"""
import pathlib, re, sys
root = pathlib.Path(__file__).resolve().parents[2]
diario = root / "app/src/main/java/it/evoluzione/evo4/ui/diario"
logic = (diario / "DiarioLogic.kt").read_text()
fails = []
n = len(re.findall(r"(?m)^(?:private\s+)?fun\s", logic))
if n > 30:
    fails.append(f"DiarioLogic ha {n} funzioni top-level (>30, soglia detekt)")
new_file = diario / "DiarioItemRemovalLogic.kt"
if not new_file.exists():
    fails.append("DiarioItemRemovalLogic.kt assente")
else:
    t = new_file.read_text()
    if "fun itemRemovalAction" not in t: fails.append("itemRemovalAction assente nel nuovo file")
    if "fun itemRemovalLabel" not in t: fails.append("itemRemovalLabel assente nel nuovo file")
    if "fun itemRemovalAction" in logic: fails.append("itemRemovalAction ancora in DiarioLogic")
    if "fun itemRemovalLabel" in logic: fails.append("itemRemovalLabel ancora in DiarioLogic")
if fails:
    print("DetektDiario987Check.py FAIL: " + "; ".join(fails)); sys.exit(1)
print(f"DetektDiario987Check.py OK (DiarioLogic: {n} funzioni)")
