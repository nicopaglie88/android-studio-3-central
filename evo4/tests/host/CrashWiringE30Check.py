import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wire = (root/"app/src/main/java/it/evoluzione/evo4/CrashHandlerWiring.kt").read_text()
fails=[]
if "CrashHandlerWiring.install(this)" not in main: fails.append("MainActivity non chiama install")
if "setDefaultUncaughtExceptionHandler" in main: fails.append("gestore ancora inline in MainActivity")
if "crashPrefs" in main: fails.append("crashPrefs residuo in MainActivity")
for needle in ['"evo4_diagnostica"', '"last_crash"', ".commit()", "previousCrashHandler.uncaughtException", "GoogleHealthRawCrashGuard.crashRecord", "serializeCrashRecord"]:
    if needle not in wire: fails.append(f"manca in wiring: {needle}")
# ordine: install prima della creazione del database/repository
if main.index("CrashHandlerWiring.install(this)") > main.index("EvoDatabaseFactory.create(this)"):
    fails.append("install non precede la creazione del database")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("CrashWiringE30Check OK")
