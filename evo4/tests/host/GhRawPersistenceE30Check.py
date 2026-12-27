import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wire = (root/"app/src/main/java/it/evoluzione/evo4/GhRawPersistenceWiring.kt").read_text()
fails=[]
if 'val ghRawPersistence = GhRawPersistence { getSharedPreferences("evo4_ghraw", MODE_PRIVATE) }' not in main: fails.append("costruzione GhRawPersistence assente")
for ref in ["ghRawPersistence::loadFailureHistory","ghRawPersistence::saveFailureHistory","ghRawPersistence::loadResume","ghRawPersistence::saveResume","ghRawPersistence::loadResumeOutcome","ghRawPersistence::saveResumeOutcome"]:
    if ref not in main: fails.append(f"riferimento assente in MainActivity: {ref}")
if main.count("evo4_ghraw") != 1: fails.append(f"evo4_ghraw deve restare solo nella costruzione, trovate {main.count('evo4_ghraw')}")
for needle in ["class GhRawPersistence","fun loadFailureHistory","fun saveFailureHistory","fun loadResume","fun saveResume","fun loadResumeOutcome","fun saveResumeOutcome",
               '"failure_history"','"resume_$slot"','"resume_outcome_$slot"',"edit.remove",".apply()"]:
    if needle not in wire: fails.append(f"manca in wiring: {needle}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("GhRawPersistenceE30Check OK")
