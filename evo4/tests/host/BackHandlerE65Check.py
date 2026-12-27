#!/usr/bin/env python3
"""E65 (lotto 800, T6-12): guardia Indietro di sistema — ogni superficie
figlia aperta con flag show* in MainActivity ha un BackHandler che replica
la destinazione del suo Indietro in-app; mai uscita dall'app dalle figlie.
Censimento fratelli (metodo K): secondarie tecniche (secondaryId), figlie
di Altro in MainActivity, Misura, Schede/Seduta."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
fail = []
def check(c, m):
    if not c: fail.append(m)
src = (ROOT/"app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()

# Figlie di Altro renderizzate in MainActivity: handler dedicato verso l'hub.
altro_children = ["showAllegati","showNotifiche","showSicurezza","showCancellazione",
    "showDiagnostica","showRegistro","showMisurePers","showPianificazione","showSostituzioni",
    "showCardio","showOcr","showOcrLabel","showBarcode","showMealCopy","showFoodSearch",
    "showDimagrimento","showGrafici","showAggiornamenti","showBackup"]
import re
enabled_exprs = re.findall(r"BackHandler\(enabled = ([^)]*)\)", src)
for flag in altro_children:
    check(any(flag in e for e in enabled_exprs),
          f"{flag}: nessun BackHandler verso l'hub Altro")
check("BackHandler(enabled = secondaryId != null)" in src,
      "secondaryId (Account + tecniche): BackHandler assente")
check("BackHandler(enabled = showMisura)" in src, "showMisura: BackHandler assente")
check("BackHandler(enabled = showSchede || showSeduta)" in src,
      "showSchede/showSeduta: BackHandler assente")
# Le destinazioni replicano gli onBack in-app: hub Altro, Oggi per Misura.
if "BackHandler(enabled = secondaryId != null)" in src:
    i = src.index("BackHandler(enabled = secondaryId != null)")
    check("showAltro = true" in src[i:i+1400], "secondaryId: destinazione hub Altro assente")
if "BackHandler(enabled = showMisura)" in src:
    j = src.index("BackHandler(enabled = showMisura)")
    check("showMisura = false" in src[j:j+300], "showMisura: chiusura assente nel BackHandler")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("BackHandlerE65Check.py OK: BackHandler su secondarie, figlie Altro, Misura, Schede/Seduta")
