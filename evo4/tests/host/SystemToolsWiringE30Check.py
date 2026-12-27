import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
w = (root/"app/src/main/java/it/evoluzione/evo4/SystemToolsWiring.kt").read_text()
fails=[]
for vm, fn in [("aggiornamentiViewModel","createAggiornamentiViewModel(this)"),
               ("notificheViewModel","createNotificheViewModel(this)"),
               ("sicurezzaViewModel","createSicurezzaViewModel(this)"),
               ("cancellazioneViewModel","createCancellazioneViewModel(this, repository)")]:
    if f"val {vm} = {fn}" not in main: fails.append(f"chiamata fabbrica assente: {vm}")
for prefs in ['"evo4_aggiornamenti"','"evo4_notifiche"','"evo4_sicurezza"','"evo4_cancellazione"']:
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
for key in ['"declared"','"deferral"','"reference"','"prefs"','"record"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
for needle in ["biometricProvider = { false }", "SecureRandom().nextBytes(bytes)",
               "context, android.Manifest.permission.POST_NOTIFICATIONS",
               "repository.snapshotsBetween", "repository.mealCount()", "DataInventory("]:
    if needle not in w: fails.append(f"provider/semantica assente nel wiring: {needle}")
if "this, android.Manifest" in w: fails.append("resta 'this' nel provider notifiche")
if "val allegatiViewModel = AllegatiViewModel()" not in main: fails.append("Allegati deve restare in MainActivity")
if "aggiornamentiVmRef = aggiornamentiViewModel" not in main: fails.append("assegnazione aggiornamentiVmRef assente")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("SystemToolsWiringE30Check OK")
