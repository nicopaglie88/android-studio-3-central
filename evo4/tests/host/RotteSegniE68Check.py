#!/usr/bin/env python3
# Lotto 804 (E68, guardia della classe — metodo K):
# 1. MainActivity: l'onNavigate della DashboardScreen risolve le rotte
#    di dettaglio via DetailKind PRIMA di barNavigate (niente fallback
#    su Oggi per «andamento»).
# 2. HomeDashboardLogic: nessun «Delta: ${fmtIntIT» residuo (segno).
# 3. StoriciLogic e DetailLogic: variazione peso via fmtSignedDecIT.
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
ma = (root / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
hdl = (root / "app/src/main/java/it/evoluzione/evo4/ui/home/HomeDashboardLogic.kt").read_text()
sl = (root / "app/src/main/java/it/evoluzione/evo4/ui/storici/StoriciLogic.kt").read_text()
dl = (root / "app/src/main/java/it/evoluzione/evo4/ui/detail/DetailLogic.kt").read_text()
fails = []
seg = ma.split("DashboardScreen(currentDash,")[1].split("showMisura")[0] if "DashboardScreen(currentDash," in ma else ""
if "DetailKind.fromRoute" not in seg or "detailKind = kind" not in seg:
    fails.append("MainActivity: Dashboard senza risoluzione DetailKind")
if "Delta: ${fmtIntIT" in hdl:
    fails.append("HomeDashboardLogic: Delta senza segno residuo")
if "fmtSignedKcal(it - intake)" not in hdl:
    fails.append("HomeDashboardLogic: Delta non usa fmtSignedKcal")
if "fmtSignedDecIT(kg - it)" not in sl:
    fails.append("StoriciLogic: variazione non firmata")
if "fmtSignedDecIT(kg - it)" not in dl:
    fails.append("DetailLogic: variazione non firmata")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("RotteSegniE68Check.py OK")
