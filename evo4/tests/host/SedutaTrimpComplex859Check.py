#!/usr/bin/env python3
"""Guardia lotto 860: la condizione a 4 operandi del lotto 857 in
presunteCardioAtClosure (ComplexCondition detekt, CI 1068/1069) deve
restare estratta nell'helper restingHrForTrimp; soglie invariate."""
import pathlib, re, sys
src = pathlib.Path("app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaEnergiaLogic.kt").read_text()
fails = []
if 'result.metodo == "Keytel" && resting != null && resting > 0' in src:
    fails.append("condizione complessa 857 ancora presente")
if "private fun restingHrForTrimp(" not in src:
    fails.append("helper restingHrForTrimp assente")
if "restingHrForTrimp(input.restingHrBpm, input.ageYears)" not in src:
    fails.append("helper non usato in presunteCardioAtClosure")
if "resting > 0 && resting < fcMaxTanaka(ageYears)" not in src:
    fails.append("soglie di validita' riposo alterate")
if "Sforzo TRIMP:" not in src:
    fails.append("etichetta TRIMP assente")
for f in fails: print("FAIL", f)
print("SedutaTrimpComplex859Check:", "FAIL" if fails else "OK")
sys.exit(1 if fails else 0)
