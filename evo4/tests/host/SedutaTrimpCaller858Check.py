#!/usr/bin/env python3
"""Lotto 858 (E78 residuo) — guardia del cablaggio FC a riposo per il TRIMP.

Verifica alla fonte che MainActivity:
- conserva la base FC a riposo REALE del passo 411 in una variabile
  dedicata (restingBaseForSeduta) valorizzata dallo stesso blocco
  RestingHrBaseLogic che alimenta i ViewModel sessioni;
- la passa al cardioProfileProvider del lotto 856 come restingHrBpm
  di CardioProfileInput (letta a ogni chiusura, mai inventata:
  base assente = null = nessun TRIMP).
Scritta PRIMA del cablaggio: vista ROSSA sull'albero pre-858.
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
MA = (ROOT / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()

fails = []

def need(cond, label):
    if not cond:
        fails.append(label)

need("var restingBaseForSeduta" in MA, "MA: variabile base riposo assente")
need("restingBaseForSeduta = baseBpm" in MA, "MA: base non valorizzata dal blocco passo 411")
need("restingBaseForSeduta)" in MA, "MA: base non passata al provider profilo")
need("CardioProfileInput(age, male, st.heightCm, restingBaseForSeduta)" in MA,
     "MA: CardioProfileInput senza restingHrBpm")

if fails:
    print("FAIL:", "; ".join(fails))
    sys.exit(1)
print("SedutaTrimpCaller858Check OK")
