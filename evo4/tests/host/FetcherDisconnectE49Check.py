#!/usr/bin/env python3
"""E49 (lotto 777): guardia anti-recidiva disconnect dei fetcher a mano.

Lezione CI 1008 (su HEAD e88586d): detekt verde, compilazione rossa —
FoodChatWiring.kt:48 «Unresolved reference 'conn'». Il lotto 766 aveva
aggiunto `.also { conn.disconnect() }` dopo `.getOrNull()`, ma `conn`
era una val locale al blocco runCatching: fuori scope. Le CI
precedenti si fermavano a detekt e non lo hanno mai mostrato.
Fratello della stessa classe: sharedOffFetcher in MainActivity non
disconnetteva mai.

Regole verificate su host, prima della CI:
- in tutto app/src/main/java nessun pattern `getOrNull().also {`
  seguito da disconnect (riferimento a variabile di scope interno);
- fetcher OFF prodotto (FoodChatWiring) e fetcher OFF ricerca
  (MainActivity, sharedOffFetcher): `var conn` esterno +
  `conn?.disconnect()` presente (forma finally);
- fetcher Gemini (FoodChatWiring): var esterno + finally invariati.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
failures = []


def check(cond, msg):
    if not cond:
        failures.append(msg)


main_dir = ROOT / "app/src/main/java"
all_kt = "\n".join(
    p.read_text() for p in sorted(main_dir.rglob("*.kt"))
)
check(
    not re.search(r"getOrNull\(\)\.also\s*\{[^}]*disconnect", all_kt),
    "pattern vietato: getOrNull().also { ... disconnect } — la connessione "
    "e' locale al runCatching e fuori scope (guasto CI 1008, lotto 766)",
)

food = (main_dir / "it/evoluzione/evo4/FoodChatWiring.kt").read_text()
check(
    food.count("conn?.disconnect()") >= 2,
    "FoodChatWiring: attesi disconnect in finally per fetcher OFF prodotto "
    "e fetcher Gemini (lotti 766/776)",
)
check(
    "var conn: java.net.HttpURLConnection? = null" in food,
    "FoodChatWiring: conn deve essere var esterna ai blocchi (lotto 776)",
)

main_act = (main_dir / "it/evoluzione/evo4/MainActivity.kt").read_text()
idx = main_act.find("sharedOffFetcher")
check(idx >= 0, "MainActivity: sharedOffFetcher assente")
segment = main_act[idx:idx + 1800] if idx >= 0 else ""
check(
    "var conn: java.net.HttpURLConnection? = null" in segment
    and "conn?.disconnect()" in segment
    and "finally" in segment,
    "MainActivity sharedOffFetcher: conn esterna + disconnect in finally "
    "mancanti (fratello E49, lotto 776)",
)

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("FetcherDisconnectE49Check OK")
