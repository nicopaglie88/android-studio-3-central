#!/usr/bin/env python3
# Lotto 969 (E107/E112, T6-45 seconda meta'): guardie sorgente —
# (1) MainActivity: il lancio di avvio della guarigione manuale e' un
# CICLO guidato da ManualSessionSyncLogic.healingDecision (tetto
# tentativi nella decisione pura) con delay tra i tentativi, e dentro
# il ciclo restano missingOnServer + pushAll PRIMA di applyPulled;
# (2) WorkoutSyncHttpClient.verifyCounts usa buildManualCountRequest
# PRIMA del confronto countsMatch.
import pathlib
import sys

root = pathlib.Path(__file__).resolve().parents[2]
main = (root / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text(encoding="utf-8")
client = (root / "app/src/main/java/it/evoluzione/evo4/data/sync/WorkoutSyncHttpClient.kt").read_text(encoding="utf-8")

errors = []
start = main.find("Guarigione NON one-shot (lotto 969")
if start < 0:
    errors.append("commento/blocco guarigione lotto 969 assente in MainActivity")
    block = ""
else:
    block = main[start:start + 3500]

for needle in ("healingDecision", "while", "delay(20_000)", "missingOnServer", "pushAll(missing)", "applyPulled(ok.sessions)"):
    if needle not in block:
        errors.append(f"{needle} assente nel ciclo di guarigione in MainActivity")

if not errors:
    i_missing = block.index("missingOnServer")
    i_push = block.index("pushAll(missing)")
    i_apply = block.index("applyPulled(ok.sessions)")
    if not (i_missing < i_push < i_apply):
        errors.append("ordine guarigione errato: atteso missingOnServer -> pushAll -> applyPulled")
    if block.index("healingDecision") > block.index("missingOnServer"):
        errors.append("la decisione del ciclo deve guidare il while prima del fetch/guarigione")

vstart = client.find("fun verifyCounts")
vblock = client[vstart:vstart + 2500] if vstart >= 0 else ""
if "buildManualCountRequest" not in vblock:
    errors.append("verifyCounts non usa buildManualCountRequest")
elif "countsMatch" not in vblock or vblock.index("buildManualCountRequest") > vblock.index("countsMatch"):
    errors.append("verifyCounts: il conteggio manuale deve precedere countsMatch")
if "expectedCounts" not in vblock:
    errors.append("verifyCounts non corregge l'atteso con expectedCounts")

if errors:
    for e in errors:
        print("FAIL969", e)
    sys.exit(1)
print("OK969 ConteggiManuali wiring (MainActivity ciclo + verifyCounts)")
