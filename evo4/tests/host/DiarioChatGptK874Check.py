#!/usr/bin/env python3
"""Lotto 874 — guardia K8 (pacchetto K): riga-scheda ChatGPT nel Diario
sotto l'obiettivo e sopra i pasti, callback e cablaggio intent, Diario
sola lettura invariato (nessun WebView, nessuna scrittura in app)."""
import pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
B = ROOT / "app/src/main/java/it/evoluzione/evo4"
screen = (B / "ui/diario/DiarioScreen.kt").read_text()
logic = (B / "ui/diario/DiarioLogic.kt").read_text()
main = (B / "MainActivity.kt").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)
ck("FOOD_CHAT_URL" in logic and "https://chatgpt.com/" in logic, "K8: URL ChatGPT nella logica pura")
ck("onOpenFoodChat" in screen, "K8: callback apertura in DiarioScreen")
card = screen.find("foodChatCardTitle()")
meals = screen.find("state.summary.forEach")
goal = screen.find("state.calorieGoalText")
ck(0 <= goal < card < meals, "K8: scheda sotto l'obiettivo e sopra i pasti")
ck("onOpenFoodChat" in main and "FOOD_CHAT_URL" in main, "K8: cablaggio MainActivity sull'URL della logica")
ck("ACTION_VIEW" in main, "K8: apertura via intent di sistema")
ck("WebView" not in screen, "K8: nessun WebView dichiarato nel Diario")
ck("ChatGPT non disponibile su questo telefono" in main, "K8: esito onesto se ChatGPT non risponde")
print("FAILURES:", len(fails))
raise SystemExit(1 if fails else 0)
