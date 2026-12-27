#!/usr/bin/env python3
# Lotto 805 (E69, guardia della classe): EvoluzioneViewModel.manualRefresh
# deve usare ManualRefreshLogic.canStart includendo refreshWaitRunning.
import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
vm = (root / "app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneViewModel.kt").read_text()
fails = []
if "ManualRefreshLogic.canStart(manualRefreshRunning, hcRunning, refreshWaitRunning)" not in vm:
    fails.append("manualRefresh senza guardia canStart con refreshWaitRunning")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("AggiornaDoppiaE69Check.py OK")
