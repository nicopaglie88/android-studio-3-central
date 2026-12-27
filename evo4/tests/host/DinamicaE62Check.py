#!/usr/bin/env python3
"""E62 (lotti 790+791): guardia anti-recidiva C.12 — Bilancio animato
(conteggio + barra) in DashboardScreen, vuoto distribuito con spacer a
peso, transizione d'ingresso sulle 5 superfici della barra."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
B = ROOT/"app/src/main/java/it/evoluzione/evo4"
fail = []
def check(c, m):
    if not c: fail.append(m)
ds = (B/"ui/home/DashboardScreen.kt").read_text()
check("animateIntAsState" in ds, "DashboardScreen: delta Bilancio non animato")
check("animateFloatAsState" in ds, "DashboardScreen: barra Bilancio non animata")
check(ds.count("Spacer(Modifier.weight(1f))") >= 2, "DashboardScreen: vuoto non distribuito (servono 2 spacer a peso)")
pm = (B/"ui/PageMotion.kt").read_text()
check("fun Modifier.pageEntryMotion" in pm, "PageMotion: modifier d'ingresso assente")
for f in ["ui/home/DashboardScreen.kt", "ui/home/HomeScreen.kt",
          "ui/diario/DiarioScreen.kt", "ui/allenamento/AllenamentoScreen.kt",
          "ui/altro/AltroScreen.kt"]:
    check("pageEntryMotion()" in (B/f).read_text(), f"{f}: transizione d'ingresso non applicata alla radice")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("DinamicaE62Check.py OK: Bilancio animato, vuoto distribuito, ingresso morbido x5")
