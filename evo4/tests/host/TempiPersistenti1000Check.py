#!/usr/bin/env python3
"""Guardia sorgente lotto 1000 (E129): marche ultimo-aggiornamento
persistenti (loader/saver VM + cablaggio MainActivity + store) e
salvataggio a giro finale; ripristino che non sovrascrive la sessione."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
vm = (base / "ui/evoluzione/EvoluzioneViewModel.kt").read_text()
main = (base / "MainActivity.kt").read_text()
store = (base / "GhRawPersistenceWiring.kt").read_text()
direct = (base / "data/remote/DirectRefreshLogic.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("sourceMarksLoader" in vm and "sourceMarksSaver" in vm, "loader/saver marche assenti in VM")
check("ensureSourceMarksRestored" in vm, "ripristino marche assente in VM")
check("marksRecord(" in vm, "salvataggio record marche assente nel giro diretto")
check("sourceMarksLoader = ghRawPersistence::loadSourceMarks" in main, "loader non cablato in MainActivity")
check("sourceMarksSaver = ghRawPersistence::saveSourceMarks" in main, "saver non cablato in MainActivity")
check("fun loadSourceMarks" in store and "fun saveSourceMarks" in store, "store marche assente")
check('"source_marks"' in store, "chiave source_marks assente")
check("freschezza_elaborazione" in direct and "jsonObjectText(body, \"freschezza_elaborazione\")" in direct, "parse oggetto freschezza assente")
print("TempiPersistenti1000Check.py OK: persistenza marche cablata (VM, MainActivity, store) e parse oggetto presente")
