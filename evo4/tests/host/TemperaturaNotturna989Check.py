#!/usr/bin/env python3
"""Guardia lotto 989 (Serie 2 Coppia A A2, R24): resa temperatura
notturna — funzione pura e codici dichiarati in HomeDashboardLogic,
riga sempre resa nella sezione SONNO di buildDashboard, clausola
superata del commento di testa rimossa."""
import pathlib, sys

B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
hd = (B / "ui/home/HomeDashboardLogic.kt").read_text()

ok = True
def ck(cond, msg):
    global ok
    print(("OK  " if cond else "FAIL") + " " + msg)
    ok = ok and cond

ck("fun nightTemperatureText(" in hd, "HomeDashboardLogic.nightTemperatureText presente")
ck('"sleep_temperature_c"' in hd, "codice dichiarato sleep_temperature_c")
ck('"sleep_temperature_baseline_c"' in hd, "codice dichiarato sleep_temperature_baseline_c")
ck('"Temperatura notturna"' in hd, "riga «Temperatura notturna» in buildDashboard")
ck("dalla baseline" in hd, "deviazione dalla baseline personale nel testo riga")
ck("la riga NON viene" not in hd, "clausola superata «la riga NON viene inventata e non compare» rimossa")

sys.exit(0 if ok else 1)
