import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
w = (root/"app/src/main/java/it/evoluzione/evo4/AnalysisHealthWiring.kt").read_text()
fails=[]
for vm, fn in [("weightLossViewModel","createWeightLossViewModel(this)"),
               ("chartsViewModel","createChartsViewModel(this)"),
               ("hcGranularityViewModel","createHcGranularityViewModel(this)"),
               ("hcHistorySyncViewModel","createHcHistorySyncViewModel(this)"),
               ("freshnessViewModel","createFreshnessViewModel(this)")]:
    if f"val {vm} = {fn}" not in main: fails.append(f"chiamata fabbrica assente: {vm}")
for prefs in ['"evo4_dimagrimento"','"evo4_grafici"','"evo4_hcgranularita"','"evo4_hcsync"','"evo4_freschezza"']:
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
for key in ['"points"','"target"','"photos"','"settings"','"samples"','"permissions"','"pending"','"history"','"lastsync"','"enddate"','"records"','"reference"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("AnalysisHealthWiringE30Check OK")
