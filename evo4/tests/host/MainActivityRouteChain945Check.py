#!/usr/bin/env python3
"""Lotto 945: guardia strutturale sulla catena delle rotte in MainActivity.

Classe del difetto: CI 943 (52601469675) rossa per una riga fusa
(} } else if) nata dal taglio di un branch: il saldo graffe totale
resta 0, quindi la guardia di saldo (944) non basta.
Qui: (a) divieto del pattern "} } else" in tutti i .kt di src/main;
(b) intestazioni else if (route == ...) in MainActivity uniche;
(c) saldo graffe di MainActivity al netto di stringhe/commenti = 0.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
MAIN = ROOT / "app/src/main/java/it/evoluzione/evo4"
fail = []

# (a) pattern riga fusa in tutto src/main
for kt in MAIN.rglob("*.kt"):
    for i, line in enumerate(kt.read_text(encoding="utf-8").splitlines(), 1):
        if re.search(r"\}\s+\}\s*else\b", line) or re.search(r"\}\}\s*else\b", line):
            fail.append(f"riga fusa }} }} else in {kt.relative_to(MAIN)}:{i}")

src = (MAIN / "MainActivity.kt").read_text(encoding="utf-8")

# (b) intestazioni di rotta uniche
routes = re.findall(r'else if \(route == "([^"]+)"\)', src)
dup = sorted({r for r in routes if routes.count(r) > 1})
if dup:
    fail.append(f"intestazioni di rotta duplicate in MainActivity: {dup}")
if not routes:
    fail.append("nessuna intestazione di rotta trovata in MainActivity (guardia cieca)")

# (c) saldo graffe al netto di stringhe/commenti
def strip(s: str) -> str:
    out = []
    i, n = 0, len(s)
    state = "code"
    while i < n:
        c = s[i]
        if state == "code":
            if s.startswith("//", i):
                state = "line"; i += 2; continue
            if s.startswith("/*", i):
                state = "block"; i += 2; continue
            if s.startswith('"""', i):
                state = "triple"; i += 3; continue
            if c == '"':
                state = "str"; i += 1; continue
            if c == "'":
                state = "char"; i += 1; continue
            out.append(c); i += 1
        elif state == "line":
            if c == "\n":
                state = "code"; out.append(c)
            i += 1
        elif state == "block":
            if s.startswith("*/", i):
                state = "code"; i += 2
            else:
                i += 1
        elif state == "triple":
            if s.startswith('"""', i):
                state = "code"; i += 3
            else:
                i += 1
        else:
            q = '"' if state == "str" else "'"
            if c == "\\":
                i += 2
            elif c == q:
                state = "code"; i += 1
            else:
                i += 1
    return "".join(out)

diff = strip(src).count("{") - strip(src).count("}")
if diff != 0:
    fail.append(f"saldo graffe MainActivity {diff:+d}")

if fail:
    print("FAIL:", *fail, sep="\n - ")
    sys.exit(1)
print(f"MainActivityRouteChain945Check OK: {len(routes)} rotte uniche, nessuna riga fusa, saldo graffe 0")
