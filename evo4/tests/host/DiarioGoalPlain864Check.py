#!/usr/bin/env python3
"""Lotto 864 (E77 voce 3) — guardia obiettivo Diario in parole semplici.

Prima del lotto 863 la schermata Diario mostrava l'obiettivo in due
forme tecniche: «136 / 2.203 kcal» (rapporto senza parole) e
«Residuo sul fabbisogno: ~1.798 kcal» (gergo). Il lotto 863 li ha
riformulati («136 di 2.203 kcal», «Restano ~1.798 kcal») a valori e
regole invariati. Questa guardia verifica alla fonte che:
- i formati semplici sono quelli in uso in DiarioLogic;
- il gergo e il formato-rapporto dell'obiettivo Diario sono assenti
  dai testi utente di DiarioLogic e DiarioScreen;
- la regola di comparsa del residuo (solo con assunte > 0, lotto 787)
  e il ripiego onesto senza obiettivo (solo consumate) restano.
Scritta PRIMA della correzione 863: vista ROSSA sull'albero pre-863.
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
LOGIC = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioLogic.kt").read_text()
SCREEN = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").read_text()

fails = []

def need(cond, label):
    if not cond:
        fails.append(label)

need('"${fmtIntIT(consumedKcal)} di ${fmtIntIT(goalKcal)} kcal"' in LOGIC,
     "DiarioLogic: formato obiettivo «consumate di obiettivo kcal» assente")
need('"Restano ~${fmtIntIT(diary.residualKcal(it))} kcal"' in LOGIC,
     "DiarioLogic: testo residuo semplice «Restano ~... kcal» assente")
need("Residuo sul fabbisogno" not in LOGIC and "Residuo sul fabbisogno" not in SCREEN,
     "Diario: gergo «Residuo sul fabbisogno» ancora presente nei testi utente")
need('"${fmtIntIT(consumedKcal)} / ${fmtIntIT(goalKcal)} kcal"' not in LOGIC,
     "DiarioLogic: formato-rapporto «consumate / obiettivo» ancora presente")
need("takeIf { diary.totalCaloriesKcal > 0.0 }" in LOGIC,
     "DiarioLogic: regola residuo solo con assunte > 0 (lotto 787) alterata")
need('else "${fmtIntIT(consumedKcal)} kcal"' in LOGIC,
     "DiarioLogic: ripiego senza obiettivo (solo consumate) alterato")

if fails:
    print("FAIL:", "; ".join(fails))
    sys.exit(1)
print("DiarioGoalPlain864Check OK")
