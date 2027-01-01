#!/usr/bin/env python3
"""Guardia sorgente lotto 1001 (E128): facciata Evoluzione senza
Aggiorna/Dettagli/Collega in facciata, dettaglio fonte come schermata
propria, schede compatte da logica pura. (Il vincolo originale «senza
scorrimento» e' stato superato dalla fuga 1205 / lotto 1003.)"""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
logic = (root / "ui/evoluzione/EvoluzioneRedesignLogic.kt").read_text()
screen = (root / "ui/evoluzione/EvoluzioneScreen.kt").read_text()
main = (root / "MainActivity.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("fun evoluzioneSourceCards(" in logic, "evoluzioneSourceCards assente")
check("Canale dati EVO" in logic, "scheda Canale dati EVO assente nella logica")
check("fun authorizeAllLabel(" in logic, "authorizeAllLabel assente")
check("evoluzioneSourceCards(" in screen, "schede compatte non rese in EvoluzioneScreen")
facciata = screen.split("private fun EvoluzioneFacciata")[1].split("@Composable")[0]
check("verticalScroll" in facciata, "facciata senza scorrimento (superato dalla fuga 1205, lotto 1003: elementi terminali tagliati)")
check("onManualRefresh" not in facciata, "Aggiorna ancora in facciata")
check("Dettagli tecnici" not in facciata, "Dettagli tecnici ancora in facciata")
check("Collega chat pasti" not in screen, "Collega chat pasti ancora in Evoluzione (E128: fuori)")
check("onCollegaChatPasti" not in screen, "callback Collega ancora nella firma schermata")
check("onCollegaChatPasti" not in main, "callback Collega ancora cablata in MainActivity")
check("Autorizza tutto ciò che manca" in screen, "pulsante mockup 73 assente")
check("EvoluzioneDetailView" in screen, "schermata fonte propria assente")
print("EvoluzioneRientro1001Check.py OK: rientro E128 cablato (facciata compatta, dettaglio proprio, 73)")
