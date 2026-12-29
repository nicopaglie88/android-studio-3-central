# Lotto 934: il call-site di SecondaryScreensSection in MainActivity deve passare
# TUTTI i ViewModel richiesti dalla firma (il lotto 931 ne cancello' l'intera riga).
import re, sys
B = "/home/hatch/workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
sig = open(B + "/SecondaryScreensSection.kt").read()
m = re.search(r"fun SecondaryScreensSection\((.*?)\)\s*\{", sig, re.S)
params = re.findall(r"(\w+ViewModel):", m.group(1))
main = open(B + "/MainActivity.kt").read()
call = re.search(r"SecondaryScreensSection\(secondaryId,(.*?)onBackToAltro", main, re.S)
assert call, "call-site non trovato"
args = call.group(1)
missing = [p for p in params if not re.search(r"\b" + p + r"\b", args)]
assert not missing, f"parametri NON passati al call-site: {missing}"
assert "syncStatusViewModel" not in args, "syncStatusViewModel ancora passato (rimosso dal lotto 931)"
print(f"SecondaryCallSite934Check OK: {len(params)} ViewModel richiesti, tutti passati")
