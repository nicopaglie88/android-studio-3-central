#!/usr/bin/env python3
"""Lotto 876 — guardia del lotto 875 (pacchetto K, K8 + detekt):
Eccezione apertura
ChatGPT registrata (non inghiottita) in MainActivity, baseline detekt
ri-ancorata alla firma corrente di DiarioScreen."""
import pathlib
ROOT = pathlib.Path(__file__).resolve().parents[2]
B = ROOT / "app/src/main/java/it/evoluzione/evo4"
logic = (B / "ui/diario/DiarioLogic.kt").read_text()
main = (B / "MainActivity.kt").read_text()
baseline = (ROOT / "config/detekt/detekt-baseline.xml").read_text()
fails = []
def ck(cond, label):
    print(("OK  " if cond else "FAIL ") + label)
    if not cond: fails.append(label)
# Lotto 882: la forma 875 (URL esatto in costante) e' stata SUPERATA
# dalla decisione 19:59 (forma primaria via Worker, lotto 881): qui si
# asserisce l'assenza della costante, senza riscrivere l'URL.
ck("FOOD_CHAT_URL" not in logic, "K8-875/882: costante FOOD_CHAT_URL assente (forma via Worker, lotto 881)")
ck('android.util.Log.w("EVO4-Diario"' in main, "detekt-875: Log.w nella catch apertura ChatGPT")
ck("ActivityNotFoundException" in main and '"Nessuna app/browser per la chat alimenti", e)' in main, "detekt-875: eccezione passata al log (non inghiottita)")
ck(baseline.count("onOpenFoodChat: () -&gt; Unit = {}") == 2, "detekt-875: baseline ri-ancorata (LongMethod+LongParameterList DiarioScreen)")
ck("SwallowedException:MainActivity.kt$MainActivity$e: ActivityNotFoundException" not in baseline, "detekt-875: nessun nuovo ID SwallowedException in baseline (risolto nel codice)")
print("FAILURES:", len(fails))
raise SystemExit(1 if fails else 0)
