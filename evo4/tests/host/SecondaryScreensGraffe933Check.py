#!/usr/bin/env python3
"""Lotto 933: guardia permanente anti-graffa-residua in SecondaryScreensSection.

Difetto CI 931/932: la rimozione del branch `statoSync` (lotto 931) ha
lasciato una graffa di chiusura in piu' (riga `}  }` prima di
`} else if (id == "flussiMaestro")`): la funzione si chiudeva in
anticipo e compileDebugKotlin falliva in CI, mentre la suite host —
che non compila i file Compose — restava verde.

Regole verificate qui, su host, prima della CI:
- bilanciamento graffe di SecondaryScreensSection.kt (al netto di
  stringhe, caratteri e commenti): mai negativo, zero a fine file;
- nessun file .kt in src/main contiene il pattern anomalo di chiusura
  doppia su una riga (`}  }` a inizio riga, a meno di spazi).
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
MAIN = ROOT / "app/src/main"
TARGET = MAIN / "java/it/evoluzione/evo4/SecondaryScreensSection.kt"
failures = []


def strip_code(text):
    out = []
    i, n = 0, len(text)
    state = None  # None | 'line' | 'block' | 'str' | 'raw' | 'char'
    block_depth = 0
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if state is None:
            if c == "/" and nxt == "/":
                state = "line"; i += 2; continue
            if c == "/" and nxt == "*":
                state = "block"; block_depth = 1; i += 2; continue
            if c == '"' and text[i:i + 3] == '"""':
                state = "raw"; out.append("   "); i += 3; continue
            if c == '"':
                state = "str"; out.append(" "); i += 1; continue
            if c == "'":
                state = "char"; out.append(" "); i += 1; continue
            out.append(c); i += 1; continue
        if state == "line":
            if c == "\n":
                state = None; out.append(c)
            i += 1; continue
        if state == "block":
            if c == "/" and nxt == "*":
                block_depth += 1; i += 2; continue
            if c == "*" and nxt == "/":
                block_depth -= 1; i += 2
                if block_depth == 0:
                    state = None
                continue
            if c == "\n":
                out.append(c)
            i += 1; continue
        if state == "raw":
            if text[i:i + 3] == '"""':
                state = None; out.append("   "); i += 3; continue
            if c == "\n":
                out.append(c)
            i += 1; continue
        if state in ("str", "char"):
            if c == "\\":
                i += 2; continue
            if (state == "str" and c == '"') or (state == "char" and c == "'"):
                state = None
            if c == "\n":
                out.append(c)
            i += 1; continue
    return "".join(out)


# 1) bilanciamento graffe sul file bersaglio
code = strip_code(TARGET.read_text(encoding="utf-8"))
depth = 0
min_depth = 0
for ch in code:
    if ch == "{":
        depth += 1
    elif ch == "}":
        depth -= 1
        min_depth = min(min_depth, depth)
if min_depth < 0:
    failures.append(f"SecondaryScreensSection.kt: bilanciamento graffe negativo ({min_depth})")
if depth != 0:
    failures.append(f"SecondaryScreensSection.kt: graffe non bilanciate a fine file (saldo {depth})")

# 2) pattern anomalo `}  }` in tutto src/main
anomalous = re.compile(r"^\s*\}\s+\}\s*$")
for kt in MAIN.rglob("*.kt"):
    for lineno, line in enumerate(kt.read_text(encoding="utf-8").splitlines(), 1):
        if anomalous.match(line):
            failures.append(f"{kt.relative_to(ROOT)}:{lineno}: chiusura doppia anomala: {line.strip()!r}")

if failures:
    for f in failures:
        print("FAIL:", f)
    sys.exit(1)
print("SecondaryScreensGraffe933Check OK")
