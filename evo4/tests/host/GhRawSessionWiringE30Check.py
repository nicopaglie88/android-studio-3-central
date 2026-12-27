import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wire = (root/"app/src/main/java/it/evoluzione/evo4/GhRawSessionWiring.kt").read_text()
fails=[]
if "val ghRawHolder = GhRawSessionHolder()" not in main: fails.append("MainActivity non costruisce GhRawSessionHolder")
if "ghRawSessionRefresherRef" in main: fails.append("ghRawSessionRefresherRef residuo in MainActivity")
if "val ghRawSessionConfig = ghRawSessionConfigProvider { authPrefsEarly.getString(\"session\", null) }" not in main: fails.append("config grezzi non migrata al provider di wiring")
if main.count("ghRawHolder.refresher?.invoke(session)") != 2: fails.append(f"attesi 2 provider sessionRefresher sul holder, trovati {main.count('ghRawHolder.refresher?.invoke(session)')}")
if "ghRawHolder.refresher = { session ->" not in main: fails.append("assegnazione refresher non migrata al holder")
if "supabaseAuthClient.refreshSession(session, System.currentTimeMillis())" not in main: fails.append("corpo assegnazione refresher (passo 414) cambiato")
for needle in ["class GhRawSessionHolder", "var refresher", "fun ghRawSessionConfigProvider",
               "GoogleHealthRawAuthBridge.configForSession", "BuildConfig.SUPABASE_API_KEY",
               "deserializeAuthSession(savedSessionRaw())", "System.currentTimeMillis()"]:
    if needle not in wire: fails.append(f"manca in wiring: {needle}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("GhRawSessionWiringE30Check OK")
