#!/usr/bin/env python3
"""Lotto 882 — guardia del lotto 881 (pacchetto K, K8 forma primaria):
l'URL esatto della conversazione NON compare in NESSUN file del
sorgente app ne' dei test host (vive solo lato Worker); il flusso via
Worker (endpoint, logica, client, cablaggio MainActivity) e' presente;
la costante FOOD_CHAT_URL e' assente. Sostituisce la guardia 876, che
asseriva la forma scartata dalla principale (19:59)."""
import pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/java/it/evoluzione/evo4"
TESTS = ROOT / "tests/host"
logic = (APP / "data/remote/FoodChatUrlLogic.kt").read_text()
client = (APP / "data/remote/FoodChatUrlHttpClient.kt").read_text()
main = (APP / "MainActivity.kt").read_text()
diario = (APP / "ui/diario/DiarioLogic.kt").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)

# Il bersaglio esatto (identificatori della conversazione) non deve
# comparire in nessun sorgente app: si verifica per frammenti, senza
# riscrivere l'URL per intero in questa guardia.
FRAGMENTS = ["6b0042de-" + "1100-83eb-adb4", "6b0040e437b8" + "8191b21c6d8e4ae22308", "chatgpt.com" + "/g/"]
offenders = []
for base in (APP, TESTS):
    for p in base.rglob("*"):
        if p.is_file() and p.name != "FoodChatUrlK882Check.py":
            try: text = p.read_text()
            except Exception: continue
            for frag in FRAGMENTS:
                if frag in text: offenders.append(f"{p.name}:{frag}")
ck(not offenders, f"K8-882: nessun frammento dell'URL esatto in app/test host {offenders}")
ck("FOOD_CHAT_URL" not in diario and "FOOD_CHAT_URL" not in main, "K8-882: costante FOOD_CHAT_URL assente")
ck('CHAT_URL_ENDPOINT' in logic and "/diario/chat-url" in logic, "K8-882: endpoint Worker in FoodChatUrlLogic")
ck('"Authorization" to "Bearer $token"' in logic, "K8-882: JWT solo in header Bearer")
ck("body = null" in logic, "K8-882: nessun corpo nella richiesta")
ck("FoodChatUrlHttpClient" in client and "fetchUrl" in client, "K8-882: client di trasporto presente")
ck("FoodChatUrlHttpClient" in main and "configEnsured().bearerToken" in main, "K8-882: MainActivity chiede l'URL al Worker col JWT di sessione")
ck('Log.w("EVO4-Diario"' in main, "K8-882: eccezione apertura registrata (non inghiottita)")
ck("NO_SESSION_TEXT" in main and "NETWORK_ERROR_TEXT" in main and "NO_URL_TEXT" in main, "K8-882: esiti onesti distinti in MainActivity")
print("FAILURES:", len(fails))
raise SystemExit(1 if fails else 0)
