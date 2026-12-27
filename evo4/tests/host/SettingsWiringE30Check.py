import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wpath = root/"app/src/main/java/it/evoluzione/evo4/SettingsWiring.kt"
w = wpath.read_text() if wpath.exists() else ""
fails=[]
for vm, fn in [("impostazioniViewModel","createImpostazioniViewModel(this)"),
               ("settingsGroupsViewModel","createSettingsGroupsViewModel(this)")]:
    if f"val {vm} = {fn}" not in main: fails.append(f"chiamata fabbrica assente: {vm}")
for sym in ["val settingsPrefs =", "val settingsGroupsPrefs", "object : SettingsStore", "object : SettingsGroupsStore"]:
    if sym in main: fails.append(f"simbolo inline residuo in MainActivity: {sym}")
# settingsPrefsEarly resta legittimamente in MainActivity (usi precoci): non vietato "evo4_settings" in main
for frag in ['"evo4_settings"', '"settings"', '"evo4_gruppi_impostazioni"', '"states"', '"query"',
             "ImpostazioniViewModel(", "SettingsGroupsViewModel("]:
    if frag not in w: fails.append(f"frammento assente nel wiring: {frag}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("SettingsWiringE30Check OK")
