#!/usr/bin/env python3
"""E66 (lotto 801): guardia cablaggio — factsProvider Diagnostica passa
sync/fonti reali; email Account solo in testata; «Quantità» negli stati
del percorso scheda/chat alimenti (fratelli di 797, metodo K)."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
fail = []
def check(c, m):
    if not c: fail.append(m)
main = (ROOT/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
check("diagnosticSyncStatusText(" in main, "MainActivity: sync Diagnostica non cablata")
check("diagnosticSourceStatusTexts(" in main, "MainActivity: fonti Diagnostica non cablate")
check("repository.watermark()" in main, "MainActivity: watermark reale non letto per la Diagnostica")
vm = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/account/AccountViewModel.kt").read_text()
check("rinnovata automaticamente per ${" not in vm, "AccountViewModel: email ripetuta nel messaggio di rinnovo")
check("Accesso riuscito per ${" not in vm, "AccountViewModel: email ripetuta nel messaggio di accesso")
fcvm = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").read_text()
check("Quantita'" not in fcvm, "FoodChatViewModel: «Quantita'» senza accento residua negli stati chat")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("DiagnosticaFontiE66Check.py OK: cablaggio Diagnostica, email unica, accenti chat")
