#!/usr/bin/env python3
"""E55 (lotto 783): guardia C.6 — schede Altro compatte da costanti, mai padding card pieno verticale."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
fail = []
def check(c, m):
    if not c: fail.append(m)
logic = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/altro/AltroLogic.kt").read_text()
check("ALTRO_ENTRY_V_PADDING_DP: Int = 6" in logic, "AltroLogic: costante padding voce assente")
check("ALTRO_GROUP_V_PADDING_DP: Int = 6" in logic, "AltroLogic: costante padding gruppo assente")
scr = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/altro/AltroScreen.kt").read_text()
check("ALTRO_ENTRY_V_PADDING_DP" in scr, "AltroScreen: voce non usa la costante compatta")
check("ALTRO_GROUP_V_PADDING_DP" in scr, "AltroScreen: gruppo non usa la costante compatta")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("AltroCompattoE55Check OK: schede Altro compatte da costanti 6dp (lotto 809)")
