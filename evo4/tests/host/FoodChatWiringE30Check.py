import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
w = (root/"app/src/main/java/it/evoluzione/evo4/FoodChatWiring.kt").read_text()
fails=[]
if "foodChatViewModel = createFoodChatViewModel(this, repository, sharedLocalCatalogProvider, sharedOffFetcher) { diarioViewModel.load() }" not in main: fails.append("chiamata fabbrica assente: foodChatViewModel")
# NB: resta in MainActivity un uso distinto di evo4_foodchat nella sezione root (riga ~1248, fuori dal blocco wiring onCreate): non e' il blocco estratto.
for frag in ["val foodChatPrefs", "FoodChatViewModel(repository, object : FoodChatStore"]:
    if frag in main: fails.append(f"blocco wiring inline residuo in MainActivity: {frag}")
if '"evo4_foodchat"' not in w: fails.append("prefs evo4_foodchat assenti nel wiring")
for key in ['"foods"','"evo4_gemini"','"api_key"','"evo4_diagnostica"','"last_ocr"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
for frag in ["openFoodFactsProductUrl", "geminiGenerateContentUrl", '"EVO4/655 Android"', "10_000", "15_000", "30_000", "x-goog-api-key", '"POST"']:
    if frag not in w: fails.append(f"frammento fetcher assente nel wiring: {frag}")
# i provider condivisi restano costruiti in MainActivity e usati dal Diario
for frag in ["val sharedLocalCatalogProvider", "val sharedOffFetcher", "localCatalogProvider = sharedLocalCatalogProvider", "webFetcher = sharedOffFetcher"]:
    if frag not in main: fails.append(f"provider condiviso assente in MainActivity: {frag}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("FoodChatWiringE30Check OK")
