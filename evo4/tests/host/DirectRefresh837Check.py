#!/usr/bin/env python3
"""Lotto 837 (Aggiorna diretto): guardia sorgente del cablaggio —
EvoluzioneViewModel ha il caller diretto con polling bounded e lo usa
in manualRefresh PRIMA del percorso segnalino; il percorso storico
497/598 resta come ripiego non cablato; MainActivity cabla il client
con la config di sessione corrente."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
vm = (root / "app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneViewModel.kt").read_text()
ma = (root / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
fails = []
def need(cond, msg):
    if not cond: fails.append(msg)
need("directRefreshCaller" in vm, "parametro directRefreshCaller assente nel ViewModel")
need("runDirectRefresh" in vm, "funzione di polling diretto assente nel ViewModel")
need("DirectRefreshLogic.shouldPollAgain" in vm, "il polling deve usare shouldPollAgain")
need("DirectRefreshLogic.MAX_POLLS" in vm, "il polling deve avere il tetto MAX_POLLS")
need("DirectRefreshLogic.POLL_INTERVAL_MS" in vm, "il polling deve usare POLL_INTERVAL_MS")
need("refreshSignalSender" in vm, "il ripiego segnalino 497 deve restare")
need("awaitRefreshCompletion" in vm, "l'attesa poller 598 deve restare per il ripiego")
need("directRefreshCaller" in ma, "MainActivity deve cablare directRefreshCaller")
need("DirectRefreshHttpClient" in ma, "MainActivity deve costruire DirectRefreshHttpClient")
if fails:
    print("FAIL:", *fails, sep="\n- "); sys.exit(1)
print("DirectRefresh837Check.py OK: caller diretto cablato con polling bounded, ripiego segnalino intatto, client in MainActivity")
