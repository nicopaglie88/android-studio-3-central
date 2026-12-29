#!/usr/bin/env python3
"""Guardia lotto 960 (D2): la parola «Obiettivo» non deve mai etichettare
le presunte (projectedKcal). Le presunte in facciata si chiamano
«Consumo presunto». L'obiettivo del Diario (macro, scheda 13) resta."""
import pathlib, sys
B = pathlib.Path.home()/"workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
fails=[]
def read(p): return (B/p).read_text(encoding="utf-8")
dash = read("ui/home/DashboardLogic.kt")
if "Consumo presunto" not in dash: fails.append("DashboardLogic: manca 'Consumo presunto'")
# la riga intakeObjectiveText non deve contenere Obiettivo come etichetta del projected
seg = dash[dash.find("fun intakeObjectiveText"):dash.find("fun intakeObjectiveText")+300]
if "Obiettivo" in seg: fails.append("DashboardLogic.intakeObjectiveText contiene ancora 'Obiettivo'")
home = read("ui/home/HomeDashboardLogic.kt")
if '"Assunte / Consumo presunto"' not in home: fails.append("HomeDashboardLogic: manca riga 'Assunte / Consumo presunto'")
if '"Assunte / Obiettivo"' in home: fails.append("HomeDashboardLogic: resta 'Assunte / Obiettivo'")
if "effectiveGoalKcal" in home: fails.append("HomeDashboardLogic: resta variabile effectiveGoalKcal (nome fuorviante)")
oggi = read("ui/home/OggiLineaLogic.kt")
if "Consumo presunto" not in oggi: fails.append("OggiLineaLogic: manca 'Consumo presunto'")
if '"Obiettivo ' in oggi or '"Obiettivo N/D"' in oggi: fails.append("OggiLineaLogic: resta 'Obiettivo' sulle presunte")
diario = read("ui/diario/DiarioSummaryLogic.kt")
if "Obiettivo dai tuoi obiettivi macro" not in diario: fails.append("DiarioSummaryLogic: obiettivo macro alterato (non doveva cambiare)")
if fails:
    print("ROSSO ConsumoPresunto960Check:"); [print(" -",f) for f in fails]; sys.exit(1)
print("VERDE ConsumoPresunto960Check")
