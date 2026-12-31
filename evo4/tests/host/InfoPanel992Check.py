#!/usr/bin/env python3
"""Guardia lotto 992 (Serie 2 Coppia C C1, pattern ℹ): superficie
ALTRO e righe dedicate in InfoPanelLogic, ℹ + pannello cablati in
AltroScreen, pannello chiuso di default."""
import pathlib, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
logic = (B / "ui/home/InfoPanelLogic.kt").read_text()
alt_s = (B / "ui/altro/AltroScreen.kt").read_text()

ok = True
def ck(cond, msg):
    global ok
    print(("OK  " if cond else "FAIL") + " " + msg)
    ok = ok and cond

ck("ALTRO" in logic, "InfoSurface: ALTRO")
ck("fun altroPanelLines(" in logic, "altroPanelLines presente")
ck("InfoPanelButton" in alt_s and "InfoPanelView" in alt_s, "Altro: ℹ + pannello cablati")
ck("altroPanelLines(" in alt_s, "Altro: righe del pannello da InfoPanelLogic")
ck("mutableStateOf(false)" in alt_s, "pannello chiuso di default")

sys.exit(0 if ok else 1)
