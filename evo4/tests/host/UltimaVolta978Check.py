#!/usr/bin/env python3
"""Guardia sorgente lotto 978 (scheda n. 36): buildSeduta passa a
lastTimeText il progresso dell'esercizio (completedSets) come indice;
lastTimeText dichiara il parametro setIndex; i fratelli previousLine /
previousWeightFor / prefillFromPrevious restano nel codice invariati
nella forma (censimento metodo K nel manifesto)."""
import pathlib, sys

base = pathlib.Path("app/src/main/java/it/evoluzione/evo4/ui/seduta")
seduta = (base / "SedutaLogic.kt").read_text()
gym = (base / "GymLogLogic.kt").read_text()

def check(cond, msg):
    if not cond:
        print("FAIL:", msg); sys.exit(1)

check("setIndex: Int = 0" in seduta, "parametro setIndex assente in lastTimeText")
check("setIndex = ex.completedSets" in seduta, "buildSeduta non passa il progresso (completedSets)")
check("previousWeightInCurrentConvention(" in seduta, "conversione 924 persa in SedutaLogic")
check("fun previousLine(" in gym and "fun previousWeightFor(" in gym, "fratelli GymLogLogic alterati")
check("fun prefillFromPrevious(" in seduta, "prefillFromPrevious alterato")
print("UltimaVolta978Check.py OK: indice da progresso cablato, fratelli presenti")
