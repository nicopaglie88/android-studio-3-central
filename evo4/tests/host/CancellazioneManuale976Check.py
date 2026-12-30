#!/usr/bin/env python3
"""Lotto 976 (scheda n. 30, E113): guardia sorgente — il gesto di
cancellazione delle sessioni manuali deve esistere su ENTRAMBE le
superfici di gestione (Allenamento «Ultime sedute» e Storici «Tutti
gli allenamenti»), con conferma, e i cablaggi devono portare la
cancellazione fino al registro e alla DELETE server."""
import pathlib, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
def read(p): return (B / p).read_text(encoding="utf-8")
fails = []
def ck(cond, msg):
    if not cond: fails.append(msg)

allen = read("ui/allenamento/AllenamentoScreen.kt")
ck("pendingDeleteActivity" in allen and "RecentActivityCard" in allen
   and "combinedClickable" in allen.split("private fun RecentActivityCard")[1]
   if "private fun RecentActivityCard" in allen else False,
   "Allenamento: righe recentActivity senza combinedClickable/conferma cancellazione")
ck("onDeleteActivity" in allen, "AllenamentoScreen non invoca onDeleteActivity")

storici = read("ui/storici/StoriciScreen.kt")
ck("pendingDeleteMerged" in storici and "onDeleteActivity" in storici,
   "Storici: righe merged senza conferma/callback di cancellazione")

logic_a = read("ui/allenamento/AllenamentoLogic.kt")
ck("onDeleteActivity" in logic_a, "AllenamentoState senza onDeleteActivity")
logic_s = read("ui/storici/StoriciLogic.kt")
ck("onDeleteActivity" in logic_s, "StoriciUiState senza onDeleteActivity")

vm = read("ui/sessioni/ManualSessionViewModel.kt")
ck("fun deleteClosed" in vm and "onSessionDeleted" in vm, "ViewModel senza deleteClosed/onSessionDeleted")
ctrl = read("ui/sessioni/ManualSessionControlLogic.kt")
ck("deletedKeys" in ctrl and "deleteClosedManual" in ctrl, "registro senza tombstone/deleteClosedManual")

client = read("data/sync/ManualSessionSyncHttpClient.kt")
ck("fun delete(" in client and "ManualDeleteLogic" in client, "client senza DELETE manuale")

main = read("MainActivity.kt")
ck("onSessionDeleted" in main and "onDeleteActivity" in main, "MainActivity senza cablaggio cancellazione manuale")

if fails:
    print("CancellazioneManuale976Check.py FAIL:")
    for f in fails: print(" -", f)
    sys.exit(1)
print("CancellazioneManuale976Check.py OK")
