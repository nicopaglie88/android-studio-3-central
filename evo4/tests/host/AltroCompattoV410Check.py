#!/usr/bin/env python3
"""Lotto 809 (E68, V4-10): schede Altro piu' compatte — padding
verticale 6 dp (voce e gruppo), da 10 del lotto 783: scheda ~54 dp
invece di ~62 dp misurati ~215-240 px sul S25 dalla chat 4."""
import pathlib, sys
src = pathlib.Path.home().joinpath(
    "workspace/evo4-repo/evo4/app/src/main/java/it/evoluzione/evo4/ui/altro/AltroLogic.kt").read_text()
fails = []
if "ALTRO_ENTRY_V_PADDING_DP: Int = 6" not in src: fails.append("padding voce Altro != 6")
if "ALTRO_GROUP_V_PADDING_DP: Int = 6" not in src: fails.append("padding gruppo Altro != 6")
for f in fails: print("FAIL:", f)
sys.exit(1 if fails else 0)
