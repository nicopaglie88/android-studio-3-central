#!/usr/bin/env python3
"""Lotto 866 — guardia E77 voce (2): i testi semplici del lotto 865 restano
alla fonte e il gergo rimosso non torna nei due file toccati."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
evo = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneLogic.kt").read_text()
all_ = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoLogic.kt").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)
ck("anche a telefono spento" in evo, "Evoluzione: fatto telefono spento presente")
ck("Il permesso Google va rinnovato spesso" in evo, "Evoluzione: nota rinnovo semplice presente")
for bad in ("Fetcher server su Neon", "webhook", "Restricted-scope"):
    ck(bad not in evo, f"Evoluzione: gergo assente ({bad})")
ck("le sedute restano su questo telefono" in all_, "Allenamento: testo semplice presente")
ck("sync server non e' approvata" not in all_, "Allenamento: gergo sync assente")
if fails:
    print("FAILURES:", len(fails)); sys.exit(1)
print("ALL GUARDIA 866 OK")
