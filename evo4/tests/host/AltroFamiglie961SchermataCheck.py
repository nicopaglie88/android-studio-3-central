#!/usr/bin/env python3
"""Lotto 961 (D4): resa della pagina Altro — la schermata rende le
famiglie (state.families + AltroFamilyRow), NON piu' la lista
primaryEntries; la rotta «rilevamento» e' cablata in MainActivity."""
import pathlib, sys
base = pathlib.Path.home().joinpath("workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4")
screen = base.joinpath("ui/altro/AltroScreen.kt").read_text()
main = base.joinpath("MainActivity.kt").read_text()
fails = []
if "state.families" not in screen: fails.append("AltroScreen non rende state.families")
if "AltroFamilyRow" not in screen: fails.append("manca la riga compatta AltroFamilyRow")
if "state.primaryEntries.forEach" in screen: fails.append("AltroScreen rende ancora primaryEntries")
if 'route == "rilevamento"' not in main: fails.append("MainActivity non cabla la rotta rilevamento")
for f in fails: print("FAIL:", f)
sys.exit(1 if fails else 0)
