#!/usr/bin/env python3
"""Lotto 842: guardia anti-recidiva TooManyFunctions su EvoluzioneViewModel.

Classe del difetto: CI 1055 FAILURE — detekt TooManyFunctions 25/25 su
EvoluzioneViewModel dopo che il lotto 839 ha aggiunto collegaChatPasti().
La baseline NON sopprime TooManyFunctions (prova CI 819, lotto 820):
l'unica contromisura stabile e' il conteggio REALE sotto soglia.
Qui si conta come detekt (funzioni dichiarate dentro la classe,
indentate; le top-level a indentazione 0 non contano) e si verifica
che l'estrazione del lotto 841 resti al suo posto.
"""
import pathlib, re, sys

root = pathlib.Path(__file__).resolve().parents[2]
src = (root / "app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneViewModel.kt").read_text()

fails = []
def need(cond, msg):
    if not cond:
        fails.append(msg)

# Conteggio tipo-detekt: dichiarazioni fun indentate (membro di classe).
member_funs = re.findall(r"^    (?:private\s+|internal\s+|protected\s+)?(?:suspend\s+)?fun\s+\w+", src, re.M)
need(len(member_funs) <= 24, f"conteggio funzioni EvoluzioneViewModel = {len(member_funs)} (>24: soglia detekt 25 a rischio)")

# Estrazione lotto 841: helper top-level presente, tre privati assenti.
need(re.search(r"^internal fun <T> resolveProviderOrFallback", src, re.M) is not None,
     "helper top-level resolveProviderOrFallback assente (estrazione 841 persa)")
for name in ("resolveRawReader", "resolveRawResumeReader", "resolveRawConfig"):
    need(f"private fun {name}(" not in src, f"metodo privato {name} tornato nella classe (conteggio a rischio)")

if fails:
    print("FAIL:", *fails, sep="\n- ")
    sys.exit(1)
print(f"EvoluzioneVmTooManyFunctions842Check.py OK: funzioni membro = {len(member_funs)} (<=24), estrazione 841 al suo posto")
