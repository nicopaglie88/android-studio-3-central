import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wpath = root/"app/src/main/java/it/evoluzione/evo4/FoodToolsWiring.kt"
w = wpath.read_text() if wpath.exists() else ""
fails=[]
for vm, fn in [("ocrViewModel","createOcrViewModel(this)"),
               ("ocrLabelViewModel","createOcrLabelViewModel(this)")]:
    if f"val {vm} = {fn}" not in main: fails.append(f"chiamata fabbrica assente: {vm}")
for prefs in ['"evo4_ocr"','"evo4_ocrlabel"']:
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
# Lotto 953: createCardioViewModel rimosso col Cardio-strumento; le prefs
# evo4_cardio (chiave maxhr) vivono in SettingsWiring (FCmax Impostazioni,
# lotto 929, e lettura readCardioMaxHrReference per la riga live).
swpath = root/"app/src/main/java/it/evoluzione/evo4/SettingsWiring.kt"
sw = swpath.read_text() if swpath.exists() else ""
if "createCardioViewModel" in w or "createCardioViewModel" in main: fails.append("createCardioViewModel residuo dopo il lotto 953")
if '"evo4_cardio"' in w: fails.append("prefs evo4_cardio residue nel FoodToolsWiring dopo il lotto 953")
if '"evo4_cardio"' in main: fails.append("prefs evo4_cardio inline in MainActivity dopo il lotto 953")
if '"evo4_cardio"' not in sw: fails.append("prefs evo4_cardio assenti in SettingsWiring")
if "readCardioMaxHrReference" not in sw: fails.append("readCardioMaxHrReference assente in SettingsWiring")
if "readCardioMaxHrReference" not in main: fails.append("MainActivity non legge il riferimento FCmax da SettingsWiring")
# Lotto 946: evo4_barcode/evo4_foodsearch erano nel wiring solo per
# createFoodSearchViewModel (rimosso); evo4_barcode resta in MainActivity
# (catalogo locale condiviso). Nel wiring non devono piu' comparire.
for gone in ['"evo4_barcode"','"evo4_foodsearch"','"sessions"','"maxhr"']:
    if gone in w: fails.append(f"prefs residue nel wiring dopo il lotto 946: {gone}")
for key in ['"candidates"','"unrecognized"','"candidate"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("FoodToolsWiringE30Check OK")
