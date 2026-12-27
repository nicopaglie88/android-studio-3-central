import pathlib, sys
root = pathlib.Path(__file__).resolve().parents[2]
main = (root/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()
wire = (root/"app/src/main/java/it/evoluzione/evo4/RepositoryWiring.kt").read_text()
fails=[]
if "createEvoRepository(this, db, repoHolder)" not in main: fails.append("MainActivity non usa createEvoRepository")
if "repoSessionEnsurerRef" in main: fails.append("repoSessionEnsurerRef residuo in MainActivity")
if "repoHolder.ensurer = sessionEnsurer" not in main: fails.append("assegnazione ensurer non migrata al holder")
import re
if re.search(r"(?<!create)EvoRepository\(", main): fails.append("costruzione EvoRepository ancora in MainActivity")
for needle in ["class RepositorySessionHolder", "holder.ensurer?.ensuredConfig", "holder.ensurer?.peekConfig",
               "AppRemoteConfig.neonConfig", "AppRemoteConfig.neonPeekConfig", '"evo4_auth"',
               "SessionRemoteDataSource", "UrlConnectionHttpGet()", "db.workoutDao()", "db.dailyValueDao()"]:
    if needle not in wire: fails.append(f"manca in wiring: {needle}")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("RepositoryWiringE30Check OK")
