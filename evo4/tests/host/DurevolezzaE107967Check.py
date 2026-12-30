#!/usr/bin/env python3
# Lotto 967 (E107/T6-45): guardia sorgente sul cablaggio di guarigione
# in MainActivity — nel launch di avvio del registro manuale, dopo il
# fetch riuscito, il re-push delle chiuse locali assenti sul server
# (ManualSessionSyncLogic.missingOnServer + pushAll) deve stare PRIMA
# di applyPulled, nello stesso blocco best-effort.
import pathlib
import sys

root = pathlib.Path(__file__).resolve().parents[2]
main = (root / "app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text(encoding="utf-8")

errors = []
start = main.find("Guarigione (lotto 967")
if start < 0:
    errors.append("commento/blocco di guarigione lotto 967 assente in MainActivity")
    block = ""
else:
    # Finestra allargata (lotto 969): il blocco ora ospita anche il
    # ciclo di ritentativo; la proprieta' sorvegliata non cambia.
    block = main[start:start + 4500]

# Lotto 969: nel ciclo il risultato del fetch riuscito si chiama «ok».
apply_needle = "applyPulled(ok.sessions)" if "applyPulled(ok.sessions)" in main else "applyPulled(fetched.sessions)"
for needle in ("missingOnServer", "pushAll(missing)", apply_needle):
    if needle not in block:
        errors.append(f"{needle} assente nel blocco di avvio manuale")

if not errors:
    i_missing = block.index("missingOnServer")
    i_push = block.index("pushAll(missing)")
    i_apply = block.index(apply_needle)
    if not (i_missing < i_push < i_apply):
        errors.append("ordine guarigione errato: atteso missingOnServer -> pushAll -> applyPulled")

if errors:
    for e in errors:
        print("FAIL967", e)
    sys.exit(1)
print("OK967 DurevolezzaE107 wiring MainActivity")
