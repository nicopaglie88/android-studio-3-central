#!/usr/bin/env python3
"""Lotto 862 (riparazione CI 1070) — guardia di tipo del cablaggio TRIMP.

La CI 1070 (HEAD b8c60ac0) è fallita in compileDebugKotlin:
MainActivity.kt:498 «Assignment type mismatch: Int? vs Double?» —
il lotto 858 assegnava baseBpm (Int?, da RestingHrBaseLogic.
baseFromDailyValues) alla variabile restingBaseForSeduta (Double?,
per CardioProfileInput.restingHrBpm Double?) senza conversione.
La guardia 858 era testuale sulle presenze e non vedeva il tipo.

Questa guardia verifica alla fonte:
- la conversione esplicita baseBpm?.toDouble() è l'assegnazione in uso;
- l'assegnazione diretta senza conversione è assente dai main;
- le firme alla fonte restano quelle attese (Int? -> Double?).
Scritta PRIMA della correzione 861: vista ROSSA sull'albero pre-861.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
MA = (ROOT / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
BASE = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/sessioni/RestingHrBaseLogic.kt").read_text()
SED = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaEnergiaLogic.kt").read_text()

fails = []

def need(cond, label):
    if not cond:
        fails.append(label)

need("restingBaseForSeduta = baseBpm?.toDouble()" in MA,
     "MA: conversione esplicita baseBpm?.toDouble() assente")
need(not re.search(r"restingBaseForSeduta = baseBpm\s*$", MA, re.M),
     "MA: assegnazione diretta Int?->Double? ancora presente")
need(re.search(r"fun baseFromDailyValues\([^)]*\): Int\?", BASE) is not None,
     "RestingHrBaseLogic: firma baseFromDailyValues non Int?")
need("val restingHrBpm: Double? = null" in SED,
     "SedutaEnergiaLogic: CardioProfileInput.restingHrBpm non Double?")
need("sessionMonitorViewModel.setRestingBase(baseBpm)" in MA
     and "manualSessionViewModel.setRestingBase(baseBpm)" in MA,
     "MA: setRestingBase(Int?) ai ViewModel sessioni alterata")

if fails:
    print("FAIL:", "; ".join(fails))
    sys.exit(1)
print("SedutaTrimpCallerType862Check OK")
