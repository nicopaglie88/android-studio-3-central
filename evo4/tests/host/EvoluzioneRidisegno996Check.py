#!/usr/bin/env python3
"""Guardia sorgente lotto 996 (E126): il ridisegno Evoluzione vive
come logica pura in EvoluzioneRedesignLogic (sintesi, autorizzazioni,
dettaglio fonte) ed e' reso in EvoluzioneScreen secondo i mockup
72-74 approvati: sottotitolo, scheda sintesi, pulsante unico
autorizzazioni col pannello, schede fonte espandibili."""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
logic = (root / "ui/evoluzione/EvoluzioneRedesignLogic.kt").read_text()
screen = (root / "ui/evoluzione/EvoluzioneScreen.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("fun evoluzioneSummary(" in logic, "evoluzioneSummary assente")
check("fun permissionRows(" in logic, "permissionRows assente")
check("fun sourceDetail(" in logic, "sourceDetail assente")
check("non trasmessi" in logic, "limite RR non dichiarato nella logica")
check("Gestisci autorizzazioni" in screen, "pulsante unico autorizzazioni assente in EvoluzioneScreen")
check("permissionRows(state)" in screen, "pannello autorizzazioni non cablato in EvoluzioneScreen")
check("evoluzioneSummary(state.rows)" in screen, "scheda sintesi non resa in EvoluzioneScreen")
check("sourceDetailFor(" in screen, "dettaglio fonte espandibile assente in EvoluzioneScreen")
check("Il laboratorio dei tuoi dati" in screen, "sottotitolo mockup 72 assente")
print("EvoluzioneRidisegno996Check.py OK: logica e schermata del ridisegno cablate")
