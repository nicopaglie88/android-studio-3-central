#!/usr/bin/env python3
"""Guardia sorgente lotto 979 (scheda n. 35, fronte E118): il marcatore
«una gamba» (LegMark) e' presente in SedutaScreen negli STESSI 2 punti
del marcatore manubrio; legMarkVisible vive in SedutaLogic alimentato
da defaultPerLeg in buildSeduta; in WorkoutModels defaultPerLeg e'
la sede unica della regola e volumeKg NON e' toccato dalla semantica
per-gamba (nessuna x2 legata a perLeg/defaultPerLeg)."""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
screen = (root / "ui/seduta/SedutaScreen.kt").read_text()
logic = (root / "ui/seduta/SedutaLogic.kt").read_text()
models = (root / "data/model/WorkoutModels.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("private fun LegMark()" in screen, "Composable LegMark assente in SedutaScreen")
check(screen.count("LegMark()") >= 3, "LegMark non richiamata nei 2 punti (def + 2 chiamate)")
check(screen.count("if (legMarkVisible(") == 2, "legMarkVisible deve guidare LegMark in esattamente 2 punti")
check(screen.count("if (dumbbellMarkVisible(") == 2, "punti DumbbellMark alterati (devono restare 2)")
check("val perLeg: Boolean = false" in logic, "ExerciseBlock.perLeg assente")
check("fun legMarkVisible(block: ExerciseBlock): Boolean = block.perLeg" in logic,
      "legMarkVisible assente o alterata")
check("perLeg = defaultPerLeg(ex.exerciseName)" in logic, "buildSeduta non valorizza perLeg da defaultPerLeg")
check("fun defaultPerLeg(exerciseName: String): Boolean" in models, "defaultPerLeg assente in WorkoutModels")
check('"bulgaro"' in models, "regola 'bulgaro' assente in defaultPerLeg")
# Semantica volume dichiarata: nessun raddoppio legato al per-gamba.
check("perLeg" not in models, "WorkoutModels non deve conoscere perLeg (volume invariato)")
vol = models[models.index("val volumeKg"):models.index("enum class SessionStatus")]
check("defaultPerLeg" not in vol, "volumeKg non deve dipendere da defaultPerLeg")
check("(if (singleDumbbell) 2.0 else 1.0)" in vol, "formula volumeKg alterata")
print("BulgaroPerGamba979Check.py OK: LegMark in 2 punti, legMarkVisible cablata, volume non toccato")
