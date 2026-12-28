#!/usr/bin/env python3
# Lotto 810 (E71): guardia sorgenti del Diario semplificato.
# - la spunta «Conferma proposta Gemini» NON e' piu' resa in facciata;
# - la sola spunta e' «Inserisci nel database (valori per 100 g)»;
# - il tap sulla scheda chiama onInsertLine; il VM ha confirmLine;
# - i valori corretti a mano nel VM non portano piu' la marca stima.
import pathlib, sys
B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
screen = (B / "ui/foodchat/FoodChatScreen.kt").read_text()
vm = (B / "ui/foodchat/FoodChatViewModel.kt").read_text()
logic = (B / "ui/foodchat/FoodChatLogic.kt").read_text()
fails = []
if "Conferma proposta Gemini" in screen: fails.append("spunta conferma Gemini ancora in facciata")
if "Inserisci nel database (valori per 100 g)" not in screen: fails.append("spunta database E71 assente")
if "onInsertLine(index)" not in screen: fails.append("tap scheda senza onInsertLine")
if "fun confirmLine(index: Int, mealType: String)" not in vm: fails.append("confirmLine assente nel VM")
if 'brand = "stima Gemini"' in vm: fails.append("correzione manuale ancora marcata stima Gemini (T6-16)")
if "val saveToDb: Boolean = true" not in logic: fails.append("saveToDb non pre-attivo in FoodChatLogic")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("DiarioSemplificatoE71Check.py OK: niente spunta conferma, tap inserisce, DB pre-attivo, provenienza manuale pulita")
