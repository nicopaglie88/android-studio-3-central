#!/usr/bin/env python3
"""Guardia lotto 998: correzione detekt PlanEditScreen (build 994-997).

La CI su 994 (run 53015831107) e' fallita allo step Build debug APK,
causa fine detekt: LongMethod (72>60) e CyclomaticComplexMethod (17>15)
in PlanEditScreen.kt:33. Cause: (a) il lotto 994 ha aggiunto il
parametro onSetExercisePerSide alla firma -> ancora baseline del
lotto 975 rotta -> LongMethod preesistente riemerso; (b) il blocco
Switch in linea ha alzato la complessita' della funzione-schermata.

Questa guardia verifica che:
1. entrambe le ID PlanEditScreen in baseline (LongMethod e
   LongParameterList) contengano «onSetExercisePerSide» (ancora sulla
   firma corrente);
2. la riga interruttore viva in PerSideSwitchRow (funzione estratta) e
   «Switch(» compaia una sola volta nel file;
3. callback onSetExercisePerSide e perSideLabel restino cablate;
4. le soglie detekt NON siano state alzate (LongMethod 60,
   CyclomaticComplexMethod 15).
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
baseline = (ROOT / "config/detekt/detekt-baseline.xml").read_text(encoding="utf-8")
config = (ROOT / "config/detekt/detekt.yml").read_text(encoding="utf-8")
screen = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/scheda/PlanEditScreen.kt").read_text(encoding="utf-8")

errors = []
full = re.findall(r"<ID>(?:LongMethod|LongParameterList):PlanEditScreen.*?</ID>", baseline, re.S)
if len(full) != 2:
    errors.append(f"attese 2 ID PlanEditScreen in baseline, trovate {len(full)}")
for entry in full:
    if "onSetExercisePerSide" not in entry:
        errors.append("ID PlanEditScreen in baseline ancorata alla firma vecchia (senza onSetExercisePerSide)")
if "private fun PerSideSwitchRow(" not in screen:
    errors.append("PerSideSwitchRow non esiste (riga interruttore non estratta)")
if screen.count("Switch(") != 1:
    errors.append(f"attesa 1 sola occorrenza di Switch( nel file, trovate {screen.count('Switch(')}")
if "PerSideSwitchRow(ex, day.position, onSetExercisePerSide)" not in screen:
    errors.append("call site PerSideSwitchRow assente o callback diversa")
if "onCheckedChange = { onSetExercisePerSide(dayPosition, ex.position, it) }" not in screen:
    errors.append("callback dell'interruttore cambiata nella funzione estratta")
if not re.search(r"LongMethod:\s*\n\s*active: true\s*\n\s*threshold: 60", config):
    errors.append("soglia LongMethod alterata in detekt.yml (attesa 60)")
if not re.search(r"ComplexMethod:\s*\n\s*active: true\s*\n\s*threshold: 15", config):
    errors.append("soglia ComplexMethod alterata in detekt.yml (attesa 15)")

if errors:
    for e in errors:
        print("FAIL:", e)
    sys.exit(1)
print("DetektPlanEdit998Check OK: baseline ri-ancorata a onSetExercisePerSide, interruttore estratto, soglie invariate")
