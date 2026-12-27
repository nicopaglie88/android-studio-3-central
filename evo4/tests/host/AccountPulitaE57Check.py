#!/usr/bin/env python3
"""E57 (lotto 785): guardia C.8 (struttura) — AccountScreen senza gergo
«Accesso Neon» e stato capacita' fuori dalla riga dell'etichetta."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
fail = []
def check(c, m):
    if not c: fail.append(m)
scr = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/account/AccountScreen.kt").read_text()
check("Accesso Neon" not in scr, "AccountScreen: gergo Accesso Neon ancora presente")
check('Text("Accesso"' in scr, "AccountScreen: titolo scheda Accesso assente")
caps = scr[scr.index("state.capabilities.forEach"):]
check("Spacer(Modifier.weight(1f))" not in caps, "AccountScreen: stato capacita' ancora spinto in coda alla riga etichetta")
check(caps.index("capability.available") > caps.index("capability.label"), "AccountScreen: stato capacita' non sotto l'etichetta")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("AccountPulitaE57Check.py OK: titolo Accesso, stato capacita' su riga propria")
