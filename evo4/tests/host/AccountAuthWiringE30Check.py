import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wpath = root/"app/src/main/java/it/evoluzione/evo4/AccountAuthWiring.kt"
w = wpath.read_text() if wpath.exists() else ""
fails=[]
if "val accountViewModel = createAccountViewModel(this, ghRawHolder, repoHolder, neonHolder)" not in main:
    fails.append("chiamata fabbrica assente: accountViewModel")
for sym in ["val accountPrefs", "val authPrefs =", "val supabaseAuthClient", "val sessionEnsurer", "accountViewModel.ensureSessionFresh()"]:
    if sym in main: fails.append(f"simbolo inline residuo in MainActivity: {sym}")
for frag in ['"evo4_account"', '"evo4_auth"', '"session"', "NeonAuthHttpClient()",
             "ghRawHolder.refresher", "SessionEnsurer(", "repoHolder.ensurer = sessionEnsurer",
             "neonHolder.ensurer", "AccountViewModel(", "apiKeyPresent = true",
             "accountViewModel.ensureSessionFresh()", "BuildConfig.SUPABASE_API_KEY"]:
    if frag not in w: fails.append(f"frammento assente nel wiring: {frag}")
if "fun createAccountViewModel(" not in w: fails.append("fabbrica assente nel wiring")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("AccountAuthWiringE30Check OK")
