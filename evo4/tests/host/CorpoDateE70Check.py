#!/usr/bin/env python3
"""Lotto 806 (E70): guardia — riga scheletrico e nota date cablate in HomeDashboardLogic."""
import pathlib, sys
src = pathlib.Path.home().joinpath(
    "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4/ui/home/HomeDashboardLogic.kt").read_text()
fails = []
if "fun bodyDatesNote(" not in src: fails.append("bodyDatesNote assente")
if '"Muscolo scheletrico"' not in src or 'bodyLatestOf("skeletal_muscle_kg")' not in src:
    fails.append("riga Muscolo scheletrico da skeletal_muscle_kg assente")
if "note = bodyDatesNote(" not in src: fails.append("nota CORPO non cablata")
for f in fails: print("FAIL:", f)
sys.exit(1 if fails else 0)
