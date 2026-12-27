import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wire = (root/"app/src/main/java/it/evoluzione/evo4/NeonSessionWiring.kt").read_text()
fails=[]
if "val neonHolder = NeonSessionHolder { authPrefsEarly.getString(\"session\", null) }" not in main: fails.append("MainActivity non costruisce NeonSessionHolder dalla sessione salvata")
if "neonSessionEnsurerRef" in main: fails.append("neonSessionEnsurerRef residuo in MainActivity")
if "fun neonConfigEnsured" in main: fails.append("neonConfigEnsured ancora locale in MainActivity")
if main.count("neonHolder.configEnsured()") != 5: fails.append(f"attese 5 chiamate configEnsured, trovate {main.count('neonHolder.configEnsured()')}")
if "neonHolder.ensurer = {" not in main: fails.append("assegnazione ensurer non migrata al holder")
if "sessionEnsurer.ensuredConfig(System.currentTimeMillis())" not in main: fails.append("corpo assegnazione ensurer cambiato")
for needle in ["class NeonSessionHolder", "var ensurer", "fun configEnsured()",
               "ensurer?.invoke()", "AppRemoteConfig.neonConfig", "BuildConfig.SUPABASE_API_KEY",
               "deserializeAuthSession(savedSessionRaw())", "System.currentTimeMillis()"]:
    if needle not in wire: fails.append(f"manca in wiring: {needle}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("NeonSessionWiringE30Check OK")
