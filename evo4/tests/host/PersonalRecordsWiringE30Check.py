import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
w = (root/"app/src/main/java/it/evoluzione/evo4/PersonalRecordsWiring.kt").read_text()
fails=[]
for vm, fn in [("registroViewModel","createRegistroViewModel(this)"),
               ("misurePersViewModel","createMisurePersViewModel(this)"),
               ("pianificazioneViewModel","createPianificazioneViewModel(this, repository)"),
               ("sostituzioniViewModel","createSostituzioniViewModel(this)")]:
    if f"val {vm} = {fn}" not in main: fails.append(f"chiamata fabbrica assente: {vm}")
for prefs in ['"evo4_registro"','"evo4_misurepers"','"evo4_pianificazione"','"evo4_sostituzioni"']:
    if prefs in main: fails.append(f"prefs inline residue in MainActivity: {prefs}")
    if prefs not in w: fails.append(f"prefs assenti nel wiring: {prefs}")
for key in ['"entries"','"defs"','"values"','"loads"']:
    if key not in w: fails.append(f"chiave assente nel wiring: {key}")
if "plannedDaysProvider = { repository.plannedDays() }" not in w: fails.append("provider plannedDays assente/diverso")
if "MisurePersValuesStore" not in w: fails.append("secondo store MisurePers assente")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("PersonalRecordsWiringE30Check OK")
