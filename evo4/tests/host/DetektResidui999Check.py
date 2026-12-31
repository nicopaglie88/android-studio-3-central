#!/usr/bin/env python3
"""Guardia lotto 999: correzione detekt residua build 994-997.

La CI su 998 (run 53020649792) e' fallita allo step Build debug APK,
causa fine detekt (Summary classificatore). Riproduzione locale con
detekt-cli 1.23.8 (stessa config/baseline): 4 weighted issues —
LongMethod + LongParameterList su AggiornamentiScreen (baseline
ancorata alla firma con onOpenDownload, parametro rimosso dal lotto
997) e TooGenericExceptionCaught + SwallowedException su
DiarioSummaryLogic:93 (catch generico nel codice nuovo del lotto 995).

Questa guardia verifica che:
1. DiarioSummaryLogic catturi DateTimeParseException specifica in
   rendimentoDayLine e non contenga alcun «catch (e: Exception)»;
2. entrambe le ID AggiornamentiScreen in baseline (LongMethod e
   LongParameterList) NON contengano piu' onOpenDownload (ancora sulla
   firma corrente del lotto 997);
3. le soglie detekt NON siano state alzate (LongMethod 60,
   LongParameterList 6);
4. nessuna ID DiarioSummaryLogic sia stata aggiunta in baseline per
   coprire le issues invece di correggere il codice.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
baseline = (ROOT / "config/detekt/detekt-baseline.xml").read_text(encoding="utf-8")
config = (ROOT / "config/detekt/detekt.yml").read_text(encoding="utf-8")
diario = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioSummaryLogic.kt").read_text(encoding="utf-8")

errors = []
if "catch (e: Exception)" in diario:
    errors.append("DiarioSummaryLogic contiene ancora un catch generico (e: Exception)")
if "catch (e: java.time.format.DateTimeParseException)" not in diario:
    errors.append("catch specifica DateTimeParseException assente in DiarioSummaryLogic")
full = re.findall(r"<ID>(?:LongMethod|LongParameterList):AggiornamentiScreen.*?</ID>", baseline, re.S)
if len(full) != 2:
    errors.append(f"attese 2 ID AggiornamentiScreen in baseline, trovate {len(full)}")
for entry in full:
    if "onOpenDownload" in entry:
        errors.append("ID AggiornamentiScreen in baseline ancora ancorata alla firma vecchia (con onOpenDownload)")
if "DiarioSummaryLogic" in baseline:
    errors.append("baseline contiene ID DiarioSummaryLogic: le issues vanno corrette nel codice, non coperte")
if not re.search(r"LongMethod:\s*\n\s*active: true\s*\n\s*threshold: 60", config):
    errors.append("soglia LongMethod alterata in detekt.yml (attesa 60)")
if not re.search(r"LongParameterList:\s*\n\s*active: true\s*\n\s*functionThreshold: 6", config):
    errors.append("soglia LongParameterList alterata in detekt.yml (attesa 6)")

if errors:
    for e in errors:
        print("FAIL:", e)
    sys.exit(1)
print("DetektResidui999Check OK: catch specifica in DiarioSummaryLogic, baseline AggiornamentiScreen ri-ancorata, soglie invariate")
