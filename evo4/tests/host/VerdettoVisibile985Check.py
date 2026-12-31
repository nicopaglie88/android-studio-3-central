#!/usr/bin/env python3
"""Guardia E123 (lotto 985): il verdetto session_matches deve avere una
superficie sempre raggiungibile in Allenamento, non gated da «fatto oggi»."""
import pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
logic = (ROOT / "app/src/main/java/it/evoluzione/evo4/data/sync/SessionMatchLogic.kt").read_text()
view = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/sessioni/SessionsViewLogic.kt").read_text()
screen = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").read_text()

errors = []
if "fun verdictRowsForSessions" not in logic:
    errors.append("SessionMatchLogic: manca verdictRowsForSessions")
if "verdictRows" not in view or "verdictRowsForSessions" not in view:
    errors.append("SessionsViewLogic: verdictRows non popolate da buildSessionsView")
if "verdictRows" not in screen or "Verdetto riconciliazione" not in screen:
    errors.append("AllenamentoScreen: blocco verdetto assente")
# Il blocco verdetto non deve stare dentro un ramo condizionato da doneHealth:
m = re.search(r"Verdetto riconciliazione.{0,400}", screen, re.S)
if m and "doneHealth" in m.group(0):
    errors.append("AllenamentoScreen: blocco verdetto gated da doneHealth")

if errors:
    print("VerdettoVisibile985Check.py FAIL: " + "; ".join(errors))
    sys.exit(1)
print("VerdettoVisibile985Check.py OK")
