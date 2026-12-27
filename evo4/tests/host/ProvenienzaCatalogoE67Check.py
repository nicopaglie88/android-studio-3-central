#!/usr/bin/env python3
# Lotto 803 (E67, guardia della classe — metodo K): la provenienza
# disonesta del catalogo Diario non deve tornare. Regole sul sorgente:
# 1. FoodChatLogic dichiara le tre origini e la priorita' in
#    buildIntegratedCatalog (database > locale > storico);
# 2. lo statusText della riga con match distingue lo storico dal
#    database («storico pasti» presente, ramo per origine presente);
# 3. GeminiTextLogic non dice «dal tuo database» senza il controllo
#    allFromHistory.
import pathlib, sys

root = pathlib.Path(__file__).resolve().parents[2]
fc = (root / "app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatLogic.kt").read_text()
gt = (root / "app/src/main/java/it/evoluzione/evo4/ui/foodchat/GeminiTextLogic.kt").read_text()
fails = []
for token in ("CATALOG_ORIGIN_DATABASE", "CATALOG_ORIGIN_LOCAL", "CATALOG_ORIGIN_HISTORY",
              "verifiedDb", "originRank", "catalogProvenanceSummary"):
    if token not in fc:
        fails.append(f"FoodChatLogic senza {token}")
if "storico pasti (valori di un pasto passato, possibile stima)" not in fc:
    fails.append("statusText storico onesto assente")
if "trovato nel database verificato" not in fc:
    fails.append("statusText database verificato assente")
if "allFromHistory" not in gt:
    fails.append("GeminiTextLogic senza controllo allFromHistory")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("ProvenienzaCatalogoE67Check.py OK")
