#!/usr/bin/env python3
"""Lotto 844: guardia anti-recidiva errore di compilazione CI 1057.

Classe del difetto: dentro `call.state?.let { it.evoluzione... }` il
parametro implicito `it` di `let` e' lo stato della delega, non il
percorso del package -> `Unresolved reference 'evoluzione'`
(EvoluzioneViewModel.kt:1169, lotto 839). I check host testuali del
lotto 839 non compilano il ViewModel: l'errore e' emerso solo in CI.
Contromisura: nessun `let { it.<package>` nei sorgenti main e la forma
corretta con parametro esplicito resta al suo posto in collegaChatPasti.
"""
import pathlib, re, sys

root = pathlib.Path(__file__).resolve().parents[2]
main = root / "app/src/main/java"
vm = (main / "it/evoluzione/evo4/ui/evoluzione/EvoluzioneViewModel.kt").read_text()

fails = []
def need(cond, msg):
    if not cond:
        fails.append(msg)

# Fratelli metodo K: nessun `let { it.evoluzione` in tutti i sorgenti main.
for kt in main.rglob("*.kt"):
    text = kt.read_text()
    need("let { it.evoluzione" not in text,
         f"pattern vietato `let {{ it.evoluzione` in {kt.relative_to(main)}")

# Forma corretta: parametro esplicito di let in collegaChatPasti.
need("call.state?.let { st -> it.evoluzione.evo4.data.remote.MealDelegateLogic.statusText(st) }" in vm,
     "forma corretta con parametro esplicito assente in collegaChatPasti")

if fails:
    print("FAIL:", *fails, sep="\n- ")
    sys.exit(1)
print("MealDelegateCompile844Check.py OK: nessun `let { it.evoluzione` nei sorgenti main, forma corretta presente")
