#!/usr/bin/env python3
"""Guardia lotto 993 (Serie 2 Coppia C C2, pattern ℹ): superficie
IMPOSTAZIONI e righe dedicate in InfoPanelLogic, ℹ + pannello
cablati in ImpostazioniScreen, pannello chiuso di default."""
import pathlib, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
logic = (B / "ui/home/InfoPanelLogic.kt").read_text()
imp_s = (B / "ui/impostazioni/ImpostazioniScreen.kt").read_text()

ok = True
def ck(cond, msg):
    global ok
    print(("OK  " if cond else "FAIL") + " " + msg)
    ok = ok and cond

ck("IMPOSTAZIONI" in logic, "InfoSurface: IMPOSTAZIONI")
ck("fun settingsPanelLines(" in logic, "settingsPanelLines presente")
ck("InfoPanelButton" in imp_s and "InfoPanelView" in imp_s, "Impostazioni: ℹ + pannello cablati")
ck("settingsPanelLines(" in imp_s, "Impostazioni: righe del pannello da InfoPanelLogic")
ck("mutableStateOf(false)" in imp_s, "pannello chiuso di default")

sys.exit(0 if ok else 1)
