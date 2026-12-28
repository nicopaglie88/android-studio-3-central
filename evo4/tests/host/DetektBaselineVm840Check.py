#!/usr/bin/env python3
"""Lotto 840: guardia anti-recidiva baseline — la voce LongParameterList
del costruttore EvoluzioneViewModel deve restare ancorata alla firma
corrente (parametri directRefreshCaller del lotto 837 e
mealDelegateCaller del lotto 839 presenti; forma stantia pre-837
assente). Classe del difetto: CI 1053 FAILURE per baseline stantia."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
baseline = (root / "config/detekt/detekt-baseline.xml").read_text()
lines = [l for l in baseline.splitlines() if "LongParameterList:EvoluzioneViewModel" in l]
fails = []
def need(cond, msg):
    if not cond: fails.append(msg)
need(len(lines) == 1, f"attesa 1 voce LongParameterList EvoluzioneViewModel, trovate {len(lines)}")
if lines:
    need("directRefreshCaller" in lines[0], "voce stantia: directRefreshCaller (837) assente dall'ID")
    need("mealDelegateCaller" in lines[0], "voce stantia: mealDelegateCaller (839) assente dall'ID")
    need("onManualRefreshCompleted: (() -&gt; Unit)?, )" not in lines[0].replace("onManualRefreshCompleted: (() -&gt; Unit)?)", "onManualRefreshCompleted: (() -&gt; Unit)?, )") or "directRefreshCaller" in lines[0], "forma pre-837")
if fails:
    print("FAIL:", *fails, sep="\n- "); sys.exit(1)
print("DetektBaselineVm840Check.py OK: voce costruttore EvoluzioneViewModel ancorata alla firma corrente (837+839)")
