#!/usr/bin/env python3
"""Lotto 852 (E78) — guardia sorgente su presunteCardioAtClosure:
funzione presente in SedutaEnergiaLogic, guardie COMPLETED e
risultato-gia'-salvato, delega a cardioKeytel, nessun richiamo da
presuntePesiAtClosure (i Pesi non passano dalla FC, metodo chat 5).
"""
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parents[2]
src = (root / "app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaEnergiaLogic.kt").read_text(encoding="utf-8")

fails = []
if "fun presunteCardioAtClosure(" not in src:
    fails.append("presunteCardioAtClosure assente")
else:
    body = src.split("fun presunteCardioAtClosure(", 1)[1].split("\nfun ", 1)[0]
    if "SessionStatus.COMPLETED" not in body:
        fails.append("guardia COMPLETED assente")
    if "presunteKcal != null || session.presunteTesto != null" not in body:
        fails.append("guardia gia'-salvato assente")
    if "cardioKeytel(" not in body:
        fails.append("delega a cardioKeytel assente")
    if "minuteHr.isEmpty()" not in body:
        fails.append("guardia serie vuota assente")
code = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
pesi = code.split("fun presuntePesiAtClosure(", 1)[1].split("\nfun ", 1)[0] if "fun presuntePesiAtClosure(" in code else ""
if "cardioKeytel" in pesi or "presunteCardioAtClosure" in pesi:
    fails.append("presuntePesiAtClosure tocca la via Cardio/FC (vietato dal metodo)")

if fails:
    print("FAIL:", "; ".join(fails))
    sys.exit(1)
print("SedutaPresunteCardio852Check OK")
