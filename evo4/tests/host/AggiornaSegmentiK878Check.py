#!/usr/bin/env python3
"""Lotto 878 — guardia del lotto 877 (pacchetto K, K1): logica segmenti
in DirectRefreshLogic, misure cablate in EvoluzioneViewModel.manualRefresh,
riga segmenti appesa all'esito, Health Connect dichiarato non misurato."""
import pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
B = ROOT / "app/src/main/java/it/evoluzione/evo4"
logic = (B / "data/remote/DirectRefreshLogic.kt").read_text()
vm = (B / "ui/evoluzione/EvoluzioneViewModel.kt").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)
ck("object RefreshSegmentLogic" in logic, "K1-877: RefreshSegmentLogic in DirectRefreshLogic")
ck("data class RefreshSegmentTimes" in logic, "K1-877: RefreshSegmentTimes presente")
ck("Health Connect non misurato in questa riga" in logic, "K1-877: HC dichiarato non misurato nella riga")
ck("val segCanaleStart = System.nanoTime()" in vm, "K1-877: inizio misura canale in manualRefresh")
ck("val segInvioStart = System.nanoTime()" in vm, "K1-877: inizio misura invio telefono->Neon")
ck("val segRiletturaStart = System.nanoTime()" in vm, "K1-877: inizio misura rilettura da Neon")
ck("RefreshSegmentLogic.segmentLine(" in vm, "K1-877: riga segmenti appesa all'esito del giro")
ck("RefreshSegmentTimes(" in vm and "canaleMs = segCanaleMs" in vm, "K1-877: tempi reali passati alla riga")
ck(vm.count("System.nanoTime()") >= 6, "K1-877: misure nanoTime su tutte le gambe (start+elapsed)")
print("FAILURES:", len(fails))
raise SystemExit(1 if fails else 0)
