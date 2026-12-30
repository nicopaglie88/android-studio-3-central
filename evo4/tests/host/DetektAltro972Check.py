#!/usr/bin/env python3
# Lotto 972 (detekt CI 971, classe E28/analisi statica): guardia di
# regressione LongParameterList su altroLastCardRestsAbovePlus —
# la funzione deve restare a 1 parametro (AltroBottomGeometry, sotto
# la soglia 6), la data class deve avere i 6 campi originali, e la
# correzione NON deve passare da soglie alzate o voci di baseline.
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parents[2]
logic = (root / "app/src/main/java/it/evoluzione/evo4/ui/altro/AltroLogic.kt").read_text(encoding="utf-8")
config = (root / "config/detekt/detekt.yml").read_text(encoding="utf-8")
baseline = (root / "config/detekt/detekt-baseline.xml").read_text(encoding="utf-8")

errors = []

m = re.search(r"fun altroLastCardRestsAbovePlus\((.*?)\)", logic, flags=re.DOTALL)
if not m:
    errors.append("altroLastCardRestsAbovePlus non trovata in AltroLogic.kt")
else:
    params = [p for p in m.group(1).split(",") if p.strip()]
    if len(params) >= 6:
        errors.append(f"altroLastCardRestsAbovePlus ha {len(params)} parametri (>= soglia detekt 6)")
    if len(params) != 1 or "AltroBottomGeometry" not in params[0]:
        errors.append(f"altroLastCardRestsAbovePlus deve avere 1 solo parametro AltroBottomGeometry, trovati: {params}")

g = re.search(r"data class AltroBottomGeometry\((.*?)\)", logic, flags=re.DOTALL)
if not g:
    errors.append("data class AltroBottomGeometry assente in AltroLogic.kt")
else:
    fields = [f.strip() for f in g.group(1).split(",") if f.strip()]
    expected = ["containerClearanceDp", "pageBottomPaddingDp", "barContentHeightDp",
                "systemNavInsetDp", "plusDiameterDp", "plusGapAboveBarDp"]
    names = [re.search(r"val (\w+)", f).group(1) if re.search(r"val (\w+)", f) else "" for f in fields]
    if names != expected:
        errors.append(f"campi AltroBottomGeometry attesi {expected}, trovati {names}")

if "functionThreshold: 6" not in config:
    errors.append("soglia LongParameterList functionThreshold non piu' 6 in detekt.yml (soglia alzata?)")
if "altroLastCardRestsAbovePlus" in baseline:
    errors.append("altroLastCardRestsAbovePlus presente in baseline detekt (voce aggiunta per aggirare la soglia?)")
# Formula invariata: coercimento sul solo inset e confronto >=.
if "systemNavInsetDp.coerceAtLeast(0)" not in logic and "geometry.systemNavInsetDp.coerceAtLeast(0)" not in logic:
    errors.append("coercimento inset coerceAtLeast(0) assente (semantica cambiata?)")
if ">= plusTopFromBottomDp" not in logic and ">= geometry" not in logic and "lastCardBottomFromBottomDp >= plusTopFromBottomDp" not in logic:
    errors.append("confronto finale della geometria assente (semantica cambiata?)")

if errors:
    for e in errors:
        print("FAIL972", e)
    sys.exit(1)
print("OK972 DetektAltro (altroLastCardRestsAbovePlus: 1 parametro AltroBottomGeometry < soglia 6; soglie/baseline intatte)")
