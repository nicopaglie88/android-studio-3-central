#!/usr/bin/env python3
"""Lotto 944: guardia permanente di bilanciamento graffe su MainActivity.kt.

Classe del difetto: la CI 942 (run 52600376969, bc16f185) e' fallita a
compileDebugKotlin per una graffa persa in MainActivity (saldo +1) che la
suite host non intercetta perche' non compila i file Compose.
Saldo calcolato al netto di stringhe, char e commenti (stesso metodo
della guardia SecondaryScreensGraffe933Check).
"""
import pathlib
import sys

def strip(src: str) -> str:
    out = []
    i, n = 0, len(src)
    state = "code"
    while i < n:
        c = src[i]
        if state == "code":
            if src.startswith("//", i):
                state = "line"; i += 2; continue
            if src.startswith("/*", i):
                state = "block"; i += 2; continue
            if src.startswith('"""', i):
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
            if src.startswith("*/", i):
                state = "code"; i += 2
            else:
                i += 1
        elif state == "triple":
            if src.startswith('"""', i):
                state = "code"; i += 3
            else:
                i += 1
        else:  # str / char
            q = '"' if state == "str" else "'"
            if c == "\\":
                i += 2
            elif c == q:
                state = "code"; i += 1
            else:
                i += 1
    return "".join(out)

root = pathlib.Path(__file__).resolve().parents[2]
target = root / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt"
src = strip(target.read_text(encoding="utf-8"))
diff = src.count("{") - src.count("}")
if diff != 0:
    print(f"MainActivityGraffe944Check FAIL: saldo graffe {diff:+d} in MainActivity.kt")
    sys.exit(1)
print("MainActivityGraffe944Check OK")
