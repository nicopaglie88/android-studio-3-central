#!/usr/bin/env python3
"""Lotto 959 — guardia permanente: firma di presunteDelGiorno sotto la soglia
detekt LongParameterList (6) tramite l'oggetto ProfiloPresunte.

Rilievi vietati:
1. presunteDelGiorno in EnergyBalanceLogic.kt con piu' di 6 parametri.
2. ProfiloPresunte non dichiarato in EnergyBalanceLogic.kt.
3. Qualsiasi chiamata presunteDelGiorno(...) in src/main il cui elenco
   argomenti NON contiene ProfiloPresunte( (vecchia forma posizionale).
"""
import pathlib
import re
import sys

ROOT = pathlib.Path.home() / "workspace/evo4-repo/evo4"
MAIN = ROOT / "app/src/main/java/it/evoluzione/evo4"
EBL = MAIN / "ui/home/EnergyBalanceLogic.kt"

errors = []

src = EBL.read_text(encoding="utf-8")

if "data class ProfiloPresunte(" not in src:
    errors.append("ProfiloPresunte non dichiarato in EnergyBalanceLogic.kt")

m = re.search(r"fun presunteDelGiorno\((.*?)\)\s*:", src, re.S)
if not m:
    errors.append("firma presunteDelGiorno non trovata")
else:
    params = [p for p in m.group(1).split(",") if p.strip()]
    if len(params) > 6:
        errors.append(f"presunteDelGiorno ha {len(params)} parametri (>6)")
    if "profilo: ProfiloPresunte" not in m.group(1):
        errors.append("presunteDelGiorno non usa il parametro profilo: ProfiloPresunte")

for f in MAIN.rglob("*.kt"):
    text = f.read_text(encoding="utf-8")
    for mm in re.finditer(r"presunteDelGiorno\(", text):
        # elenca gli argomenti fino alla parentesi chiusa bilanciata
        i = mm.end()
        depth = 1
        j = i
        while j < len(text) and depth:
            if text[j] == "(":
                depth += 1
            elif text[j] == ")":
                depth -= 1
            j += 1
        args = text[i : j - 1]
        if f == EBL and "weightHistory" in args and "ProfiloPresunte" in args and "nowMinutesOfDay: Int" in args:
            continue  # la definizione stessa
        if "ProfiloPresunte(" not in args:
            errors.append(f"{f.relative_to(MAIN)}: chiamata presunteDelGiorno senza ProfiloPresunte(...)")

if errors:
    print("ProfiloPresunte959Check ROSSO:")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("ProfiloPresunte959Check VERDE")
