#!/usr/bin/env python3
# Lotto 868 (guardia E67-b): la lettura di evoluzione.food_database deve
# essere cablata alla fonte in TUTTI gli anelli — interfaccia, trasporto
# Neon (richiesta+parsing), implementazioni, repository e i DUE chiamanti
# del catalogo (chat alimenti e ricerca Diario). Un anello mancante =
# FAIL: e' la classe del difetto E67-b (sorgente prevista, mai cablata).
import pathlib, sys
B = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/java/it/evoluzione/evo4"
def read(p): return (B / p).read_text(encoding="utf-8")
fails = []
def need(cond, msg):
    if not cond: fails.append(msg)

rds = read("data/remote/RemoteDataSource.kt")
need("fetchVerifiedFoods" in rds, "RemoteDataSource senza fetchVerifiedFoods")
need("FOOD_DATABASE" in rds and "food_database" in rds, "RemoteQueries senza query canonica food_database")

tr = read("data/remote/NeonRestTransport.kt")
need('"/food_database?' in tr or "/food_database?select=" in tr, "NeonRestRequests senza endpoint food_database")
need("fun verifiedFoods" in tr, "NeonRestTransport senza verifiedFoods (richiesta/parsing)")
need("fetchVerifiedFoods" in tr, "NeonRestTransport senza override fetchVerifiedFoods")
need('quantity = 100.0' in tr or "100.0, \"g\"" in tr, "parsing food_database senza quantita' 100 g (valori per 100 g)")

need("fetchVerifiedFoods" in read("data/remote/NotConnectedRemoteDataSource.kt"),
     "NotConnected senza fetchVerifiedFoods")
need("fetchVerifiedFoods" in read("data/remote/SessionRemoteDataSource.kt"),
     "SessionRemote senza delega fetchVerifiedFoods")
need("fun verifiedFoods" in read("data/repository/EvoRepository.kt"),
     "EvoRepository senza verifiedFoods()")

fcvm = read("ui/foodchat/FoodChatViewModel.kt")
need("verifiedDb" in fcvm and "verifiedFoods()" in fcvm,
     "FoodChatViewModel non alimenta verifiedDb dal repository")
dvm = read("ui/diario/DiarioViewModel.kt")
need("verifiedDb" in dvm and "verifiedFoods()" in dvm,
     "DiarioViewModel non alimenta verifiedDb dal repository")

if fails:
    print("VerifiedDb868Check FAIL:")
    for f in fails: print(" -", f)
    sys.exit(1)
print("VerifiedDb868Check OK: food_database cablata in interfaccia, trasporto, implementazioni, repository e nei due chiamanti del catalogo")
