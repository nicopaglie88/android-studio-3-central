#!/usr/bin/env python3
# E76 guardia sorgente: Diario sola lettura (826) + syncMeals alla riapertura (827).
import pathlib, sys
R = pathlib.Path(__file__).resolve().parents[2]
screen = (R / "app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").read_text()
vm = (R / "app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioViewModel.kt").read_text()
fails = []
def chk(cond, msg):
    if not cond: fails.append(msg)
# 826: nessun pannello di inserimento nella facciata Diario
chk("FoodChatCard(" not in screen, "DiarioScreen rende ancora FoodChatCard")
chk("Inserisci in" not in screen, "titolo pannello inserimento ancora presente")
chk("Rimuovi pasto" in screen, "azione Rimuovi pasto assente")
chk("Elimina voce" in screen, "azione Elimina voce assente")
chk("itemMacroText" in screen, "dettaglio senza macro per voce")
# 827: alla riapertura, sync dei pasti di oggi dal remoto poi ricarica
chk("refreshMealsFromRemote" in vm, "refreshMealsFromRemote assente nel DiarioViewModel")
chk("repository.syncMeals(" in vm, "syncMeals non chiamata dal DiarioViewModel")
chk("refreshMealsFromRemote()" in vm.split("fun onResume")[1].split("fun load")[0],
    "onResume non avvia la sync pasti")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("DiarioSolaLetturaE76Check.py OK")
