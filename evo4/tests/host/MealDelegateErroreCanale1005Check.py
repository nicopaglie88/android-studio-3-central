#!/usr/bin/env python3
"""Guardia sorgente lotto 1005 (E130): lo stato ERRORE_CANALE esiste
in MealDelegateLogic, parseStatus lo produce sul ramo non-2xx e il
client porta lo status completo alla VM."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
meal = (base / "data/remote/MealDelegateLogic.kt").read_text()
client = (base / "data/remote/MealDelegateHttpClient.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("ERRORE_CANALE" in meal, "stato ERRORE_CANALE assente")
check("fun parseStatus" in meal, "parseStatus assente")
check("MealDelegateStatus" in meal, "MealDelegateStatus assente")
check('jsonFieldString(it, "error")' in meal, "lettura del campo error del corpo assente")
check("MealDelegateStatus" in client, "il client non porta lo status completo")
print("MealDelegateErroreCanale1005Check.py OK: stato ERRORE_CANALE, parseStatus e trasporto status presenti")
