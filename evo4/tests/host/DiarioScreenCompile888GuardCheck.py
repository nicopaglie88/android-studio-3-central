#!/usr/bin/env python3
"""Lotto 888: guardia sorgente — nel blocco finale di DiarioScreen le
proprieta' calcolate nullable (kcalPct) e projectedKcal si usano solo
tramite le locali finPct/finProj (smart-cast lecito). Il pattern
diretto della CI 1092 non deve tornare."""
import pathlib, sys

p = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt"
s = p.read_text()
fails = []
if "val finPct = fin?.kcalPct" not in s or "val finProj = fin?.projectedKcal" not in s:
    fails.append("locali finPct/finProj assenti")
if "fmtIntIT(fin.kcalPct)" in s or "fmtIntIT(fin.projectedKcal)" in s:
    fails.append("uso diretto di proprieta' calcolata/val nullable dopo check (pattern CI 1092)")
if fails:
    print("DiarioScreenCompile888GuardCheck FAIL:", "; ".join(fails)); sys.exit(1)
print("DiarioScreenCompile888GuardCheck OK")
