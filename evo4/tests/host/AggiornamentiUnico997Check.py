#!/usr/bin/env python3
"""Guardia sorgente lotto 997 (E127): il canale Aggiornamenti in app
e' allineato al sistema aggiornamenti unico — legge il manifesto
GET /aggiornamenti (solo latest official del pacchetto EVO, sha
obbligatorio), parita' = nessun intervento, installazione silenziosa
via ponte dichiarata; nessun tasto Scarica / download dall'app."""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
logic = (root / "data/remote/UpdateChannelLogic.kt").read_text()
client = (root / "data/remote/UpdateChannelHttpClient.kt").read_text()
screen = (root / "ui/aggiornamenti/AggiornamentiScreen.kt").read_text()
main = pathlib.Path("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("MANIFEST_ENDPOINT" in logic and "/aggiornamenti\"" in logic, "endpoint manifesto unico assente")
check("ultima-build" not in logic, "rotta ultima-build superata ancora presente")
check("fun parseManifestLatest(" in logic, "parser del manifesto assente")
check("it.evoluzione.evo4" in logic, "pacchetto EVO non dichiarato nella logica")
check("latest_candidate" in logic, "candidate non gestito (va ignorato, dichiarato)")
check("downloadUrl" not in logic, "downloadUrl ancora presente nella logica")
check("parseManifestLatest" in client, "client non usa il parser del manifesto")
check("Scarica" not in screen and "onOpenDownload" not in screen, "tasto Scarica ancora in AggiornamentiScreen")
check("onOpenDownload" not in main, "callback onOpenDownload ancora in MainActivity")
check("Controlla aggiornamenti" in screen, "controllo vero rimosso dalla schermata")
print("AggiornamentiUnico997Check.py OK: canale allineato al manifesto unico, nessun download in app")
