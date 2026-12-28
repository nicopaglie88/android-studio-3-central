#!/usr/bin/env python3
# Lotti 822+823 (E75/T6-26): guardia sorgente dettaglio seduta +
# cancellazione da entrambe le superfici + stato attivo chiaro.
import pathlib, sys
B = pathlib.Path.home() / "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4"
seduta_screen = (B / "ui/seduta/SedutaScreen.kt").read_text()
seduta_vm = (B / "ui/seduta/SedutaViewModel.kt").read_text()
storici = (B / "ui/storici/StoriciScreen.kt").read_text()
all_screen = (B / "ui/allenamento/AllenamentoScreen.kt").read_text()
all_vm = (B / "ui/allenamento/AllenamentoViewModel.kt").read_text()
main = (B / "MainActivity.kt").read_text()
fails = []
# Dettaglio al tap da Storici (spec 08:03)
if "onOpenSession" not in storici: fails.append("onOpenSession assente in StoriciScreen")
if "onOpenSession = { sedutaViewModel.open(it)" not in main: fails.append("cablaggio dettaglio Storici assente in MainActivity")
# Via esplicita di cancellazione nel dettaglio (T6-26)
if "Riepilogo e analisi" not in seduta_screen: fails.append("card riepilogo/analisi assente in SedutaScreen")
if "sessionAnalysisLines" not in seduta_screen: fails.append("sessionAnalysisLines non resa in SedutaScreen")
if "Cancella esercizio" not in seduta_screen: fails.append("Cancella esercizio assente in SedutaScreen")
if "Salta esercizio" not in seduta_screen: fails.append("Salta esercizio assente in SedutaScreen")
if "fun removeExercise" not in seduta_vm: fails.append("removeExercise assente in SedutaViewModel")
# Cancellazione da Allenamento (spec 08:08)
if "fun deleteSession(sessionId: String)" not in all_vm or "repository.deleteSession" not in all_vm:
    fails.append("deleteSession assente in AllenamentoViewModel")
if "onDeleteSession" not in all_screen or "onLongClick" not in all_screen:
    fails.append("tap prolungato/cancellazione assente in AllenamentoScreen")
if "onDeleteSession = { allenamentoViewModel.deleteSession(it) }" not in main:
    fails.append("cablaggio deleteSession Allenamento assente in MainActivity")
if "onOpenSession = { sedutaViewModel.open(it)" not in main:
    fails.append("cablaggio dettaglio Allenamento assente in MainActivity")
# Feedback visivo pressione (T6-26): indication su combinedClickable
if "indication" not in storici: fails.append("indication assente in StoriciScreen")
if "indication" not in all_screen: fails.append("indication assente in AllenamentoScreen")
# Stato attivo chiaro: ticker durata + proposta nascosta a manuale attivo
if "liveNowSec" not in all_screen: fails.append("ticker durata assente in AllenamentoScreen")
if "manualActive" not in all_screen: fails.append("proposta non nascosta a sessione manuale attiva")
# Baseline detekt ri-ancorata nello stesso lotto (classe 812/816/818):
# le nuove firme Screen devono comparire negli ID ancorati.
baseline = (pathlib.Path.home() / "workspace/evo4-repo/evo4/config/detekt/detekt-baseline.xml").read_text()
if "onRemoveExercise" not in baseline: fails.append("baseline detekt non ri-ancorata per SedutaScreen (onRemoveExercise)")
if "onOpenSession" not in baseline: fails.append("baseline detekt non ri-ancorata per AllenamentoScreen (onOpenSession)")
if fails:
    print("FAIL:", "; ".join(fails)); sys.exit(1)
print("SeduteDettaglioE75Check.py OK: dettaglio, analisi, cancellazione ovunque, stato attivo")
