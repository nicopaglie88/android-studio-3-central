#!/usr/bin/env python3
"""Lotto 958: guardia permanente anti-collisione `it` vs package in MainActivity.

Classe del difetto: la CI 956 (run 52620212939) e' fallita a
compileDebugKotlin con «MainActivity.kt:1621:36 Unresolved reference
'evoluzione'»: dentro `current.oggiLinea?.let { ... }` il nome `it` e' il
parametro implicito della lambda, quindi il riferimento pienamente
qualificato `it.evoluzione.evo4.ui.home.withOggiActivities(it, ...)` viene
catturato dalla variabile e non risolve il package.

Guardia (mirata, NON un divieto generale): in MainActivity.kt e' vietato
che il corpo di una lambda che introduce un `it` variabile — `.let`/`.also`
(con o senza `?.`) a `it` implicito, o qualsiasi lambda con header
esplicito `it ->` / `it: Tipo ->` — contenga `it.evoluzione.`.
Vietato anche il pattern puntuale `withOggiActivities(it,`.
Asserzione positiva: la fusione Oggi usa la forma corretta
`?.let { linea -> withOggiActivities(linea, ...)` con import dedicato.
Il prefisso `it.evoluzione.evo4.` resta legittimo ovunque NON ci sia un
`it` variabile in scope (uso prevalente nel repo): qui non si tocca.
"""
import pathlib
import re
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
                out.append(c) if c == "\n" else None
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


def match_brace(text: str, open_pos: int) -> int:
    d = 0
    for k in range(open_pos, len(text)):
        if text[k] == "{":
            d += 1
        elif text[k] == "}":
            d -= 1
            if d == 0:
                return k
    return len(text) - 1


PARAMS_RE = re.compile(
    r"^\s*(\(?\s*[A-Za-z_]\w*(?:\s*:\s*[A-Za-z_][\w.<>?, ]*)?"
    r"(?:\s*,\s*[A-Za-z_]\w*(?:\s*:\s*[A-Za-z_][\w.<>?, ]*)?)*\s*\)?)\s*->")


def header_param_names(body: str):
    """Nomi dei parametri espliciti in testa alla lambda, o None se impliciti."""
    m = PARAMS_RE.match(body[:300])
    if not m:
        return None
    names = re.findall(r"([A-Za-z_]\w*)\s*(?::|,|\)?\s*->)", m.group(1) + " ->")
    return names or None


def main() -> int:
    root = pathlib.Path(__file__).resolve().parents[2]
    target = root / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt"
    src = strip(target.read_text(encoding="utf-8"))
    errors = []

    # 1) Pattern puntuale della fuga 956.
    if "withOggiActivities(it," in src:
        errors.append("pattern della fuga 956 presente: withOggiActivities(it,")

    # 2) Corpi di lambda che introducono un `it` variabile.
    bodies = []
    for m in re.finditer(r"\??\.\s*(?:let|also)\s*\{", src):
        brace = src.find("{", m.start())
        bodies.append((brace, "scope let/also"))
    for m in re.finditer(r"\{", src):
        brace = m.start()
        names = header_param_names(src[brace + 1:])
        if names and names[0] == "it":
            bodies.append((brace, "lambda { it -> }"))
    seen = set()
    for brace, kind in bodies:
        if brace in seen:
            continue
        seen.add(brace)
        names = header_param_names(src[brace + 1:])
        if names and names[0] != "it":
            continue  # parametro nominato: `it` non e' in scope, forma legittima
        end = match_brace(src, brace)
        body = src[brace:end + 1]
        if "it.evoluzione." in body:
            line = src.count("\n", 0, brace) + 1
            errors.append(
                f"riferimento it.evoluzione. dentro lambda con `it` variabile "
                f"({kind}, graffa a riga {line})")

    # 3) Forma corretta della fusione Oggi (lotto 956, corretta dal 958).
    if not re.search(r"\?\.let\s*\{\s*linea\s*->\s*withOggiActivities\(linea,", src):
        errors.append("fusione Oggi non nella forma corretta "
                      "`?.let { linea -> withOggiActivities(linea, ...)`")
    if "import it.evoluzione.evo4.ui.home.withOggiActivities" not in src:
        errors.append("import di withOggiActivities assente in MainActivity.kt")

    if errors:
        for e in errors:
            print(f"ItPackageCollision958Check FAIL: {e}")
        return 1
    print("ItPackageCollision958Check OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
