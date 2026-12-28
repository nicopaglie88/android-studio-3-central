#!/usr/bin/env python3
"""Guardia lotto 833 (E78/CI 1046-1047): le 5 weighted issues detekt dei
lotti 830/831 non devono tornare.
- SedutaEnergiaLogic.kt: nessuna firma di funzione con piu' di 6 parametri
  (LongParameterList su cardioKeytel/pesiMet).
- SedutaLogic.kt: nessun catch generico (TooGenericExceptionCaught /
  SwallowedException in sessionDurationMinutes) e nessuna condizione
  composta a 4 termini in sessionAnalysisLines (ComplexCondition).
"""
import re
import sys

ROOT = "app/src/main/java/it/evoluzione/evo4/ui/seduta"
fails = []

energia = open(f"{ROOT}/SedutaEnergiaLogic.kt").read()
# Firme top-level: conta le virgole al livello 1 della lista parametri.
for m in re.finditer(r"^fun (\w+)\((.*?)\)\s*[:{]", energia, re.S | re.M):
    params = m.group(2)
    if not params.strip():
        continue
    depth = 0
    count = 1
    for ch in params:
        if ch in "(<":
            depth += 1
        elif ch in ")>":
            depth -= 1
        elif ch == "," and depth == 0:
            count += 1
    if count > 6:
        fails.append(f"{m.group(1)} ha {count} parametri (>6)")

logica = open(f"{ROOT}/SedutaLogic.kt").read()
if "catch (e: Exception)" in logica:
    fails.append("SedutaLogic contiene ancora 'catch (e: Exception)'")
if "DateTimeParseException" not in logica:
    fails.append("sessionDurationMinutes non usa DateTimeParseException")
if "durationMin != null && durationMin > 0 && bodyWeightKg != null" in logica:
    fails.append("condizione composta a 4 termini ancora in sessionAnalysisLines")
if "hasPresunteBase" not in logica:
    fails.append("forma estratta hasPresunteBase assente")

if fails:
    for f in fails:
        print("FAIL:", f)
    sys.exit(1)
print("SedutaDetektE78Check OK")
