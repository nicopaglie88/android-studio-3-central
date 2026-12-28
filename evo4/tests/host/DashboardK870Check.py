#!/usr/bin/env python3
"""Lotto 870 — guardia K5/K6/K7 (pacchetto K): la struttura Dashboard
del lotto 869 resta alla fonte e le rimozioni dichiarate non tornano."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
B = ROOT / "app/src/main/java/it/evoluzione/evo4"
screen = (B / "ui/home/DashboardScreen.kt").read_text()
logic = (B / "ui/home/DashboardLogic.kt").read_text()
dash = (B / "ui/home/HomeDashboardLogic.kt").read_text()
asm = (B / "ui/home/HomeAssembler.kt").read_text()
main = (B / "MainActivity.kt").read_text()
baseline = (ROOT / "config/detekt/detekt-baseline.xml").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)
# K5: sparkline fuori dalla schermata Dashboard, variazione scritta dentro.
ck("SparkCanvas" not in screen, "K5: SparkCanvas assente dalla Dashboard")
ck("SPARK_HEIGHT_DP" not in screen, "K5: nessun riferimento sparkline in schermata")
ck("weightContextText" in screen and "weightVariationText" in logic, "K5: variazione scritta cablata")
ck("weightDeltaChipText" in logic, "K5: logica chip conservata (altre superfici/check)")
# K6: una sola struttura per le tre tessere, obiettivo passi cablato.
ck(screen.count("StatTile(") >= 3, "K6: StatTile unica usata per Peso/Passi/Distanza")
ck("stepsContextText" in screen and "statValueParts" in screen, "K6: contesto passi e valore/unita' in schermata")
ck("stepGoal: Int = 10_000" in dash and "stepsToday" in dash and "stepsGoal" in dash, "K6: buildDashboard/summary portano obiettivo passi")
ck(asm.count("stepGoal = input.settings.stepGoal") == 2, "K6: obiettivo vero dalle Impostazioni in entrambe le viste")
# K7: righe minuti separate, rotte distinte, tessera intera non piu' toccabile.
ck("minutesRowRoute" in screen, "K7: rotte per-riga in schermata")
ck("allenamento-cardio" in logic and "allenamento-pesi" in logic, "K7: rotte distinte alla fonte")
ck("Block.ACTIVE_MINUTES" not in screen, "K7: tessera Minuti non piu' toccabile per intero")
ck('"allenamento-cardio"' in main and '"allenamento-pesi"' in main, "K7: MainActivity conosce le nuove rotte")
# Baseline detekt ri-ancorata alla firma nuova di buildDashboard.
ck("stepGoal: Int = 10_000" in baseline, "detekt: baseline LongMethod buildDashboard ri-ancorata col parametro stepGoal")
if fails:
    print("FAILURES:", len(fails)); sys.exit(1)
print("ALL GUARDIA 870 OK")
