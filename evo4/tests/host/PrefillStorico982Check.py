#!/usr/bin/env python3
"""Guardia sorgente lotto 982 (E120/T6-47): fillNextFromCompleted
dichiara il parametro previous e la protezione del pre-riempimento
storico; il ViewModel passa il previous noto; prefillFromPrevious e
isProposedWeight restano presenti (fratelli invariati nella forma)."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4/ui/seduta")
seduta = (base / "SedutaLogic.kt").read_text()
vm = (base / "SedutaViewModel.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("previous: WorkoutSessionRecord? = null" in seduta, "parametro previous assente in fillNextFromCompleted")
check("previousWeightInCurrentConvention(" in seduta, "conversione 924 non riusata per lo storico")
check("fillNextFromCompleted(updated, exercisePosition, setPosition, previous)" in vm,
      "il ViewModel non passa previous a fillNextFromCompleted")
check("fun prefillFromPrevious(" in seduta, "prefillFromPrevious alterato")
check("fun isProposedWeight(" in seduta, "isProposedWeight alterato")
print("PrefillStorico982Check.py OK: protezione storico cablata, fratelli presenti")
