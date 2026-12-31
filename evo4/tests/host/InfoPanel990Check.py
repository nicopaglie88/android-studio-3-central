#!/usr/bin/env python3
"""Guardia lotto 990 (Serie 2 Coppia B B1, pattern ℹ): logica pura
InfoPanelLogic presente, ℹ + pannello cablati in Dashboard e in
Oggi (HomeScreen), etichetta fonte delle sezioni non più resa in
facciata in DashboardSection (spostata nel pannello, manifesto 990)."""
import pathlib, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
logic = B / "ui/home/InfoPanelLogic.kt"
dash = (B / "ui/home/DashboardScreen.kt").read_text()
home = (B / "ui/home/HomeScreen.kt").read_text()

ok = True
def ck(cond, msg):
    global ok
    print(("OK  " if cond else "FAIL") + " " + msg)
    ok = ok and cond

ck(logic.exists(), "InfoPanelLogic.kt presente")
if logic.exists():
    t = logic.read_text()
    ck("object InfoPanelLogic" in t, "InfoPanelLogic presente")
    ck("fun panelLines(" in t, "panelLines presente")
    ck('"Cosa non vedi qui:' in t, "riga «cosa non vedi qui» nella logica")
ck("InfoPanelButton" in dash and "InfoPanelView" in dash, "Dashboard: ℹ + pannello cablati")
ck("InfoSurface.DASHBOARD" in dash, "Dashboard: superficie DASHBOARD")
ck("InfoPanelButton" in home and "InfoPanelView" in home, "Oggi (HomeScreen): ℹ + pannello cablati")
ck("InfoSurface.OGGI" in home, "Oggi: superficie OGGI")
ck("Text(section.sourceLabel" not in home, "DashboardSection: sourceLabel non più resa in facciata (spostata nel pannello)")

sys.exit(0 if ok else 1)
