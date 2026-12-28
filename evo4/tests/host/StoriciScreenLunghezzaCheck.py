#!/usr/bin/env python3
"""Lotto 825 (E28, riparazione CI 1041): guardia anti-recidiva LongMethod
su StoriciScreen.

CI 52253684864 (HEAD e3ffb1fd, lotti 822+823): detekt LongMethod
62/60 su StoriciScreen — il lotto 823 ha allungato la funzione inline
(interactionSource + indication sulla riga seduta) oltre soglia, senza
voce di baseline e senza guardia host. Contromisura lotto 824:
estrazione della riga in StoriciRowCard. Questa guardia approssima il
conteggio detekt (righe di codice: non vuote, non di solo commento)
nel corpo di ciascuna funzione e richiede <= 60, cosi' la recidiva
si vede su host PRIMA della CI.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = (ROOT / "app/src/main/java/it/evoluzione/evo4/ui/storici/StoriciScreen.kt").read_text()
failures = []


def check(cond, msg):
    if not cond:
        failures.append(msg)


def function_body(name):
    m = re.search(r"^(?:private\s+)?fun %s\(" % re.escape(name), SRC, re.M)
    if m is None:
        return None
    # Il corpo inizia alla graffa DOPO la parentesi chiusa della firma
    # (i default `= {}` dei parametri contengono graffe proprie).
    paren = 0
    i = m.start()
    while True:
        if SRC[i] == "(":
            paren += 1
        elif SRC[i] == ")":
            paren -= 1
            if paren == 0:
                break
        i += 1
    start = SRC.index("{", i)
    depth = 0
    for i in range(start, len(SRC)):
        if SRC[i] == "{":
            depth += 1
        elif SRC[i] == "}":
            depth -= 1
            if depth == 0:
                return SRC[start:i + 1]
    return None


def code_lines(body):
    n = 0
    in_block = False
    for line in body.splitlines():
        s = line.strip()
        if in_block:
            if "*/" in s:
                in_block = False
                s = s.split("*/", 1)[1].strip()
            else:
                continue
        if s.startswith("/*"):
            if "*/" not in s:
                in_block = True
            continue
        if not s or s.startswith("//"):
            continue
        n += 1
    return n


for fname in ("StoriciScreen", "StoriciRowCard"):
    body = function_body(fname)
    check(body is not None, f"{fname}: funzione assente in StoriciScreen.kt")
    if body is not None:
        n = code_lines(body)
        check(n <= 60, f"{fname}: lunghezza approssimata {n} > 60 (soglia detekt LongMethod)")

row = function_body("StoriciRowCard") or ""
check("combinedClickable" in row, "StoriciRowCard: combinedClickable assente (tap/pressione lunga riga seduta)")
check("LocalIndication.current" in row, "StoriciRowCard: indication di feedback assente (fuga T6-26)")
check("onOpenSession(sessionId)" in row, "StoriciRowCard: tap dettaglio seduta assente")
check("val sessionId = row.id" in row, "StoriciRowCard: id non catturato in val locale (smart cast in lambda)")

if failures:
    print("FAIL StoriciScreenLunghezzaCheck:")
    for f in failures:
        print(" -", f)
    sys.exit(1)
print("OK StoriciScreenLunghezzaCheck")
