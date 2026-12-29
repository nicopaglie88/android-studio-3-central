import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wpath = root/"app/src/main/java/it/evoluzione/evo4/TechnicalToolsWiring.kt"
w = wpath.read_text() if wpath.exists() else ""
fails=[]
for vm, fn in [("accessibilityViewModel","createAccessibilityViewModel(this)"),
               ("perceivedLoadViewModel","createPerceivedLoadViewModel(this)"),
               ("formulasViewModel","createFormulasViewModel(this)"),
               ("chatGuideViewModel","createChatGuideViewModel(this)"),
               ("screenshotQaViewModel","createScreenshotQaViewModel(this)"),
               ("masterFlowsViewModel","createMasterFlowsViewModel(this)"),
               ("acceptanceGatesViewModel","createAcceptanceGatesViewModel(this)"),
               ("widgetShortcutsViewModel","createWidgetShortcutsViewModel(this)"),
               ("checklistEvidenceViewModel","createChecklistEvidenceViewModel(this)"),
               ("deviceTestReadinessViewModel","createDeviceTestReadinessViewModel(this)"),
               ("remoteNoveltiesViewModel","createRemoteNoveltiesViewModel(this)"),
               ("mealCopyViewModel","createMealCopyViewModel(this)")]:
    if f"val {vm} = {fn}" not in main: fails.append(f"chiamata fabbrica assente: {vm}")
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
for key in ['"theme"','"density"','"templates"','"evidence"','"readiness"','"remote_novelties"','"fed_at"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("TechnicalToolsWiringE30Check OK")
