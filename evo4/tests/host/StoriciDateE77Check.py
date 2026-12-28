#!/usr/bin/env python3
"""Lotto 835 (E77): guardia sorgente StoriciScreen — la resa per data
sta nel composable privato dedicato (classe detekt 824: StoriciScreen
non cresce), usa dateGroups e StoriciRowCard (tap/dettaglio e
cancellazione invariati), e il fallback sezioni resta per lo storico
vuoto."""
import pathlib, sys
src = pathlib.Path(__file__).resolve().parents[2] / \
    "app/src/main/java/it/evoluzione/evo4/ui/storici/StoriciScreen.kt"
t = src.read_text()
fails = []
def need(cond, msg):
    if not cond: fails.append(msg)
need("state.dateGroups" in t, "Screen deve rendere dateGroups")
need("StoriciDateGroupSection" in t, "composable privato per i gruppi assente")
need(t.count("StoriciRowCard(") >= 2 or "StoriciRowCard(row" in t,
     "le righe devono passare da StoriciRowCard (gesto/dettaglio invariati)")
need("groupLabel" in t, "la resa di gruppo deve usare groupLabel")
need("emptyText" in t, "fallback testi vuoti delle sezioni assente")
# StoriciScreen (prima del composable privato) non deve contenere la
# resa dei gruppi: sta nel composable dedicato.
head = t.split("private fun StoriciDateGroupSection")[0]
need("dateGroups.forEach" not in head.split("fun StoriciScreen")[1].split("}")[0]
     if "fun StoriciScreen" in head else False, "resa gruppi inline in StoriciScreen")
if fails:
    print("FAIL:", *fails, sep="\n- "); sys.exit(1)
print("StoriciDateE77Check.py OK: resa per data nel composable dedicato, StoriciRowCard riusata, fallback vuoto presente")
