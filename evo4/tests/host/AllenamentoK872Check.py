#!/usr/bin/env python3
"""Lotto 872 — guardia K3/K4 (pacchetto K): selettore tipo in Allenamento,
scheda del tipo, preselezione dalle rotte Dashboard, rimozioni dichiarate."""
import pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
B = ROOT / "app/src/main/java/it/evoluzione/evo4"
screen = (B / "ui/allenamento/AllenamentoScreen.kt").read_text()
logic = (B / "ui/allenamento/AllenamentoLogic.kt").read_text()
main = (B / "MainActivity.kt").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)
# K3: selettore a segmenti, quadrati fuori dalla facciata.
ck("tipoSelector" in screen or "TipoSelector" in screen, "K3: selettore tipo presente in schermata")
ck("manualSquares()" not in screen, "K3: quadrati grandi fuori dalla facciata Allenamento")
ck("initialTipo" in screen, "K3: tipo iniziale come parametro di schermata")
# K3: preselezione vera dalle rotte distinte del lotto 869.
ck("allenamentoTipo" in main, "K3: stato tipo in MainActivity")
ck("ManualSessionType.CARDIO" in main and "ManualSessionType.PESI" in main, "K3: rotte impostano il tipo")
# K3/K4: scheda fatto-oggi e modi di avvio nella logica pura.
ck("todayCompletedPesi" in logic and "pesiDoneRows" in logic, "K3: fatto-oggi Pesi nella logica")
ck("tipoStartMode" in logic and "TipoCardMode" in logic, "K4: modi di avvio primario/secondario/bloccato")
ck("lastManualRowFor" in logic, "K4: ultima sessione del tipo per Cardio/Camminata")
ck("fatto oggi" in screen, "K3: etichetta fatto oggi in schermata")
# K4/34: fondo pagina = Tutti gli allenamenti (rilevamento + lista).
ck("Tutti gli allenamenti" in screen, "K4: voce Tutti gli allenamenti in fondo")
print("FAILURES:", len(fails))
raise SystemExit(1 if fails else 0)
