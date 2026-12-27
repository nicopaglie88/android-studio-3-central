#!/usr/bin/env python3
"""E59 (lotto 787): guardia anti-recidiva C.10 — la pillola usa la costante
segnaposto corta; DiarioScreen RENDE emptyText (prima costruito e mai
mostrato, quindi «come ieri» invisibile a Diario vuoto)."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
fail = []
def check(c, m):
    if not c: fail.append(m)
fc = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").read_text()
check("CHAT_INPUT_PLACEHOLDER" in fc, "FoodChatScreen non usa la costante segnaposto")
check("Cibi, es. 200g yogurt" not in fc, "segnaposto lungo ancora in FoodChatScreen")
ds = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").read_text()
check("state.emptyText?.let" in ds, "DiarioScreen non rende emptyText")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("DiarioPulitoE59Check.py OK: segnaposto da costante, emptyText reso")
