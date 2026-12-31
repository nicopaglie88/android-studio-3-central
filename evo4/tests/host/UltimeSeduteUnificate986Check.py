#!/usr/bin/env python3
"""Guardia E111/T6-46 (lotto 986): la sezione «Ultime sedute» deve
derivare da recentUnifiedRows (derivazione unica, tetto complessivo),
con la separazione per tipo come filtro recentUnifiedForTipo; le due
vecchie derivazioni a blocchi non devono piu' alimentare la sezione."""
import pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
logic = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoLogic.kt").read_text()
screen = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").read_text()

errors = []
for sym in ("data class RecentUnifiedRow", "fun pesiEndEpochSec", "fun recentUnifiedRows", "fun recentUnifiedForTipo"):
    if sym not in logic:
        errors.append(f"AllenamentoLogic: manca {sym}")
if "fun recentPesiForTipo" in logic or "fun recentActivityForTipo" in logic:
    errors.append("AllenamentoLogic: vecchie funzioni a blocchi ancora presenti (sostituite dalla derivazione unica)")
if "recentUnifiedRows(state.recentCompleted, state.recentActivity)" not in screen:
    errors.append("AllenamentoScreen: sezione non derivata da recentUnifiedRows")
if "recentUnifiedForTipo(" not in screen:
    errors.append("AllenamentoScreen: filtro per tipo sulla derivazione unica assente")
if "recentPesiForTipo(state.recentCompleted, selectedTipo)" in screen or "recentActivityForTipo(state.recentActivity, selectedTipo)" in screen:
    errors.append("AllenamentoScreen: la sezione usa ancora le due liste a blocchi")

if errors:
    print("UltimeSeduteUnificate986Check.py FAIL: " + "; ".join(errors))
    sys.exit(1)
print("UltimeSeduteUnificate986Check.py OK")
