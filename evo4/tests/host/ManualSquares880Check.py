#!/usr/bin/env python3
"""Lotto 880 — guardia del lotto 879: liveSessionLines produce 3 righe
(tipo, durata, come terminarla — lotto 822/E75) e ManualSquares494Check
le attende tutte e tre (deriva check/logica chiusa)."""
import pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
B = ROOT / "app/src/main/java/it/evoluzione/evo4"
logic = (B / "ui/sessioni/ManualSquaresLogic.kt").read_text()
check494 = (ROOT / "tests/host/ManualSquares494Check.kt").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)
ck('"Tocca il quadrato ${state.activeType} per terminarla"' in logic, "879: terza riga live = istruzione di chiusura (lotto 822)")
ck("live.size == 3" in check494, "879: check 494 attende 3 righe live")
ck('live[2].contains("Tocca il quadrato CARDIO per terminarla")' in check494, "879: check 494 verifica il contenuto della terza riga")
ck("live.size == 2" not in check494, "879: vecchia attesa di 2 righe rimossa")
print("FAILURES:", len(fails))
raise SystemExit(1 if fails else 0)
