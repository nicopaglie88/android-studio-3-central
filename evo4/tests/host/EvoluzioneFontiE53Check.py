#!/usr/bin/env python3
"""E53 (lotto 781): guardia anti-recidiva C.2+C.9 — etichetta Zepp «via Health
Connect» vietata in Evoluzione e Impostazioni (fratello metodo K); SourceCard
con stato su riga propria (statusText fuori dalla Row del titolo)."""
import pathlib, sys
ROOT = pathlib.Path(__file__).resolve().parents[2]
fail = []
def check(c, m):
    if not c: fail.append(m)
evo = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneLogic.kt").read_text()
setg = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/impostazioni/SettingsGroupsLogic.kt").read_text()
check("Bilancia Zepp via ponte cloud" in evo, "EvoluzioneLogic: etichetta ponte cloud assente")
check("Bilancia Zepp via ponte cloud" in setg, "SettingsGroupsLogic: etichetta ponte cloud assente")
check("Bilancia Zepp via Health Connect" not in evo and "Bilancia Zepp via Health Connect" not in setg,
      "etichetta errata Zepp/Health Connect ancora presente")
scr = (ROOT/"app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneScreen.kt").read_text()
card = scr[scr.index("private fun SourceCard"):]
check("Spacer(Modifier.weight(1f))" not in card.split("providesText")[0], "SourceCard: stato ancora spinto in coda alla riga titolo")
check(card.index("row.statusText") > card.index("row.label"), "SourceCard: stato dopo il titolo")
if fail:
    print("FAIL:", *fail, sep="\n - "); sys.exit(1)
print("EvoluzioneFontiE53Check OK: etichetta Zepp ponte cloud in 2 file, stato su riga propria")
