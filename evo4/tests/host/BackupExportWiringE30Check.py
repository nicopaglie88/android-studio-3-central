import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
w = (root/"app/src/main/java/it/evoluzione/evo4/BackupExportWiring.kt").read_text()
fails=[]
for vm in ["excelExportViewModel","jsonSchemaViewModel","importPreflightViewModel"]:
    if f"val {vm} = create" not in main and f"val {vm} = createImportPreflightViewModel" not in main:
        fails.append(f"chiamata fabbrica assente in MainActivity: {vm}")
for prefs in ['"evo4_excel"','"evo4_jsonschema"','"evo4_importpreflight"']:
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
for key in ['"sheets"','"document"','"resolutions"','"confirmation"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
for fn in ["fun createExcelExportViewModel(context: Context): ExcelExportViewModel",
           "fun createJsonSchemaViewModel(context: Context): JsonSchemaViewModel",
           "fun createImportPreflightViewModel(context: Context, repository: EvoRepository): ImportPreflightViewModel"]:
    if fn not in w: fails.append(f"fabbrica assente: {fn}")
if "}, repository)" not in w: fails.append("repository non passato al preflight")
if "Context.MODE_PRIVATE" not in w: fails.append("MODE_PRIVATE non qualificato")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("BackupExportWiringE30Check OK")
