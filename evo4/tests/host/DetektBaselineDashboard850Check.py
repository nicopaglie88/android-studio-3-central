#!/usr/bin/env python3
"""Lotto 850: guardia anti-recidiva baseline — le voci LongMethod e
LongParameterList di buildDashboard (HomeDashboardLogic) devono restare
ancorate alla firma corrente (parametro daySessions del lotto 847
presente; forma stantia pre-847 assente; conteggio totale ID invariato
277; XML valido). Classe del difetto: CI 1061 FAILURE per baseline
stantia dopo cambio firma (recidive 798/812/818/828/840)."""
import pathlib, sys
import xml.etree.ElementTree as ET
root = pathlib.Path(__file__).resolve().parents[2]
bpath = root / "config/detekt/detekt-baseline.xml"
baseline = bpath.read_text()
fails = []
def need(cond, msg):
    if not cond: fails.append(msg)
try:
    ids = [e.text or "" for e in ET.parse(bpath).getroot().iter("ID")]
except Exception as e:
    ids = []
    need(False, f"baseline XML non parsabile: {e}")
need(len(ids) == 277, f"conteggio totale ID atteso 277, trovato {len(ids)}")
for rule in ("LongMethod:HomeDashboardLogic.kt$fun buildDashboard(", "LongParameterList:HomeDashboardLogic.kt$( history"):
    lines = [i for i in ids if i.startswith(rule)]
    need(len(lines) == 1, f"attesa 1 voce {rule[:40]}..., trovate {len(lines)}")
    if lines:
        need("daySessions: List<WorkoutSessionRecord> = emptyList()" in lines[0],
             f"voce stantia pre-847 (daySessions assente) in {rule[:40]}")
        need("nowMinutesOfDay: Int? = null, )" not in lines[0],
             f"forma pre-847 ancora presente in {rule[:40]}")
if fails:
    print("FAIL:", *fails, sep="\n- "); sys.exit(1)
print("DetektBaselineDashboard850Check.py OK: voci buildDashboard ancorate alla firma corrente (847, daySessions), 277 ID")
