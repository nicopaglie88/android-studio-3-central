#!/usr/bin/env python3
"""Lotto 887: guardia sorgente anti-regressione detekt (CI 1091).

Le 3 issue della CI 1091 non devono tornare:
- buildDaySummary con oggetti parametro (MacroValues/MacroGoals), non 8 scalari;
- buildDiario con MacroGoals, non 6 parametri;
- le 5 funzioni di testo 885+886 stanno in DiarioSummaryLogic.kt,
  non in DiarioLogic.kt (TooManyFunctions).
"""
import pathlib, re, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
day = (B / "ui/home/DaySummaryLogic.kt").read_text()
diario = (B / "ui/diario/DiarioLogic.kt").read_text()
summary = (B / "ui/diario/DiarioSummaryLogic.kt").read_text()

fails = []
if "data class MacroValues" not in day or "data class MacroGoals" not in day:
    fails.append("MacroValues/MacroGoals assenti in DaySummaryLogic")
m = re.search(r"fun buildDaySummary\(([^)]*)\)", day, re.S)
params = [p for p in m.group(1).split(",") if p.strip()] if m else []
if len(params) != 4:
    fails.append("buildDaySummary non ha 4 parametri")
m = re.search(r"fun buildDiario\(([^)]*)\)", diario, re.S)
if not m or "MacroGoals" not in m.group(1):
    fails.append("buildDiario senza MacroGoals")
for fn in ("diarioHeadText", "diarioHeadNote", "macroSummaryLine", "diarioDeltaLine", "mealShareFraction"):
    if f"fun {fn}" not in summary:
        fails.append(f"{fn} assente in DiarioSummaryLogic")
    if f"fun {fn}" in diario:
        fails.append(f"{fn} ancora in DiarioLogic")

if fails:
    print("Detekt887GuardCheck FAIL:", "; ".join(fails)); sys.exit(1)
print("Detekt887GuardCheck OK: firme corte, funzioni spostate, nessuna duplicazione")
