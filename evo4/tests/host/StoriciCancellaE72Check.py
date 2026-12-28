#!/usr/bin/env python3
# Lotto 811 (E72): guardia sorgenti cancellazione sedute.
import pathlib, sys
B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
screen = (B / "ui/storici/StoriciScreen.kt").read_text()
vm = (B / "ui/storici/StoriciViewModel.kt").read_text()
main = (B / "MainActivity.kt").read_text()
fails = []
if "combinedClickable" not in screen or "onLongClick" not in screen: fails.append("tap prolungato assente in StoriciScreen")
if "Cancellare questa seduta?" not in screen or "AlertDialog" not in screen: fails.append("dialogo di conferma assente")
if "fun deleteSession(sessionId: String)" not in vm or "repository.deleteSession" not in vm: fails.append("deleteSession assente nel VM Storici")
if "onDeleteSession = { storiciViewModel.deleteSession(it) }" not in main: fails.append("cablaggio MainActivity assente")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("StoriciCancellaE72Check.py OK: tap prolungato + conferma + deleteSession cablata")
