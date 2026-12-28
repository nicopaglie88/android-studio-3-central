#!/usr/bin/env python3
"""Lotto 848 (guardia anti-recidiva E78 Dashboard, manifesto 847-848).

Verifica testuale degli anelli del lotto 847:
- dashboardDaySessionRows esiste, filtra COMPLETED + sessionDate del
  giorno, somma SOLO le presunte salvate;
- l'etichetta anti-doppio-conteggio «solo dettaglio» e' presente;
- buildDashboard ha il parametro daySessions con default vuoto e
  aggiunge le righe ad ATTIVITA';
- le righe sedute NON alimentano energyBalance/Bilancio: la somma
  presunte compare solo dentro dashboardDaySessionRows;
- HomeAssembler passa planSessions a ENTRAMBE le buildDashboard.
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
dash = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/home/HomeDashboardLogic.kt").read_text()
asm = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/home/HomeAssembler.kt").read_text()
fails = []

def need(cond, msg):
    if not cond:
        fails.append(msg)

need("fun dashboardDaySessionRows(" in dash, "funzione dashboardDaySessionRows assente")
need("SessionStatus.COMPLETED" in dash, "filtro COMPLETED assente")
need("it.sessionDate == referenceIso" in dash, "filtro giorno in vista assente")
need("solo dettaglio" in dash, "etichetta anti-doppio-conteggio assente")
need("presunte ±30%" in dash, "etichetta presunte ±30% assente")
need("daySessions: List<WorkoutSessionRecord> = emptyList()" in dash,
     "parametro daySessions con default vuoto assente")
need("actRows += dashboardDaySessionRows(daySessions, referenceIso)" in dash,
     "righe non aggiunte ad ATTIVITA'")
# La somma delle presunte salvate deve comparire UNA sola volta e
# dentro la funzione di dettaglio (mai nel Bilancio/motore).
need(dash.count("saved.sum()") == 1, "somma presunte non unica nel file Dashboard")
fn_start = dash.index("fun dashboardDaySessionRows(")
fn_end = dash.index("fun buildDashboard(")
need("saved.sum()" in dash[fn_start:fn_end], "somma presunte fuori dalla funzione dettaglio")
need(asm.count("daySessions = input.planSessions") == 2,
     "HomeAssembler deve passare planSessions a entrambe le buildDashboard")

if fails:
    print("FAIL DashboardSedute848Check:")
    for f in fails:
        print(" -", f)
    sys.exit(1)
print("DashboardSedute848Check OK")
