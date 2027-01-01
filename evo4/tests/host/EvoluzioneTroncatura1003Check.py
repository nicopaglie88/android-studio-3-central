#!/usr/bin/env python3
"""Guardia di regressione lotto 1003 (fuga riprova 1205, E128/E129):
facciata Evoluzione e schermata fonte devono essere SCORREVOLI —
una Column senza scorrimento con contenuto oltre il viewport taglia
gli elementi terminali (4a scheda fonte, Gestisci autorizzazioni,
blocco Cosa arriva, Aggiorna) rendendoli irraggiungibili.
Classe del difetto: layout senza scorrimento oltre viewport."""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
screen = (root / "ui/evoluzione/EvoluzioneScreen.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

def section(name, next_marker):
    part = screen.split(f"private fun {name}")[1]
    return part.split(next_marker)[0] if next_marker in part else part

facciata = section("EvoluzioneFacciata", "@Composable")
check("verticalScroll" in facciata,
      "facciata Evoluzione senza scorrimento: 4a scheda e Gestisci autorizzazioni tagliati oltre il viewport (fuga 1205)")
detail = section("EvoluzioneDetailView", "@Composable")
check("verticalScroll" in detail,
      "schermata fonte senza scorrimento: Cosa arriva e Aggiorna tagliati oltre il viewport (fuga 1205)")
tech = section("EvoluzioneTechView", "@Composable")
check("verticalScroll" in tech, "vista tecnica non piu' scorrevole (regressione)")
# Gli elementi terminali devono restare dichiarati nella resa.
for needle in ["Gestisci autorizzazioni", "COSA ARRIVA", "Dettagli tecnici"]:
    check(needle in screen, f"elemento assente dalla schermata: {needle}")
print("EvoluzioneTroncatura1003Check.py OK: facciata e dettaglio fonte scorrevoli, elementi terminali raggiungibili")
