#!/usr/bin/env python3
"""Lotto 807 (E68, V4-07): StatTile centra il contenuto in verticale;
la riga statistiche resta ad altezze uguali (IntrinsicSize.Max)."""
import pathlib, sys
src = pathlib.Path.home().joinpath(
    "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").read_text()
fails = []
tile = src[src.index("private fun StatTile"):]
tile = tile[:tile.index("@Composable", 10)] if "@Composable" in tile[10:] else tile
if "verticalArrangement = Arrangement.Center" not in tile:
    fails.append("StatTile senza centratura verticale")
if "IntrinsicSize.Max" not in src: fails.append("riga statistiche senza IntrinsicSize.Max")
for f in fails: print("FAIL:", f)
sys.exit(1 if fails else 0)
