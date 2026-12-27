#!/usr/bin/env python3
"""E30/E49 (lotto 779): guardia anti-recidiva LongMethod su FoodChatWiring.

Lezione CI 1009 (su HEAD f4fe246): detekt FAILURE, 1 weighted issue —
LongMethod su createFoodChatViewModel (62/60). Il lotto 776 aveva
riscritto il fetcher OFF prodotto inline (var conn + try/finally +
commento) facendo crescere la funzione di cablaggio oltre soglia.
La baseline non si ri-ancora su una crescita reale: il fetcher va
estratto in funzione nominata (lotto 778) e questa guardia misura
su host la lunghezza delle due funzioni prima della CI.

Misura (approssimazione dichiarata di detekt LongMethod): righe del
corpo dalla firma alla chiusura a colonna 0, escluse righe vuote e
righe di solo commento (// o blocco * ...). Soglia: < 60 per entrambe.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
failures = []


def check(cond, msg):
    if not cond:
        failures.append(msg)


def function_body_lines(text, signature_regex):
    lines = text.splitlines()
    start = None
    for i, line in enumerate(lines):
        if re.search(signature_regex, line):
            start = i
            break
    if start is None:
        return None
    body = []
    for line in lines[start + 1:]:
        if line == "}":
            break
        stripped = line.strip()
        if not stripped:
            continue
        if stripped.startswith("//") or stripped.startswith("*") or stripped.startswith("/*"):
            continue
        body.append(line)
    return body


food_path = ROOT / "app/src/main/java/it/evoluzione/evo4/FoodChatWiring.kt"
food = food_path.read_text()

fetch = function_body_lines(food, r"^suspend fun fetchOffProductText\(")
check(
    fetch is not None,
    "FoodChatWiring: funzione top-level fetchOffProductText assente "
    "(il fetcher OFF prodotto deve stare fuori da createFoodChatViewModel, lotto 778)",
)
if fetch is not None:
    fetch_text = "\n".join(fetch)
    check(len(fetch) < 60, f"fetchOffProductText troppo lunga: {len(fetch)} righe (soglia detekt 60)")
    check(
        "var conn: java.net.HttpURLConnection? = null" in fetch_text
        and "finally" in fetch_text
        and "conn?.disconnect()" in fetch_text,
        "fetchOffProductText: var conn esterna + disconnect in finally mancanti (guardia 777)",
    )
    check(
        "openFoodFactsProductUrl(gtin)" in fetch_text
        and "10_000" in fetch_text
        and "15_000" in fetch_text
        and "EVO4/655 Android" in fetch_text,
        "fetchOffProductText: URL/timeout/User-Agent del fetcher 655 cambiati (I-DAT-06)",
    )

create = function_body_lines(food, r"^fun createFoodChatViewModel\(")
check(create is not None, "FoodChatWiring: createFoodChatViewModel assente")
if create is not None:
    check(
        len(create) < 60,
        f"createFoodChatViewModel troppo lunga: {len(create)} righe (soglia detekt 60, guasto CI 1009)",
    )
    create_text = "\n".join(create)
    check(
        "fetchOffProductText(gtin)" in create_text,
        "createFoodChatViewModel: productFetcher deve delegare a fetchOffProductText (lotto 778)",
    )
    check(
        "openFoodFactsProductUrl" not in create_text,
        "createFoodChatViewModel: il fetcher OFF prodotto e' tornato inline (recidiva CI 1009)",
    )

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("FoodChatWiringLengthE30Check OK")
