#!/usr/bin/env python3
"""Lotto 889 (scheda n. 9) — guardia anti-recidiva del flag
singolo-manubrio. La regola regge solo se TUTTI gli anelli restano:
versione DB 3, migrazione 2->3 con le due ADD COLUMN, registrazione
nella factory, mapper Room nei due versi per scheda e seduta, seme
per nome limitato ai 3 esercizi espliciti, volume x2 in UN solo punto
del modello seduta e nel volume pianificato, peso salvato mai
raddoppiato. Un anello perso in silenzio = regressione.
Uso: python3 Manubri889GuardCheck.py [radice evo4]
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
need("DATABASE_VERSION = 3" in room, "DATABASE_VERSION deve essere 3")

mig = read("data/local/room/EvoMigrations.kt")
need("MIGRATION_2_3" in mig and "Migration(2, 3)" in mig, "migrazione 2->3 presente")
need(mig.count("ADD COLUMN singleDumbbell INTEGER NOT NULL DEFAULT 0") == 2,
     "due ADD COLUMN singleDumbbell (scheda e seduta)")
need("TABLE_PLAN_EXERCISES" in mig and "TABLE_SESSION_EXERCISES" in mig,
     "migrazione sulle tabelle esercizi scheda e seduta")

fac = read("data/local/room/EvoDatabaseFactory.kt")
need("MIGRATION_1_2, EvoMigrations.MIGRATION_2_3" in fac, "factory registra MIGRATION_2_3")

ent = read("data/local/room/WorkoutEntities.kt")
need(ent.count("singleDumbbell") >= 8, "entity e mapper Room portano il flag nei due versi")

models = read("data/model/WorkoutModels.kt")
need("fun defaultSingleDumbbell" in models, "seme per nome presente nel modello")
for name in ("panca inclinata", "panca piana", "alzate laterali"):
    need(name in models, f"seme esplicito presente: {name}")
need("if (singleDumbbell) 2.0 else 1.0" in models, "volume seduta x2 col flag nel modello")
need("pe.singleDumbbell || defaultSingleDumbbell(pe.exerciseName)" in models,
     "fromPlanDay eredita flag o seme")

pian = read("ui/pianificazione/PianificazioneLogic.kt")
need("if (load.singleDumbbell) 2.0 else 1.0" in pian, "volume pianificato x2 col flag")

for rel, label in (
    ("ui/scheda/PlanEditLogic.kt", "addExercise semina il flag"),
    ("ui/scheda/PlanPdfImportLogic.kt", "import PDF semina il flag"),
    ("data/sync/WorkoutPullLogic.kt", "pull dal server semina il flag"),
    ("ui/backup/BackupImportLogic.kt", "import backup semina il flag"),
):
    need("defaultSingleDumbbell" in read(rel), label)

seduta = read("ui/seduta/SedutaLogic.kt")
need("weightProposed" in seduta, "lotto 890: SetRow.weightProposed presente")
screen = read("ui/seduta/SedutaScreen.kt")
need("row.weightProposed" in screen and "EvoTokens.Danger" in screen,
     "lotto 890: peso proposto reso in rosso nella schermata seduta")

if fails:
    print("Manubri889GuardCheck FALLITA:")
    for f in fails:
        print(" -", f)
    sys.exit(1)
print("Manubri889GuardCheck OK")
