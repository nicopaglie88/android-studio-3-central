import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
w = (root/"app/src/main/java/it/evoluzione/evo4/SessionWiring.kt").read_text()
fails=[]
if "val manualSessionViewModel = createManualSessionViewModel(this)" not in main: fails.append("chiamata fabbrica assente: manualSessionViewModel")
if "val sessionMonitorViewModel = createSessionMonitorViewModel(monitorPrefs)" not in main: fails.append("chiamata fabbrica assente: sessionMonitorViewModel")
for prefs in ['"evo4_sessioni"']:
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
if '"evo4_monitor"' not in main: fails.append("istanza evo4_monitor deve restare in MainActivity (ritentativo 532/hook)")
if '"evo4_monitor"' in w: fails.append("evo4_monitor non deve essere riaperta nel wiring (istanza passata)")
for key in ['"registro"','"ticks"','"running"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
# hook e ritentativo restano in MainActivity invariati
for frag in ["SessionMonitorService.start(this)", "SessionMonitorService.stop(this)", "shouldRetryPendingRestart", "sessionMonitorViewModel.load()", "manualSessionViewModel.load()"]:
    if frag not in main: fails.append(f"frammento atteso assente in MainActivity: {frag}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("SessionWiringE30Check OK")
