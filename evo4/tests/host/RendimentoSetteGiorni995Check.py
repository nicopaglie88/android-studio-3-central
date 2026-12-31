#!/usr/bin/env python3
"""Guardia sorgente lotto 995 (E125): il Rendimento 7 giorni vive
come logica pura in DiarioSummaryLogic, entra in DiarioState via
buildDiario, e' calcolato in DiarioViewModel dagli stessi
ingredienti del motore (presunteDelGiorno per giorno) e reso come
blocco sotto il blocco finale in DiarioScreen."""
import pathlib, sys

root = pathlib.Path("app/src/main/java/it/evoluzione/evo4")
summary = (root / "ui/diario/DiarioSummaryLogic.kt").read_text()
logic = (root / "ui/diario/DiarioLogic.kt").read_text()
vm = (root / "ui/diario/DiarioViewModel.kt").read_text()
screen = (root / "ui/diario/DiarioScreen.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("fun buildRendimentoWeek(" in summary, "buildRendimentoWeek assente in DiarioSummaryLogic")
check("data class RendimentoWeek" in summary, "RendimentoWeek assente")
check("presunte N/D" in summary, "N/D onesto assente nella logica")
check("val rendimentoWeek" in logic, "campo rendimentoWeek assente in DiarioState")
check("rendimentoInputs" in logic, "buildDiario non accetta rendimentoInputs")
check("rendimentoInputs" in vm, "DiarioViewModel non calcola gli input settimana")
check("presunteDelGiorno(" in vm, "motore unico non riusato in DiarioViewModel")
check("rendimentoWeekTitle()" in screen, "blocco Rendimento non reso in DiarioScreen")
check("rendimentoDayLine(" in screen, "righe giorno non rese in DiarioScreen")
print("RendimentoSetteGiorni995Check.py OK: logica/stato/ViewModel/schermata cablati")
