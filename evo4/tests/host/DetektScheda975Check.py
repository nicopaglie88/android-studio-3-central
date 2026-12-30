#!/usr/bin/env python3
"""Guardia lotto 975 (E28): ri-ancoraggio baseline detekt di PlanEditScreen.

La CI 1177 e' fallita perche' le voci di baseline LongMethod e
LongParameterList di PlanEditScreen ancorano l'ID alla firma SENZA
onActivatePlan (parametro aggiunto dal lotto 973, scheda n. 31):
firma cambiata = ancora rotta = rilievi preesistenti riemersi.

Questa guardia verifica che:
1. entrambe le ID di PlanEditScreen in baseline contengano
   «onActivatePlan» (ancora sulla firma corrente);
2. nessuna ID di PlanEditScreen in baseline sia ancorata alla firma
   vecchia (senza onActivatePlan);
3. le soglie detekt NON siano state alzate per far passare la CI
   (LongMethod threshold 60, LongParameterList functionThreshold 6);
4. PlanEditScreen dichiari ancora il parametro onActivatePlan
   (la correzione non rimuove la funzione della scheda n. 31).
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
baseline = (ROOT / "config/detekt/detekt-baseline.xml").read_text(encoding="utf-8")
config = (ROOT / "config/detekt/detekt.yml").read_text(encoding="utf-8")
screen = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/scheda/PlanEditScreen.kt").read_text(encoding="utf-8")

errors = []
ids = re.findall(r"<ID>(LongMethod|LongParameterList):PlanEditScreen.*?</ID>", baseline, re.S)
full = re.findall(r"<ID>(?:LongMethod|LongParameterList):PlanEditScreen.*?</ID>", baseline, re.S)
if len(full) != 2:
    errors.append(f"attese 2 ID PlanEditScreen in baseline, trovate {len(full)}")
for entry in full:
    if "onActivatePlan" not in entry:
        errors.append("ID PlanEditScreen in baseline ancorata alla firma vecchia (senza onActivatePlan)")
if "onActivatePlan: (String) -> Unit" not in screen:
    errors.append("PlanEditScreen non dichiara piu' onActivatePlan (scheda n. 31 rimossa?)")
if not re.search(r"LongMethod:\s*\n\s*active: true\s*\n\s*threshold: 60", config):
    errors.append("soglia LongMethod alterata in detekt.yml (attesa 60)")
if not re.search(r"LongParameterList:\s*\n\s*active: true\s*\n\s*functionThreshold: 6", config):
    errors.append("soglia LongParameterList alterata in detekt.yml (attesa functionThreshold 6)")

if errors:
    for e in errors:
        print("FAIL:", e)
    sys.exit(1)
print("DetektScheda975Check OK: baseline PlanEditScreen ri-ancorata alla firma corrente, soglie invariate")
