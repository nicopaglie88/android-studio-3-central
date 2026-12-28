#!/usr/bin/env python3
"""Lotto 854 (E78) — guardia sorgente sulla catena campioni->chiusura:
presunteCardioFromSamples presente in SedutaEnergiaLogic, costruisce
la serie con BleHrMinuteSeries.minuteAverages e delega a
presunteCardioAtClosure; presuntePesiAtClosure NON tocca la via
campioni/Cardio (i Pesi mai dalla FC, metodo chat 5); gli anelli
della catena esistono alla fonte (hrSamplesIn nei tick del
monitoraggio, minuteAverages, presunteCardioAtClosure).
"""
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parents[2]
base = root / "app/src/main/java/it/evoluzione/evo4"
energia = (base / "ui/seduta/SedutaEnergiaLogic.kt").read_text(encoding="utf-8")
monitor = (base / "ui/sessioni/SessionMonitorLogic.kt").read_text(encoding="utf-8")
bridge = (base / "data/ble/BleHrMonitorBridge.kt").read_text(encoding="utf-8")

fails = []
if "fun presunteCardioFromSamples(" not in energia:
    fails.append("presunteCardioFromSamples assente")
else:
    body = energia.split("fun presunteCardioFromSamples(", 1)[1].split("\nfun ", 1)[0]
    if "BleHrMinuteSeries.minuteAverages" not in body:
        fails.append("serie non costruita con BleHrMinuteSeries.minuteAverages")
    if "presunteCardioAtClosure(" not in body:
        fails.append("delega a presunteCardioAtClosure assente")
    if "endSec <= startSec" not in body:
        fails.append("guardia finestra non positiva assente")
if "fun hrSamplesIn(" not in monitor:
    fails.append("anello hrSamplesIn assente in SessionMonitorLogic")
if "fun minuteAverages(" not in bridge:
    fails.append("anello minuteAverages assente in BleHrMinuteSeries")
if "fun presunteCardioAtClosure(" not in energia:
    fails.append("anello presunteCardioAtClosure assente")

code = re.sub(r"/\*.*?\*/", "", energia, flags=re.S)
pesi = code.split("fun presuntePesiAtClosure(", 1)[1].split("\nfun ", 1)[0] if "fun presuntePesiAtClosure(" in code else ""
if "presunteCardioFromSamples" in pesi or "presunteCardioAtClosure" in pesi or "minuteAverages" in pesi:
    fails.append("presuntePesiAtClosure tocca la via campioni/Cardio (vietato dal metodo)")

if fails:
    print("FAIL:", "; ".join(fails))
    sys.exit(1)
print("SedutaPresunteCardio854Check OK")
