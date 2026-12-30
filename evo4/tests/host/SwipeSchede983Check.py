#!/usr/bin/env python3
"""Guardia sorgente lotto 983 (E122, scheda n. 38): le funzioni pure
dello swipe stanno in PlanEditLogic; PlanEditScreen aggancia il
rilevatore di trascinamento orizzontale alla sezione della scheda
selezionata e usa onSelect per il cambio (mai l'attivazione: lo swipe
e' sola navigazione, manifesto 983)."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4/ui/scheda")
logic = (base / "PlanEditLogic.kt").read_text()
screen = (base / "PlanEditScreen.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("fun swipePlanTargetId(" in logic, "swipePlanTargetId assente in PlanEditLogic")
check("fun swipeGoNextForDrag(" in logic, "swipeGoNextForDrag assente in PlanEditLogic")
check("detectHorizontalDragGestures" in screen, "rilevatore orizzontale assente in PlanEditScreen")
check("swipePlanTargetId(state.plans, selected.id" in screen, "lo swipe non usa swipePlanTargetId sulla selezione")
check("onSelect(target)" in screen, "lo swipe non seleziona il bersaglio via onSelect")
print("SwipeSchede983Check.py OK: logica pura presente, gesto agganciato alla sezione dettaglio, cambio via onSelect")
