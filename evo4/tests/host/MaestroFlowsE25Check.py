#!/usr/bin/env python3
"""E25 (lotto 705) — guardia anti-obsolescenza dei flussi Maestro.

Verifica su host, senza emulatore:
1. ogni flusso maestro/*.yaml e' YAML valido multi-documento con appId;
2. ogni stringa asserita visibile (assertVisible/tapOn con testo
   letterale) esiste nelle sorgenti app (app/src/main) — un flusso che
   asserisce un testo rimosso dall'app e' obsoleto e qui diventa rosso;
3. divieti anti-regressione: nessun flusso cita «Aggiungi pasto»
   (pulsante rimosso, E21/E23); il flusso Dashboard non contiene
   scrollUntilVisible/scroll (piano unico, I-DAS-01, lotto 703).
Esce 0 e stampa MAESTRO-E25-OK se tutto verde.
"""
import pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
FLOWS = sorted((ROOT / "maestro").glob("*.yaml"))
SRC = ""
for kt in (ROOT / "app" / "src" / "main").rglob("*.kt"):
    SRC += kt.read_text(encoding="utf-8", errors="ignore")

try:
    import yaml
except ImportError:
    yaml = None

errors = []
for flow in FLOWS:
    raw = flow.read_text(encoding="utf-8")
    # i commenti (#) non sono comandi Maestro: la guardia guarda i passi
    text = "\n".join(l for l in raw.splitlines() if not l.lstrip().startswith("#"))
    if yaml is not None:
        docs = [d for d in yaml.safe_load_all(text) if d is not None]
        # primo documento = header (appId), resto = passi
        if not any(isinstance(d, dict) and "appId" in d for d in docs):
            errors.append(f"{flow.name}: appId assente")
    if "Aggiungi pasto" in text:
        errors.append(f"{flow.name}: cita «Aggiungi pasto» (rimosso, E21/E23)")
    for m in re.finditer(r'(?:assertVisible|tapOn):\s*"([^".*][^"]*)"', text):
        label = m.group(1)
        if label not in SRC:
            errors.append(f"{flow.name}: testo asserito non presente nelle sorgenti app: «{label}»")

dash = "\n".join(l for l in (ROOT / "maestro" / "01-avvio-dashboard.yaml").read_text(encoding="utf-8").splitlines() if not l.lstrip().startswith("#"))
if "scrollUntilVisible" in dash or re.search(r"^- scroll", dash, re.M):
    errors.append("01-avvio-dashboard.yaml: contiene uno scroll (piano unico I-DAS-01)")

if errors:
    print("MAESTRO-E25-FAIL")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print(f"MAESTRO-E25-OK ({len(FLOWS)} flussi)")
