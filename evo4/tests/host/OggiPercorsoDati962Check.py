#!/usr/bin/env python3
"""Lotto 962 (D3): Oggi non ricalcola i numeri della Dashboard.

Guardia sorgente su HomeAssembler.assembleHome:
- il blocco Oggi (dal marcatore del lotto 900 in poi) non chiama presunteDelGiorno;
- lineaProjected consuma dashboardRequirementKcal;
- dashboardRequirementKcal e' assegnato in entrambi i rami (oggi / giorno selezionato)
  e passato a buildDashboard come requirementKcal.
"""
import pathlib, sys

p = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4/ui/home/HomeAssembler.kt"
src = p.read_text()
fails = []

idx = src.find("linea del giorno per la vista Oggi")
if idx < 0:
    fails.append("marcatore blocco Oggi non trovato")
    oggi = ""
else:
    oggi = src[idx:]
if "presunteDelGiorno" in oggi:
    fails.append("il blocco Oggi chiama ancora presunteDelGiorno (ricalcolo vietato da D3)")
if "lineaProjected = dashboardRequirementKcal" not in src:
    fails.append("lineaProjected non consuma dashboardRequirementKcal")
if "var dashboardRequirementKcal" not in src or ".also { dashboardRequirementKcal = it }" not in src:
    fails.append("dashboardRequirementKcal non assegnato in entrambi i rami")
if "requirementKcal = dashboardRequirementKcal" not in src:
    fails.append("buildDashboard non riceve dashboardRequirementKcal")

if fails:
    print("FAIL962:", "; ".join(fails)); sys.exit(1)
print("OK962 OggiPercorsoDati")
