#!/usr/bin/env python3
"""Guardia lotto 988 (Serie 2 Coppia A A1, R11): vista «Sessioni
riconciliate» — funzioni pure in SessionMatchLogic, campi vista e
popolazione in SessionsViewLogic, resa con stato vuoto in
AllenamentoScreen."""
import pathlib, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
sm = (B / "data/sync/SessionMatchLogic.kt").read_text()
sv = (B / "ui/sessioni/SessionsViewLogic.kt").read_text()
al = (B / "ui/allenamento/AllenamentoScreen.kt").read_text()

ok = True
def ck(cond, msg):
    global ok
    print(("OK  " if cond else "FAIL") + " " + msg)
    ok = ok and cond

ck("fun reconciledRows(" in sm, "SessionMatchLogic.reconciledRows presente")
ck("fun reconciledEmptyText(" in sm, "SessionMatchLogic.reconciledEmptyText presente")
ck("nessuna sessione riconciliata" in sm, "testo stato vuoto dichiarato in SessionMatchLogic")
ck("val reconciledRows" in sv and "val reconciledEmptyText" in sv, "campi vista reconciled* in SessionsViewState")
ck("SessionMatchLogic.reconciledRows(serverMatches)" in sv, "buildSessionsView popola reconciledRows dai serverMatches")
ck("Sessioni riconciliate" in al, "blocco «Sessioni riconciliate» reso in AllenamentoScreen")
ck("reconciledEmptyText" in al, "stato vuoto reso in AllenamentoScreen")

sys.exit(0 if ok else 1)
