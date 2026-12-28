#!/usr/bin/env python3
"""Lotto 846 (E78) — guardia anti-recidiva della persistenza presunte
(lotto 845). La persistenza regge solo se TUTTI gli anelli restano:
versione DB 2, migrazione 1->2 con le due ADD COLUMN, registrazione
nella factory (senza: Room non apre il DB v1 sul telefono), mapper
nei due versi, calcolo alla chiusura nel ViewModel, riga salvata
che vince nel dettaglio. Un anello perso in silenzio = regressione.
Uso: python3 SedutaPresuntePersist846Check.py [radice evo4]
"""
import pathlib
import sys

ROOT = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else pathlib.Path(__file__).resolve().parents[2]
B = ROOT / "app/src/main/java/it/evoluzione/evo4"
fails = []


def read(rel):
    p = B / rel
    return p.read_text(encoding="utf-8") if p.exists() else ""


def need(cond, label):
    if not cond:
        fails.append(label)


room = read("data/local/room/RoomEntities.kt")
need("DATABASE_VERSION = 2" in room, "DATABASE_VERSION deve restare 2")
need("DATABASE_VERSION = 1" not in room, "DATABASE_VERSION tornato a 1")

mig = read("data/local/room/EvoMigrations.kt")
need("Migration(1, 2)" in mig, "MIGRATION_1_2 deve essere Migration(1, 2)")
need("ADD COLUMN presunteKcal REAL" in mig, "migrazione senza ADD COLUMN presunteKcal REAL")
need("ADD COLUMN presunteTesto TEXT" in mig, "migrazione senza ADD COLUMN presunteTesto TEXT")
need("TABLE_SESSIONS" in mig, "migrazione non ancorata a TABLE_SESSIONS")

factory = read("data/local/room/EvoDatabaseFactory.kt")
need("addMigrations(EvoMigrations.MIGRATION_1_2)" in factory,
     "factory non registra MIGRATION_1_2 (DB v1 non apribile)")

went = read("data/local/room/WorkoutEntities.kt")
need(went.count("presunteKcal") >= 3, "WorkoutEntities: campo/mapper presunteKcal incompleti")
need(went.count("presunteTesto") >= 3, "WorkoutEntities: campo/mapper presunteTesto incompleti")

models = read("data/model/WorkoutModels.kt")
need("val presunteKcal: Double? = null" in models, "record senza presunteKcal default null")
need("val presunteTesto: String? = null" in models, "record senza presunteTesto default null")

vm = read("ui/seduta/SedutaViewModel.kt")
need("presuntePesiAtClosure(closed, bodyWeightKg)" in vm,
     "close() non applica presuntePesiAtClosure col peso corrente")

logic = read("ui/seduta/SedutaLogic.kt")
need("val storedTesto = session.presunteTesto" in logic and "lines += storedTesto" in logic,
     "sessionAnalysisLines: la riga salvata non vince piu' sul ricalcolo")

energia = read("ui/seduta/SedutaEnergiaLogic.kt")
need("fun presuntePesiAtClosure(" in energia, "presuntePesiAtClosure assente")
need("session.presunteKcal != null" in energia, "guardia 'gia' salvato' assente in presuntePesiAtClosure")

if fails:
    print("SEDUTA-PRESUNTE-PERSIST-846-FAIL")
    for f in fails:
        print(" -", f)
    sys.exit(1)
print("SEDUTA-PRESUNTE-PERSIST-846-OK")
