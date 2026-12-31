#!/usr/bin/env python3
"""Guardia sorgente lotto 994 (scheda n. 39): l'interruttore per-lato
vive in PlanEditLogic (setExercisePerSide + perSideLabel), e' reso
come Switch per esercizio in PlanEditScreen con callback dedicata,
cablato in PlanEditViewModel (persistenza mutate/savePlan) e in
MainActivity; la formula volumeKg resta quella col flag (lotto 889).
"""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
logic = (root / "ui/scheda/PlanEditLogic.kt").read_text()
screen = (root / "ui/scheda/PlanEditScreen.kt").read_text()
vm = (root / "ui/scheda/PlanEditViewModel.kt").read_text()
main = (root / "MainActivity.kt").read_text()
models = (root / "data/model/WorkoutModels.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("fun setExercisePerSide(" in logic, "setExercisePerSide assente in PlanEditLogic")
check("fun perSideLabel(" in logic, "perSideLabel assente in PlanEditLogic")
check("Peso per lato · volume ×2" in logic, "label ON assente")
check("Peso unico · volume ×1" in logic, "label OFF assente")
check("onSetExercisePerSide" in screen, "callback interruttore assente in PlanEditScreen")
check("Switch(checked = ex.singleDumbbell" in screen, "Switch per esercizio assente in PlanEditScreen")
check("perSideLabel(ex)" in screen, "descrizione breve non resa in PlanEditScreen")
check("fun setExercisePerSide(" in vm, "setExercisePerSide assente in PlanEditViewModel")
check("onSetExercisePerSide = " in main, "cablatura MainActivity assente")
vol = models[models.index("val volumeKg"):models.index("enum class SessionStatus")]
check("(if (singleDumbbell) 2.0 else 1.0)" in vol, "formula volumeKg alterata")
print("InterruttoreSingoloDoppio994Check.py OK: interruttore in logica/schermata/ViewModel/MainActivity, volume invariato")
