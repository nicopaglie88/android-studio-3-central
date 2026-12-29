import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wpath = root/"app/src/main/java/it/evoluzione/evo4/FoodToolsWiring.kt"
w = wpath.read_text() if wpath.exists() else ""
fails=[]
for vm, fn in [("cardioViewModel","createCardioViewModel(this)"),
               ("ocrViewModel","createOcrViewModel(this)"),
               ("ocrLabelViewModel","createOcrLabelViewModel(this)")]:
    if f"val {vm} = {fn}" not in main: fails.append(f"chiamata fabbrica assente: {vm}")
for prefs in ['"evo4_cardio"','"evo4_ocr"','"evo4_ocrlabel"']:
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
# Lotto 946: evo4_barcode/evo4_foodsearch erano nel wiring solo per
# createFoodSearchViewModel (rimosso); evo4_barcode resta in MainActivity
# (catalogo locale condiviso). Nel wiring non devono piu' comparire.
for gone in ['"evo4_barcode"','"evo4_foodsearch"']:
    if gone in w: fails.append(f"prefs residue nel wiring dopo il lotto 946: {gone}")
for key in ['"sessions"','"maxhr"','"candidates"','"unrecognized"','"candidate"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("FoodToolsWiringE30Check OK")
