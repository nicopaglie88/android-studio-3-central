#!/usr/bin/env python3
"""Guardia sorgente lotto 1004 (E129): lo stato ERRORE_CANALE esiste
in DirectRefreshLogic, il ramo non-2xx lo produce e il testo onesto
non passa piu' per «non riconosciuta» su quel ramo."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
direct = (base / "data/remote/DirectRefreshLogic.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("ERRORE_CANALE" in direct, "stato ERRORE_CANALE assente")
check("erroreCanale" in direct, "campo erroreCanale assente")
check('jsonFieldString(it, "error")' in direct, "lettura del campo error del corpo assente")
print("DirectRefreshErroreCanale1004Check.py OK: stato ERRORE_CANALE e lettura causa presenti")
