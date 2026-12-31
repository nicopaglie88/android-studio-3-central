#!/usr/bin/env python3
"""Guardia lotto 991 (Serie 2 Coppia B B2, pattern ℹ): superfici
ALLENAMENTO/DIARIO e righe dedicate in InfoPanelLogic, ℹ + pannello
cablati in AllenamentoScreen (monitorStatus nel pannello) e in
DiarioScreen, pannello chiuso di default in entrambe."""
import pathlib, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
logic = (B / "ui/home/InfoPanelLogic.kt").read_text()
all_s = (B / "ui/allenamento/AllenamentoScreen.kt").read_text()
dia_s = (B / "ui/diario/DiarioScreen.kt").read_text()

ok = True
def ck(cond, msg):
    global ok
    print(("OK  " if cond else "FAIL") + " " + msg)
    ok = ok and cond

ck("ALLENAMENTO" in logic and "DIARIO" in logic, "InfoSurface: ALLENAMENTO e DIARIO")
ck("fun trainingPanelLines(" in logic, "trainingPanelLines presente")
ck("fun diaryPanelLines(" in logic, "diaryPanelLines presente")
ck("InfoPanelButton" in all_s and "InfoPanelView" in all_s, "Allenamento: ℹ + pannello cablati")
ck("InfoSurface.ALLENAMENTO" in all_s, "Allenamento: superficie ALLENAMENTO")
ck("trainingPanelLines(monitorStatus" in all_s, "Allenamento: monitorStatus reso nel pannello ℹ")
ck("InfoPanelButton" in dia_s and "InfoPanelView" in dia_s, "Diario: ℹ + pannello cablati")
ck("InfoSurface.DIARIO" in dia_s or "diaryPanelLines(" in dia_s, "Diario: superficie DIARIO")
ck("mutableStateOf(false)" in all_s and "mutableStateOf(false)" in dia_s, "pannello chiuso di default in entrambe")

sys.exit(0 if ok else 1)
