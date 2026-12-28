#!/usr/bin/env python3
"""Lotto 856 (E78 residuo) — guardia del chiamante Android della chiusura.

Verifica alla fonte che:
- SedutaViewModel dichiara i due provider opzionali (tick del
  monitoraggio e profilo Cardio) e che close() usa l'orchestratore
  855 SOLO con entrambi i provider, conservando il percorso 845
  (presuntePesiAtClosure) come ripiego identico;
- MainActivity imposta entrambi i provider su sedutaViewModel: tick
  letti dalla prefs «evo4_monitor»/«ticks» via parseTicks, profilo da
  parseSettings con ageYearsAt e sex esplicito (mai inventato).
Scritta PRIMA del cablaggio: vista ROSSA sull'albero pre-856.
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
VM = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaViewModel.kt").read_text()
MA = (ROOT / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()

fails = []

def need(cond, label):
    if not cond:
        fails.append(label)

need("var monitorTicksProvider" in VM, "VM: monitorTicksProvider assente")
need("var cardioProfileProvider" in VM, "VM: cardioProfileProvider assente")
need("presunteAtClosureFromTicks" in VM, "VM: orchestratore 855 non chiamato")
need("presuntePesiAtClosure(closed, bodyWeightKg)" in VM, "VM: ripiego 845 non conservato")
need("sedutaViewModel.monitorTicksProvider" in MA, "MA: provider tick non impostato")
need("sedutaViewModel.cardioProfileProvider" in MA, "MA: provider profilo non impostato")
need("SessionMonitorLogic.parseTicks" in MA, "MA: tick non letti via parseTicks")
need('"ticks"' in MA, "MA: chiave ticks assente")
need("ageYearsAt" in MA, "MA: eta' non derivata via ageYearsAt")
need("CardioProfileInput" in MA, "MA: CardioProfileInput non costruito")

if fails:
    print("FAIL:", "; ".join(fails))
    sys.exit(1)
print("SedutaPresunteCaller856Check OK")
