#!/usr/bin/env python3
"""E56 (lotto 784): guardia C.4 — Impostazioni senza scheda-riepilogo doppione:
la schermata non mostra piu' i testi di sola lettura che duplicano i campi
modificabili (summary/step/weekly/weight/macro); la nota unica resta."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
fail = []
def check(c, m):
    if not c: fail.append(m)
scr = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/impostazioni/ImpostazioniScreen.kt").read_text()
for sym in ("state.summaryText", "state.stepGoalText", "state.weeklyWorkoutsText",
            "state.weightGoalText", "state.macroGoalsText"):
    check(sym not in scr, f"ImpostazioniScreen: riepilogo doppione ancora presente ({sym})")
check("state.noteText" in scr, "ImpostazioniScreen: nota obiettivi locali persa")
check("state.profileText" in scr, "ImpostazioniScreen: riga profilo BMR persa")
check('"Salva obiettivi"' in scr, "ImpostazioniScreen: Salva obiettivi perso")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("ImpostazioniDoppioneE56Check OK: nessun doppione, nota e profilo conservati")
