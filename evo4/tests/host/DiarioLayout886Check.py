#!/usr/bin/env python3
"""Lotto 886 (scheda n. 2): guardia sorgente del layout Diario 37/38."""
import pathlib, sys
root = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
screen = (root / "ui/diario/DiarioScreen.kt").read_text()
logic = (root / "ui/diario/DiarioLogic.kt").read_text()
fails = []
def need(cond, msg):
    if not cond: fails.append(msg)
need("diarioHeadText" in screen and "diarioHeadNote" in screen, "testa dinamica assente")
need("mealShareFraction" in screen, "barretta quota pasto assente")
need("TOTALE · OBIETTIVI · RENDIMENTO" in screen, "blocco finale assente")
need("diarioDeltaLine" in screen, "riga Delta con formula assente")
need("macroSummaryLine" in screen, "righe macro del blocco finale assenti")
need("bottomBar" not in screen, "bottomBar ancora presente (rimozione 886 non applicata)")
need('Text("TOTALE GIORNATA"' not in screen, "vecchia barra TOTALE GIORNATA ancora resa")
need("EvoTokens.Gold" in screen, "ambra >90% (Gold) non usata")
need("buildDaySummary" in logic, "Diario non consuma il riepilogo unico")
need("Apre la chat ChatGPT, fuori dall'app" in logic, "sottotitolo K8 onesto perso")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("DiarioLayout886Check OK: testa, quota, blocco finale, bottomBar rimossa")
