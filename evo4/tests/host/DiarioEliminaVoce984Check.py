#!/usr/bin/env python3
"""Guardia E101 (lotto 984): «Elimina voce» a due tap nel Diario."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
# Lotto 987: le due funzioni vivono in DiarioItemRemovalLogic.kt
# (spostamento per soglia detekt); la guardia le cerca nella sede corrente.
logic = (root / "app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioItemRemovalLogic.kt").read_text()
screen = (root / "app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").read_text()
fails = []
if "fun itemRemovalAction" not in logic: fails.append("itemRemovalAction assente in DiarioLogic")
if "fun itemRemovalLabel" not in logic: fails.append("itemRemovalLabel assente in DiarioLogic")
if "itemRemovalAction(armedRemovalItemKey" not in screen: fails.append("DiarioScreen non usa itemRemovalAction")
if "itemRemovalLabel(armedRemovalItemKey" not in screen: fails.append("DiarioScreen non usa itemRemovalLabel")
# onRemoveItem deve stare SOLO nel ramo EXECUTE (secondo tap), mai a tap singolo:
if "MealRemovalAction.EXECUTE" not in screen: fails.append("ramo EXECUTE assente in DiarioScreen")
if screen.count("onRemoveItem(mealId, index)") != 1: fails.append("onRemoveItem non confinato a un solo punto (EXECUTE)")
if fails:
    print("DiarioEliminaVoce984Check.py FAIL: " + "; ".join(fails)); sys.exit(1)
print("DiarioEliminaVoce984Check.py OK")
